package vn.edu.stu.portal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.config.AppConfig;
import vn.edu.stu.portal.security.JwtService;
import vn.edu.stu.portal.security.PasswordUtil;
import vn.edu.stu.portal.security.SessionSecurityStore;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SecurityComponentsTest {

    @BeforeEach
    void resetStore() {
        SessionSecurityStore.getInstance().clearAllForTests();
    }

    @Test
    void testBcryptMatchesSeededSqlServerDemoHash() {
        String seededHash = "$2a$10$YDFaTXeIbf.6tbSDXKxDvuLFBJPL4i.rciAM0.lmVY3diZqEf0DIm";
        assertTrue(PasswordUtil.verify("Stu@2026", seededHash),
                "PasswordUtil must verify seeded SQL Server BCrypt hash for Stu@2026");
        assertFalse(PasswordUtil.verify("Wrong@2026", seededHash));

        String freshHash = PasswordUtil.hash("NewPass@2026");
        assertTrue(PasswordUtil.verify("NewPass@2026", freshHash));
    }

    @Test
    void testJwtIssueAndParseClaims() {
        JwtService jwtService = new JwtService(AppConfig.getInstance());

        // Student token: 60 min idle, 8h absolute
        JwtService.IssuedToken svToken = jwtService.issueToken(
                "DH52302228",
                List.of("ROLE_SINHVIEN"),
                List.of("AUTH_SELF_PWD", "NOTI_VIEW"),
                "CNTT",
                false,
                "FULL"
        );
        assertEquals(60, svToken.getIdleTimeoutMinutes());
        assertEquals(8, svToken.getAbsoluteTimeoutHours());

        JwtService.ParsedToken parsedSv = jwtService.parseAndVerify(svToken.getToken());
        assertEquals("DH52302228", parsedSv.getMaTaiKhoan());
        assertEquals("CNTT", parsedSv.getMaKhoa());
        assertEquals("FULL", parsedSv.getScope());
        assertFalse(parsedSv.isFeeLocked());
        assertTrue(parsedSv.getRoles().contains("ROLE_SINHVIEN"));

        // Staff token: 30 min idle
        JwtService.IssuedToken staffToken = jwtService.issueToken(
                "IT_ADMIN",
                List.of("ROLE_ADMIN_IT"),
                List.of("RBAC_ROLE_MANAGE"),
                null,
                false,
                "FULL"
        );
        assertEquals(30, staffToken.getIdleTimeoutMinutes());
    }

    @Test
    void testLoginIpRateLimitAndOtpCooldown() {
        SessionSecurityStore store = SessionSecurityStore.getInstance();
        String ip = "192.168.10.55";

        // 10 failures allowed; 11th triggers 60s block (429 ERR-AUTH-003)
        for (int i = 0; i < 10; i++) {
            assertDoesNotThrow(() -> store.recordLoginFailure(ip));
        }
        AppException blockEx = assertThrows(AppException.class, () -> store.recordLoginFailure(ip));
        assertEquals(ErrorCodes.ERR_AUTH_003.getCode(), blockEx.getCode());
        assertEquals(429, blockEx.getHttpStatus());
        assertTrue(store.getLoginBlockRemainingSeconds(ip) > 0);

        // OTP Cooldown 60s -> 429 ERR-AUTH-005
        assertDoesNotThrow(() -> store.checkAndConsumeOtpQuota("DH52302228", ip));
        AppException otpEx = assertThrows(AppException.class, () -> store.checkAndConsumeOtpQuota("DH52302228", ip));
        assertEquals(ErrorCodes.ERR_AUTH_005.getCode(), otpEx.getCode());
        assertEquals(429, otpEx.getHttpStatus());
    }

    @Test
    void testJwtLogoutBlacklist() {
        SessionSecurityStore store = SessionSecurityStore.getInstance();
        String jti = "test-jti-001";
        assertFalse(store.isBlacklisted(jti));
        store.blacklistToken(jti, (System.currentTimeMillis() / 1000L) + 3600L);
        assertTrue(store.isBlacklisted(jti));
    }
}
