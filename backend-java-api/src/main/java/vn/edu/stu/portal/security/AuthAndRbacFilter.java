package vn.edu.stu.portal.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.stu.portal.common.ApiResponse;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.dao.AuthDao;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Filter #3 in web.xml:
 * - Verifies Bearer JWT, logout blacklist, Idle Timeout (60m SV / 30m CBNV-GV) & Absolute Timeout (8h) -> 401 ERR-AUTH-007.
 * - Queries SQL Server realtime for TrangThaiTK == 'Đang hoạt động' (403 ERR-AUTH-002)
 *   and CoKhoaCongHocPhi (BR-23: when 1, only Finance & Logout/Me allowed -> else 403 ERR-AUTH-006).
 * - Refreshes live RBAC roles/permissions so UC-04 dynamic changes take effect immediately.
 * - Exposes requirePermission(req, "MA_QUYEN") helper -> 403 ERR-RBAC-001.
 */
public class AuthAndRbacFilter implements Filter {

    private static final Logger LOG = LoggerFactory.getLogger(AuthAndRbacFilter.class);
    public static final String ATTR_PRINCIPAL = "STU_AUTH_PRINCIPAL";

    private static final Set<String> FINANCE_LOCK_ALLOWED_PERMISSIONS = Set.of(
            "AUTH_SELF_PWD",
            "FIN_DEBT_SELF_VIEW",
            "FIN_VIETQR_SUBMIT",
            "BHYT_SUBMIT_SELF"
    );

    @Override
    public void init(FilterConfig filterConfig) {
        // stateless filter
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        String path = normalizeApiPath(req);
        String method = req.getMethod();

        if ("OPTIONS".equalsIgnoreCase(method) || isPublicEndpoint(method, path)) {
            chain.doFilter(request, response);
            return;
        }

        try {
            String token = extractToken(req, path);
            if (token == null || token.isBlank()) {
                throw AppException.of(ErrorCodes.ERR_AUTH_007,
                        "Thiếu thông tin xác thực Bearer Token. Vui lòng đăng nhập.");
            }

            JwtService.ParsedToken parsed = JwtService.getInstance().parseAndVerify(token);
            SessionSecurityStore store = SessionSecurityStore.getInstance();

            if (store.isBlacklisted(parsed.getJti())) {
                throw AppException.of(ErrorCodes.ERR_AUTH_007, "Phiên làm việc đã đăng xuất. Vui lòng đăng nhập lại.");
            }

            boolean stillActiveIdle = store.checkAndTouchIdleSession(
                    parsed.getJti(),
                    parsed.getIdleTimeoutMinutes(),
                    parsed.getIdleExpiryEpochSec(),
                    parsed.getAbsoluteExpiryEpochSec()
            );
            if (!stillActiveIdle) {
                throw AppException.of(ErrorCodes.ERR_AUTH_007,
                        "Phiên làm việc đã hết hạn do không thao tác (Idle Timeout). Vui lòng đăng nhập lại.");
            }

            // Realtime SQL Server check: TrangThaiTK, CoKhoaCongHocPhi (BR-23), live RBAC roles & permissions
            AuthDao.RealtimeAuthState liveState = AuthDao.getInstance().loadRealtimeAuthState(parsed.getMaTaiKhoan());
            if (liveState == null || !liveState.isActive()) {
                throw AppException.of(ErrorCodes.ERR_AUTH_002);
            }

            boolean feeLocked = liveState.isFeeLocked();
            if (feeLocked && !isAllowedWhenFeeLocked(method, path)) {
                throw AppException.of(ErrorCodes.ERR_AUTH_006);
            }

            List<String> effectivePermissions = liveState.getPermissions();
            String effectiveScope = feeLocked ? "FINANCE_ONLY" : "FULL";
            if (feeLocked) {
                List<String> restricted = new ArrayList<>();
                for (String p : effectivePermissions) {
                    if (FINANCE_LOCK_ALLOWED_PERMISSIONS.contains(p)) {
                        restricted.add(p);
                    }
                }
                effectivePermissions = restricted;
            }

            String effectiveMaKhoa = liveState.getMaKhoa() != null ? liveState.getMaKhoa() : parsed.getMaKhoa();
            AuthPrincipal principal = new AuthPrincipal(
                    parsed.getJti(),
                    liveState.getMaTaiKhoan(),
                    liveState.getHoTen(),
                    liveState.getEmailTruong(),
                    effectiveMaKhoa,
                    liveState.getRoles(),
                    effectivePermissions,
                    feeLocked,
                    effectiveScope,
                    parsed.getIdleTimeoutMinutes(),
                    parsed.getIssuedAtEpochSec(),
                    parsed.getAbsoluteExpiryEpochSec()
            );

            req.setAttribute(ATTR_PRINCIPAL, principal);
            chain.doFilter(request, response);
        } catch (AppException ex) {
            writeJsonError(resp, ex.getHttpStatus(), ex.getCode(), ex.getMessage(), ex.getErrors());
        } catch (SQLException ex) {
            LOG.error("Database error during realtime auth check", ex);
            writeJsonError(resp, 500, "ERR-SYS-500", "Lỗi kết nối cơ sở dữ liệu khi xác thực phiên làm việc.", null);
        }
    }

