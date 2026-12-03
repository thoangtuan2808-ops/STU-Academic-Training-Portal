package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.StudentService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Advisor (CVHT) Class Progress Tracking Servlet (UC-10 | API-027, API-028):
 * - GET /api/v1/advisors/me/classes                   (API-027)
 * - GET /api/v1/advisors/classes/{maLopHC}/students   (API-028, enforces MaCVHT == JWT.maTaiKhoan -> 403 ERR-RBAC-003)
 */
@WebServlet(
        name = "AdvisorServlet",
        urlPatterns = {"/api/v1/advisors/*"}
)
public class AdvisorServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        try {
            // API-027: GET /api/v1/advisors/me/classes
            if (segs.size() == 2 && "me".equalsIgnoreCase(segs.get(0)) && "classes".equalsIgnoreCase(segs.get(1))) {
                AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "SV_PROFILE_VIEW");
                List<Map<String, Object>> classes = StudentService.getInstance().listMyAdvisorClasses(principal);
                writeSuccess(resp, classes, "Tải danh sách lớp hành chính chủ nhiệm thành công.");
                return;
            }

            // API-028: GET /api/v1/advisors/classes/{maLopHC}/students
            if (segs.size() == 3 && "classes".equalsIgnoreCase(segs.get(0)) && "students".equalsIgnoreCase(segs.get(2))) {
                AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "SV_PROFILE_VIEW");
                Map<String, Object> data = StudentService.getInstance().listAdvisorClassStudents(
                        principal,
                        segs.get(1),
                        req.getParameter("trangThaiHocVu"),
                        req.getParameter("keyword"),
                        req.getParameter("maHocKy")
                );
                writeSuccess(resp, data, "Tải danh sách sinh viên lớp chủ nhiệm thành công.");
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
