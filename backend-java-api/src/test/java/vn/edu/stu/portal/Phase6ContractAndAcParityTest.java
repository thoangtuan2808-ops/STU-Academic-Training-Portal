package vn.edu.stu.portal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.common.GradeCalculationUtil;
import vn.edu.stu.portal.common.GradeCalculationUtil.FinalGradeResult;
import vn.edu.stu.portal.common.GradeCalculationUtil.GradeWeights;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.common.VietQrEmvCoUtil;
import vn.edu.stu.portal.config.AppConfig;
import vn.edu.stu.portal.security.SessionSecurityStore;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Phase 6 Contract Parity & BRD v2.6 Acceptance Criteria verification suite:
 * - Verifies SQL Server default account alignment (`stu_api_user`) & CORS origins for both Portals.
 * - Verifies AC-01 IP brute-force block (>10 fails/min -> 429 ERR-AUTH-003 with 60s window).
 * - Verifies AC-09/AC-11 VietQR EMVCo Method 12 payload + QuickLink image URL parity.
 * - Verifies AC-14 BR-14 HALF_UP exact rounding cases (4.95 -> 5.0 and 4.84 -> 4.8) matching seeded LHP_CS301_02.
 * - Verifies AC-15 Segregation of Duties self-approval guard (403 ERR-RBAC-002).
 * - Verifies AC-18 DRL 6-level boundaries and safe GUID filename validation for real file downloads.
 */
class Phase6ContractAndAcParityTest {

    @BeforeEach
    void resetSecurityStore() {
        SessionSecurityStore.getInstance().clearAllForTests();
    }

    @Test
    void testSqlUsernameAlignmentAndCorsOriginsCoverBothPortals() {
        AppConfig cfg = AppConfig.getInstance();
        if (System.getenv("STU_DB_USER") == null && System.getProperty("db.username") == null) {
            assertEquals("stu_api_user", cfg.getDbUsername(),
                    "Default SQL Server account in application.properties and AppConfig must be stu_api_user");
        }
        List<String> origins = cfg.getCorsAllowedOrigins();
        assertTrue(origins.contains("http://127.0.0.1:5500") || origins.contains("*"),
                "CORS must allow Portal 1 Live Server (http://127.0.0.1:5500)");
        assertTrue(origins.contains("http://localhost:5145") || origins.contains("*"),
                "CORS must allow Portal 2 Admin MVC HTTP origin (http://localhost:5145)");
        assertTrue(origins.contains("https://localhost:7145") || origins.contains("*"),
                "CORS must allow Portal 2 Admin MVC HTTPS origin (https://localhost:7145)");
    }

    @Test
    void testAc01BruteForceLoginLimitBlocksOnEleventhAttemptFor60Seconds() {
        SessionSecurityStore store = SessionSecurityStore.getInstance();
        String testIp = "10.99.99.201";

        for (int attempt = 1; attempt <= 10; attempt++) {
            assertDoesNotThrow(() -> store.recordLoginFailure(testIp),
                    "Attempts 1..10 should only fail auth (401), not trigger 429 block yet");
        }

        AppException blocked = assertThrows(AppException.class, () -> store.recordLoginFailure(testIp));
        assertEquals(429, blocked.getHttpStatus());
        assertEquals(ErrorCodes.ERR_AUTH_003.getCode(), blocked.getCode());

        long remainSec = store.getLoginBlockRemainingSeconds(testIp);
        assertTrue(remainSec >= 1 && remainSec <= 60, "IP block window must be 60 seconds");

        store.resetLoginFailures(testIp);
        assertEquals(0L, store.getLoginBlockRemainingSeconds(testIp));
    }

