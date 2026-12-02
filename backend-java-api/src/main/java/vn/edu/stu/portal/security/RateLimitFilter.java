package vn.edu.stu.portal.security;

import vn.edu.stu.portal.common.ApiResponse;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.config.JsonUtil;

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

/**
 * Filter #2 in web.xml:
 * Protects POST /api/v1/auth/login against brute-force (>10 failed logins/min/IP -> block 60s -> 429 ERR-AUTH-003).
 * Prioritizes X-Forwarded-For passed by Admin MVC BFF (SSD-01, NFR-01).
 */
public class RateLimitFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) {
        // stateless filter using shared SessionSecurityStore
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        if ("POST".equalsIgnoreCase(req.getMethod())) {
            String clientIp = extractClientIp(req);
            long remainingSec = SessionSecurityStore.getInstance().getLoginBlockRemainingSeconds(clientIp);
            if (remainingSec > 0) {
                resp.setStatus(ErrorCodes.ERR_AUTH_003.getHttpStatus());
                resp.setHeader("Retry-After", String.valueOf(remainingSec));
                resp.setContentType("application/json; charset=UTF-8");
                ApiResponse<Object> body = ApiResponse.fail(
                        ErrorCodes.ERR_AUTH_003,
                        "Bạn đã thử đăng nhập quá nhiều lần. Vui lòng thử lại sau " + remainingSec + " giây.",
                        null
                );
                resp.getOutputStream().write(JsonUtil.toJson(body).getBytes(StandardCharsets.UTF_8));
                return;
            }
        }

        chain.doFilter(request, response);
    }

    public static String extractClientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            int comma = xff.indexOf(',');
            String first = (comma >= 0 ? xff.substring(0, comma) : xff).trim();
            if (!first.isEmpty()) {
                return first;
            }
        }
        String realIp = req.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        String remote = req.getRemoteAddr();
        return (remote == null || remote.isBlank()) ? "127.0.0.1" : remote;
    }

    @Override
    public void destroy() {
        // nothing to clean up
    }
}
