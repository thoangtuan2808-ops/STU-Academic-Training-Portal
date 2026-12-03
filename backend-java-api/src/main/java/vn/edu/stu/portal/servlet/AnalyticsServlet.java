package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.AnalyticsService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Module 7 Part F Servlet: Real-Time Executive BI Dashboard (UC-44 | API-106 | EXEC-01, NFR-05):
 * - GET /api/v1/analytics/dashboard-bi?maHocKy=&maKhoa=&nienKhoa=
 *   Requires DASHBOARD_BI_VIEW (roles outside EXEC-01 -> 403 ERR-RBAC-001).
 *   Role-scoped widgets + 30-second in-memory cache + RCSI non-blocking reads (P95 < 1.5s).
 */
@WebServlet(
        name = "AnalyticsServlet",
        urlPatterns = {
                "/api/v1/analytics",
                "/api/v1/analytics/*"
        }
)
public class AnalyticsServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        try {
            // API-106: GET /api/v1/analytics/dashboard-bi
            if (segs.size() == 1 && "dashboard-bi".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "DASHBOARD_BI_VIEW");
                boolean bypassCache = "true".equalsIgnoreCase(req.getParameter("refresh"));
                Map<String, Object> bi = AnalyticsService.getInstance().getDashboardBi(
                        principal,
                        req.getParameter("maHocKy"),
                        req.getParameter("maKhoa"),
                        req.getParameter("nienKhoa"),
                        bypassCache
                );
                writeSuccess(resp, bi, "Tải Dashboard BI thống kê điều hành thành công.");
                return;
            }
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) {
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }
}