    @Test
    void testAc14LiveSeededSectionWeightsProduceExact495To50And484To48() {
        // Matches CS301 (20-30-50) seeded scores in LHP_CS301_02:
        // DH52302228: QT=9.00, GK=8.50, CK=1.20 -> 1.80 + 2.55 + 0.60 = 4.95 -> HALF_UP 5.0 (D / 1.0)
        GradeWeights w = GradeCalculationUtil.parseWeights("20-30-50");
        FinalGradeResult exact495 = GradeCalculationUtil.computeFinalGrade(
                new BigDecimal("9.00"), new BigDecimal("8.50"), new BigDecimal("1.20"), w, false, false);
        assertEquals(new BigDecimal("5.0"), exact495.getDiemTKHe10());
        assertEquals("D", exact495.getDiemChu());
        assertEquals(new BigDecimal("1.0"), exact495.getDiemHe4());
        assertTrue(exact495.isPassed());

        // DH52301845: QT=6.50, GK=6.00, CK=3.48 -> 1.30 + 1.80 + 1.74 = 4.84 -> HALF_UP 4.8 (D / 1.0)
        FinalGradeResult exact484 = GradeCalculationUtil.computeFinalGrade(
                new BigDecimal("6.50"), new BigDecimal("6.00"), new BigDecimal("3.48"), w, false, false);
        assertEquals(new BigDecimal("4.8"), exact484.getDiemTKHe10());
        assertEquals("D", exact484.getDiemChu());
        assertEquals(new BigDecimal("1.0"), exact484.getDiemHe4());
        assertTrue(exact484.isPassed());
    }

    @Test
    void testAc15SegregationOfDutiesSelfApprovalGuard() {
        AppException selfApprove = assertThrows(AppException.class, () ->
                GradeCalculationUtil.assertNotSelfApproval("CV_MINHNV", "cv_minhnv"));
        assertEquals(403, selfApprove.getHttpStatus());
        assertEquals(ErrorCodes.ERR_RBAC_002.getCode(), selfApprove.getCode());

        assertDoesNotThrow(() -> GradeCalculationUtil.assertNotSelfApproval("TP_HAINQ", "CV_MINHNV"));
    }

    @Test
    void testAc09VietQrDynamicMethod12AndQuickLinkImageUrlParity() {
        String ref = VietQrEmvCoUtil.generateReference("HK1_2627", "DH52403110");
        BigDecimal amount = new BigDecimal("10634520");
        String payload = VietQrEmvCoUtil.buildEmvCoNapas247Payload("970436", "0071001234567", amount, ref);
        assertTrue(payload.startsWith("000201010212"), "VietQR payload must declare EMVCo Method 12");
        assertTrue(payload.contains(ref));
        assertTrue(VietQrEmvCoUtil.verifyEmvCoCrc(payload));

        String imgUrl = VietQrEmvCoUtil.buildQuickLinkImageUrl(
                "970436", "0071001234567", "TRUONG DAI HOC CONG NGHE SAI GON", amount, ref);
        assertTrue(imgUrl.startsWith("https://img.vietqr.io/image/970436-0071001234567-"));
        assertTrue(imgUrl.contains("amount=10634520"));
        assertTrue(imgUrl.contains("addInfo=" + ref));
    }

    @Test
    void testAc18DrlRankingAndPrivateFileGuidSecurityValidation() {
        assertEquals("Xuất sắc", ValidationUtil.classifyDrl(90));
        assertEquals("Tốt", ValidationUtil.classifyDrl(80));
        assertEquals("Khá", ValidationUtil.classifyDrl(65));
        assertEquals("Trung bình", ValidationUtil.classifyDrl(50));
        assertEquals("Yếu", ValidationUtil.classifyDrl(35));
        assertEquals("Kém", ValidationUtil.classifyDrl(34));

        assertEquals(70, DrlAndEvaluationUtil.calculateAutoTransitionC1Score(70, 0, 0));

        assertDoesNotThrow(() -> FileStorageService.validateSafeGuidFileName("a1b2c3d4-0001-4a5b-8c9d-000000000101.pdf"));
        assertThrows(AppException.class, () -> FileStorageService.validateSafeGuidFileName("../secret.pdf"));
        assertThrows(AppException.class, () -> FileStorageService.validateSafeGuidFileName("sub/file.png"));
    }
}
