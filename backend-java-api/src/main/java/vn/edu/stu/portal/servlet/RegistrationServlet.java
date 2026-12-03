package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.RegistrationService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Student Course Registration Servlet (UC-23 | API-055..057 | SSD-02, BR-05, BR-06, BR-22):
 * - GET  /api/v1/registrations/open-sections     (API-055: RCSI open sections + auto-labeling)
 * - POST /api/v1/registrations                   (API-056: 3 BR-05 conditions + RowVersion optimistic lock)
 * - PUT  /api/v1/registrations/{maDK}/cancel     (API-057: soft delete 'Đã hủy đăng ký' + seat release)
 */
@WebServlet(
        name = "RegistrationServlet",
        urlPatterns = {
                "/api/v1/registrations",
                "/api/v1/registrations/*"
        }
)
public class RegistrationServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        // API-055: GET /api/v1/registrations/open-sections
        if (segs.size() == 1 && "open-sections".equalsIgnoreCase(segs.get(0))) {
            try {
                AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "DKHP_REGISTER_SELF");
                Map<String, Object> data = RegistrationService.getInstance()
                        .listOpenSectionsForStudent(principal, req.getParameter("maHocKy"));
                writeSuccess(resp, data, "Tải danh sách lớp học phần mở đăng ký thành công.");
                return;
            } catch (AppException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        // API-056: POST /api/v1/registrations
        if (segs.isEmpty()) {
            try {
                AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "DKHP_REGISTER_SELF");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> result = RegistrationService.getInstance().registerCourseSection(
                        principal, str(body, "maLHP"), str(body, "rowVersion")
                );
                writeSuccess(resp, HttpServletResponse.SC_OK, result,
                        "Đăng ký lớp học phần " + result.get("maLHP") + " thành công.");
                return;
            } catch (AppException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        // API-057: PUT /api/v1/registrations/{maDK}/cancel
        if (segs.size() == 2 && "cancel".equalsIgnoreCase(segs.get(1))) {
            try {
                AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "DKHP_REGISTER_SELF");
                long maDK = parseLongId(segs.get(0));
                Map<String, Object> result = RegistrationService.getInstance().cancelRegistration(principal, maDK);
                writeSuccess(resp, result, "Đã hủy đăng ký lớp học phần " + result.get("maLHP") + ".");
                return;
            } catch (AppException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) {
        // BR-22: Strictly forbid physical DELETE on DANG_KY_VA_KET_QUA_HOC_TAP
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }

    private static long parseLongId(String raw) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã đăng ký học phần (maDK_KQHT) không hợp lệ.");
        }
    }
}