    public static AuthPrincipal getPrincipal(HttpServletRequest req) {
        Object attr = req.getAttribute(ATTR_PRINCIPAL);
        if (attr instanceof AuthPrincipal) {
            return (AuthPrincipal) attr;
        }
        throw AppException.of(ErrorCodes.ERR_AUTH_007);
    }

    public static AuthPrincipal requirePermission(HttpServletRequest req, String maQuyen) {
        AuthPrincipal principal = getPrincipal(req);
        if (!principal.hasPermission(maQuyen)) {
            throw AppException.of(ErrorCodes.ERR_RBAC_001,
                    "Bạn không có quyền [" + maQuyen + "] để thực hiện chức năng này.");
        }
        return principal;
    }

    public static AuthPrincipal requireAnyPermission(HttpServletRequest req, String... maQuyenList) {
        AuthPrincipal principal = getPrincipal(req);
        if (!principal.hasAnyPermission(maQuyenList)) {
            throw AppException.of(ErrorCodes.ERR_RBAC_001);
        }
        return principal;
    }

    private static boolean isPublicEndpoint(String method, String path) {
        if ("GET".equalsIgnoreCase(method) && "/api/v1/health".equals(path)) {
            return true;
        }
        if ("POST".equalsIgnoreCase(method)) {
            return "/api/v1/auth/login".equals(path)
                    || "/api/v1/auth/forgot-password/otp".equals(path)
                    || "/api/v1/auth/forgot-password/reset".equals(path);
        }
        return false;
    }

    /**
     * BR-23: When CoKhoaCongHocPhi = 1, only Finance endpoints, Logout, Me, Change-Password,
     * and own finance file downloads are permitted.
     */
    private static boolean isAllowedWhenFeeLocked(String method, String path) {
        if (path.startsWith("/api/v1/finance/")
                || "/api/v1/finance".equals(path)
                || path.startsWith("/api/v1/vietqr-transactions/")
                || "/api/v1/vietqr-transactions".equals(path)
                || path.startsWith("/api/v1/health-insurance/")
                || "/api/v1/health-insurance".equals(path)) {
            return true;
        }
        if ("POST".equalsIgnoreCase(method) && "/api/v1/auth/logout".equals(path)) {
            return true;
        }
        if ("GET".equalsIgnoreCase(method) && "/api/v1/auth/me".equals(path)) {
            return true;
        }
        if ("PUT".equalsIgnoreCase(method) && "/api/v1/auth/change-password".equals(path)) {
            return true;
        }
        // Receipt / BHYT files undergo additional finance-only check inside NotificationAndFileService
        return "GET".equalsIgnoreCase(method) && path.startsWith("/api/v1/files/");
    }

    private static String extractToken(HttpServletRequest req, String path) {
        String authHeader = req.getHeader("Authorization");
        if (authHeader != null && authHeader.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return authHeader.substring(7).trim();
        }
        // Allow query token ONLY on file streaming endpoint for browser Built-in PDF Viewer tab
        if ("GET".equalsIgnoreCase(req.getMethod()) && path.startsWith("/api/v1/files/")) {
            String queryToken = req.getParameter("token");
            if (queryToken != null && !queryToken.isBlank()) {
                return queryToken.trim();
            }
        }
        return null;
    }

    private static String normalizeApiPath(HttpServletRequest req) {
        String uri = req.getRequestURI();
        String ctx = req.getContextPath();
        if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            uri = uri.substring(ctx.length());
        }
        if (uri.length() > 1 && uri.endsWith("/")) {
            uri = uri.substring(0, uri.length() - 1);
        }
        return uri;
    }

    private static void writeJsonError(HttpServletResponse resp, int status, String code, String message, Object errors)
            throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json; charset=UTF-8");
        ApiResponse<Object> envelope = ApiResponse.fail(code, message, errors);
        resp.getOutputStream().write(JsonUtil.toJson(envelope).getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void destroy() {
        // nothing to clean up
    }
}
