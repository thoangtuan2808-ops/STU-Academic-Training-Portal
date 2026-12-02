package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.AuthService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Auth & OTP Recovery Servlet (UC-01, UC-02 | API-001 through API-006):
 * - POST /api/v1/auth/login                  (API-001)
 * - POST /api/v1/auth/logout                 (API-002)
 * - PUT  /api/v1/auth/change-password        (API-003)
 * - GET  /api/v1/auth/me                     (API-004)
 * - POST /api/v1/auth/forgot-password/otp    (API-005)
 * - POST /api/v1/auth/forgot-password/reset  (API-006)
 */
@WebServlet(name = "AuthServlet", urlPatterns = {"/api/v1/auth/*"})
public class AuthServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        if (segs.size() == 1 && "me".equalsIgnoreCase(segs.get(0))) {
            try {
                AuthPrincipal principal = AuthAndRbacFilter.getPrincipal(req);
                Map<String, Object> profile = AuthService.getInstance().getCurrentUserProfile(principal);
                writeSuccess(resp, profile, "Lấy thông tin phiên đăng nhập thành công.");
            } catch (AppException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            return;
        }
        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        try {
            if (segs.size() == 1 && "login".equalsIgnoreCase(segs.get(0))) {
                Map<String, Object> body = readJsonMap(req);
                String username = str(body, "username", "maTaiKhoan");
                String password = body.get("password") == null ? null : String.valueOf(body.get("password"));
                Map<String, Object> result = AuthService.getInstance().login(username, password, getClientIp(req));
                writeSuccess(resp, result, "Đăng nhập thành công.");
                return;
            }

            if (segs.size() == 1 && "logout".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal principal = AuthAndRbacFilter.getPrincipal(req);
                AuthService.getInstance().logout(principal);
                writeSuccess(resp, null, "Đăng xuất thành công.");
                return;
            }

            if (segs.size() == 2 && "forgot-password".equalsIgnoreCase(segs.get(0))
                    && "otp".equalsIgnoreCase(segs.get(1))) {
                Map<String, Object> body = readJsonMap(req);
                String maTK = str(body, "maTaiKhoan", "username");
                String email = str(body, "emailTruong", "email");
                Map<String, Object> result = AuthService.getInstance().sendForgotPasswordOtp(maTK, email, getClientIp(req));
                writeSuccess(resp, result, "Đã gửi mã OTP 6 chữ số đến Email trường (hiệu lực 10 phút).");
                return;
            }

            if (segs.size() == 2 && "forgot-password".equalsIgnoreCase(segs.get(0))
                    && "reset".equalsIgnoreCase(segs.get(1))) {
                Map<String, Object> body = readJsonMap(req);
                String maTK = str(body, "maTaiKhoan", "username");
                String otpCode = str(body, "otpCode", "otp");
                String newPwd = body.get("newPassword") == null ? null : String.valueOf(body.get("newPassword"));
                String confirmPwd = body.get("confirmPassword") == null ? null : String.valueOf(body.get("confirmPassword"));
                AuthService.getInstance().resetPasswordWithOtp(maTK, otpCode, newPwd, confirmPwd);
                writeSuccess(resp, null, "Đặt lại mật khẩu thành công. Bạn có thể đăng nhập bằng mật khẩu mới.");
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
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        if (segs.size() == 1 && "change-password".equalsIgnoreCase(segs.get(0))) {
            try {
                AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "AUTH_SELF_PWD");
                Map<String, Object> body = readJsonMap(req);
                String currentPwd = body.get("currentPassword") == null ? null : String.valueOf(body.get("currentPassword"));
                String newPwd = body.get("newPassword") == null ? null : String.valueOf(body.get("newPassword"));
                String confirmPwd = body.get("confirmPassword") == null ? null : String.valueOf(body.get("confirmPassword"));
                AuthService.getInstance().changePassword(principal, currentPwd, newPwd, confirmPwd);
                writeSuccess(resp, null, "Đổi mật khẩu thành công.");
            } catch (AppException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            return;
        }
        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }
}
