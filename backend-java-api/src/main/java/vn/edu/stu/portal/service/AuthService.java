package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.SmtpEmailService;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.AppConfig;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.AuthDao;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.security.JwtService;
import vn.edu.stu.portal.security.PasswordUtil;
import vn.edu.stu.portal.security.SessionSecurityStore;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Business service for UC-01 & UC-02 (API-001 through API-006).
 */
public class AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Set<String> FINANCE_LOCK_PERMS = Set.of(
            "AUTH_SELF_PWD", "FIN_DEBT_SELF_VIEW", "FIN_VIETQR_SUBMIT", "BHYT_SUBMIT_SELF"
    );

    private static volatile AuthService instance;

    public static AuthService getInstance() {
        if (instance == null) {
            synchronized (AuthService.class) {
                if (instance == null) {
                    instance = new AuthService();
                }
            }
        }
        return instance;
    }

    /**
     * API-001: POST /api/v1/auth/login (SSD-01).
     */
    public Map<String, Object> login(String usernameRaw, String password, String clientIp) throws Exception {
        if (usernameRaw == null || usernameRaw.isBlank() || password == null || password.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu.");
        }
        String username = usernameRaw.trim().toUpperCase(Locale.ROOT);
        if (!ValidationUtil.isValidUsername(username)) {
            SessionSecurityStore.getInstance().recordLoginFailure(clientIp);
            throw AppException.of(ErrorCodes.ERR_AUTH_001);
        }

        AuthDao.AccountAuthRecord acc = AuthDao.getInstance().findAccountForAuth(username);
        if (acc == null) {
            SessionSecurityStore.getInstance().recordLoginFailure(clientIp);
            throw AppException.of(ErrorCodes.ERR_AUTH_001);
        }

        if (!acc.isActive()) {
            throw AppException.of(ErrorCodes.ERR_AUTH_002);
        }

        if (acc.matKhauHash == null || !PasswordUtil.verify(password, acc.matKhauHash)) {
            SessionSecurityStore.getInstance().recordLoginFailure(clientIp);
            throw AppException.of(ErrorCodes.ERR_AUTH_001);
        }

        // Valid credentials -> reset failed login counter for this IP
        SessionSecurityStore.getInstance().resetLoginFailures(clientIp);

        boolean feeLocked = acc.coKhoaCongHocPhi;
        String scope = feeLocked ? "FINANCE_ONLY" : "FULL";
        List<String> effectivePerms = new ArrayList<>();
        if (feeLocked) {
            for (String p : acc.permissions) {
                if (FINANCE_LOCK_PERMS.contains(p)) {
                    effectivePerms.add(p);
                }
            }
        } else {
            effectivePerms.addAll(acc.permissions);
        }

        JwtService.IssuedToken issued = JwtService.getInstance().issueToken(
                acc.maTaiKhoan, acc.roles, effectivePerms, acc.maKhoa, feeLocked, scope
        );
        SessionSecurityStore.getInstance().registerSession(
                issued.getJti(), issued.getIdleTimeoutMinutes(), issued.getAbsoluteExpiryEpochSec()
        );

        String subTitle = acc.maLopHC != null
                ? acc.maLopHC
                : (acc.hocVi != null ? acc.hocVi + " • " + (acc.tenKhoa != null ? acc.tenKhoa : acc.phongBan) : acc.phongBan);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("accessToken", issued.getToken());
        data.put("tokenType", "Bearer");
        data.put("idleTimeoutMinutes", issued.getIdleTimeoutMinutes());
        data.put("absoluteTimeoutHours", issued.getAbsoluteTimeoutHours());
        data.put("maTaiKhoan", acc.maTaiKhoan);
        data.put("hoTen", acc.hoTen);
        data.put("emailTruong", acc.emailTruong);
        data.put("phongBan", acc.phongBan);
        data.put("maKhoa", acc.maKhoa);
        data.put("maLopHC", acc.maLopHC);
        data.put("subTitle", subTitle);
        data.put("trangThaiHocVu", acc.trangThaiHocVu);
        data.put("roles", acc.roles);
        data.put("permissions", effectivePerms);
        data.put("forceChangePassword", !acc.coDoiMK);
        data.put("feeLocked", feeLocked);
        data.put("scope", scope);
        data.put("loginAt", System.currentTimeMillis());
        return data;
    }

    /**
     * API-002: POST /api/v1/auth/logout (blacklists token jti until absolute expiry).
     */
    public void logout(AuthPrincipal principal) {
        SessionSecurityStore.getInstance().blacklistToken(
                principal.getJti(), principal.getAbsoluteExpiryEpochSec()
        );
    }

    /**
     * API-003: PUT /api/v1/auth/change-password (AUTH_SELF_PWD, VAL-02).
     */
    public void changePassword(AuthPrincipal principal, String currentPassword,
                               String newPassword, String confirmPassword) throws Exception {
        if (currentPassword == null || currentPassword.isEmpty() || newPassword == null || newPassword.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng nhập đầy đủ mật khẩu hiện tại và mật khẩu mới.");
        }
        if (confirmPassword != null && !confirmPassword.equals(newPassword)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Xác nhận mật khẩu mới không trùng khớp.");
        }
        ValidationUtil.requireValidPassword(newPassword);

        AuthDao.AccountAuthRecord acc = AuthDao.getInstance().findAccountForAuth(principal.getMaTaiKhoan());
        if (acc == null || !acc.isActive()) {
            throw AppException.of(ErrorCodes.ERR_AUTH_002);
        }
        if (!PasswordUtil.verify(currentPassword, acc.matKhauHash)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mật khẩu hiện tại không chính xác.");
        }
        if (PasswordUtil.verify(newPassword, acc.matKhauHash)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mật khẩu mới phải khác mật khẩu hiện tại (VAL-02).");
        }

        String newHash = PasswordUtil.hash(newPassword);
        DataSourceProvider.inTransaction(conn -> {
            AuthDao.getInstance().updatePasswordAndClearOtp(conn, principal.getMaTaiKhoan(), newHash);
            AuditLogDao.getInstance().insert(conn, principal.getMaTaiKhoan(), null,
                    "Đổi mật khẩu cá nhân", "TAI_KHOAN", principal.getMaTaiKhoan(),
                    "{\"coDoiMK\":" + acc.coDoiMK + "}", "{\"coDoiMK\":true}",
                    "Người dùng tự đổi mật khẩu (UC-01 / API-003).");
            return null;
        });
    }

    /**
     * API-004: GET /api/v1/auth/me.
     */
    public Map<String, Object> getCurrentUserProfile(AuthPrincipal principal) throws Exception {
        AuthDao.AccountAuthRecord acc = AuthDao.getInstance().findAccountForAuth(principal.getMaTaiKhoan());
        if (acc == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("maTaiKhoan", acc.maTaiKhoan);
        data.put("hoTen", acc.hoTen);
        data.put("emailTruong", acc.emailTruong);
        data.put("phongBan", acc.phongBan);
        data.put("maKhoa", acc.maKhoa);
        data.put("maLopHC", acc.maLopHC);
        data.put("trangThaiHocVu", acc.trangThaiHocVu);
        data.put("roles", new ArrayList<>(principal.getRoles()));
        data.put("permissions", new ArrayList<>(principal.getPermissions()));
        data.put("forceChangePassword", !acc.coDoiMK);
        data.put("feeLocked", principal.isFeeLocked());
        data.put("scope", principal.getScope());
        data.put("idleTimeoutMinutes", principal.getIdleTimeoutMinutes());
        data.put("absoluteTimeoutHours", AppConfig.getInstance().getAbsoluteTimeoutHours());
        return data;
    }

    /**
     * API-005: POST /api/v1/auth/forgot-password/otp (VAL-03 rate limits + BCrypt OTP 10m + SMTP retry 2x 3s).
     */
    public Map<String, Object> sendForgotPasswordOtp(String maTaiKhoanRaw, String emailRaw, String clientIp) throws Exception {
        if (maTaiKhoanRaw == null || maTaiKhoanRaw.isBlank() || emailRaw == null || emailRaw.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng nhập đầy đủ mã tài khoản và email trường (@stu.edu.vn).");
        }
        String maTK = maTaiKhoanRaw.trim().toUpperCase(Locale.ROOT);
        String email = emailRaw.trim().toLowerCase(Locale.ROOT);
        if (!ValidationUtil.isValidSchoolEmail(email)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Email trường phải đúng định dạng nội bộ @stu.edu.vn (VAL-04).");
        }

        // Enforce VAL-03 rate limits before hitting SMTP: 60s cooldown, <=3/15m, <=5/24h, <=10/15m/IP
        SessionSecurityStore.getInstance().checkAndConsumeOtpQuota(maTK, clientIp);

        AuthDao.AccountAuthRecord acc = AuthDao.getInstance().findAccountForAuth(maTK);
        if (acc == null || !acc.emailTruong.equalsIgnoreCase(email)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã tài khoản và Email trường không trùng khớp trong hệ thống.");
        }
        if (!acc.isActive()) {
            throw AppException.of(ErrorCodes.ERR_AUTH_002);
        }

        String otpCode = String.format(Locale.ROOT, "%06d", SECURE_RANDOM.nextInt(1_000_000));
        String otpHash = PasswordUtil.hash(otpCode);
        LocalDateTime hanOtp = TimeUtil.nowLocal().plusMinutes(10);

        // Send via SMTP first (retries 2 times with exponential backoff 3s -> 503 ERR-SYS-001 on failure)
        SmtpEmailService.getInstance().sendOtpEmail(maTK, acc.emailTruong, otpCode, hanOtp);

        DataSourceProvider.inTransaction(conn -> {
            AuthDao.getInstance().saveOtp(conn, maTK, otpHash, hanOtp);
            return null;
        });

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("maTaiKhoan", maTK);
        data.put("emailTruong", acc.emailTruong);
        data.put("expiresInSeconds", 600);
        data.put("cooldownSeconds", 60);
        data.put("expiresAt", TimeUtil.formatIso(hanOtp));
        data.put("devMode", AppConfig.getInstance().isMailDevMode());
        return data;
    }

    /**
     * API-006: POST /api/v1/auth/forgot-password/reset (max 5 wrong tries -> invalidate OTP).
     */
    public void resetPasswordWithOtp(String maTaiKhoanRaw, String otpCodeRaw,
                                     String newPassword, String confirmPassword) throws Exception {
        if (maTaiKhoanRaw == null || maTaiKhoanRaw.isBlank() || otpCodeRaw == null || otpCodeRaw.isBlank()
                || newPassword == null || newPassword.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng nhập đầy đủ mã tài khoản, mã OTP và mật khẩu mới.");
        }
        String maTK = maTaiKhoanRaw.trim().toUpperCase(Locale.ROOT);
        String otpCode = otpCodeRaw.trim();
        if (!ValidationUtil.isValidOtpCode(otpCode)) {
            throw AppException.of(ErrorCodes.ERR_AUTH_004, "Mã OTP phải gồm đúng 6 chữ số (VAL-03).");
        }
        if (confirmPassword != null && !confirmPassword.equals(newPassword)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Xác nhận mật khẩu mới không trùng khớp.");
        }
        ValidationUtil.requireValidPassword(newPassword);

        AuthDao.AccountAuthRecord acc = AuthDao.getInstance().findAccountForAuth(maTK);
        if (acc == null) {
            throw AppException.of(ErrorCodes.ERR_AUTH_004);
        }
        if (!acc.isActive()) {
            throw AppException.of(ErrorCodes.ERR_AUTH_002);
        }
        if (acc.maOTPHash == null || acc.hanOTP == null) {
            throw AppException.of(ErrorCodes.ERR_AUTH_004);
        }

        // Check 10-minute expiration
        if (TimeUtil.nowLocal().isAfter(acc.hanOTP)) {
            DataSourceProvider.inTransaction(conn -> {
                AuthDao.getInstance().clearExpiredOtp(conn, maTK);
                return null;
            });
            throw AppException.of(ErrorCodes.ERR_AUTH_004, "Mã OTP đã hết hạn 10 phút. Vui lòng yêu cầu cấp mã mới.");
        }

        // Check max 5 wrong tries
        if (acc.soLanSaiOTP >= 5) {
            DataSourceProvider.inTransaction(conn -> {
                AuthDao.getInstance().clearExpiredOtp(conn, maTK);
                return null;
            });
            throw AppException.of(ErrorCodes.ERR_AUTH_004, "Mã OTP đã bị vô hiệu hóa do nhập sai 5 lần. Vui lòng yêu cầu cấp mã mới.");
        }

        // Verify BCrypt OTP hash
        if (!PasswordUtil.verify(otpCode, acc.maOTPHash)) {
            int nextWrong = acc.soLanSaiOTP + 1;
            boolean invalidate = nextWrong >= 5;
            DataSourceProvider.inTransaction(conn -> {
                AuthDao.getInstance().recordWrongOtpAttempt(conn, maTK, nextWrong, invalidate);
                return null;
            });
            if (invalidate) {
                throw AppException.of(ErrorCodes.ERR_AUTH_004,
                        "Bạn đã nhập sai OTP lần thứ 5. Mã OTP đã bị vô hiệu hóa, vui lòng yêu cầu cấp mã mới.");
            }
            throw AppException.of(ErrorCodes.ERR_AUTH_004,
                    "Mã OTP không chính xác (sai " + nextWrong + "/5 lần).");
        }

        if (acc.matKhauHash != null && PasswordUtil.verify(newPassword, acc.matKhauHash)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mật khẩu mới phải khác mật khẩu hiện tại (VAL-02).");
        }

        String newHash = PasswordUtil.hash(newPassword);
        DataSourceProvider.inTransaction(conn -> {
            AuthDao.getInstance().updatePasswordAndClearOtp(conn, maTK, newHash);
            AuditLogDao.getInstance().insert(conn, maTK, null,
                    "Khôi phục mật khẩu bằng OTP", "TAI_KHOAN", maTK,
                    "{\"otpStatus\":\"ACTIVE\"}", "{\"otpStatus\":\"CLEARED\",\"coDoiMK\":true}",
                    "Xác thực OTP qua Email trường thành công (UC-02 / API-006).");
            return null;
        });
    }
}
