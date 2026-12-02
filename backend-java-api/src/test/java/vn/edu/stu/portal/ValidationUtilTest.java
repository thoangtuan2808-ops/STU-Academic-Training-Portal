package vn.edu.stu.portal;

import org.junit.jupiter.api.Test;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ValidationUtil;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class ValidationUtilTest {

    @Test
    void testAll39ErrorCodesPresent() {
        assertEquals(39, ErrorCodes.values().length, "FRS Table 1.4 defines exactly 39 ERR-* codes");
    }

    @Test
    void testVal01DatesAndIso() {
        assertTrue(ValidationUtil.isValidIsoDateTime("2026-12-02T20:41:48+07:00"));
        assertTrue(ValidationUtil.isValidIsoDate("2026-12-02"));
        assertFalse(ValidationUtil.isValidIsoDate("02/12/2026"));
    }

    @Test
    void testVal02PasswordPolicy() {
        assertTrue(ValidationUtil.isValidPassword("Stu@2026"));
        assertFalse(ValidationUtil.isValidPassword("short1A"));
        assertFalse(ValidationUtil.isValidPassword("alllowercase123"));
        assertFalse(ValidationUtil.isValidPassword("ALLUPPERCASE123"));
        assertFalse(ValidationUtil.isValidPassword("NoDigitsHere!"));
    }

    @Test
    void testVal03AndVal04OtpEmailCccd() {
        assertTrue(ValidationUtil.isValidOtpCode("019283"));
        assertFalse(ValidationUtil.isValidOtpCode("12345"));
        assertFalse(ValidationUtil.isValidOtpCode("12345a"));

        assertTrue(ValidationUtil.isValidSchoolEmail("dh52302228@stu.edu.vn"));
        assertFalse(ValidationUtil.isValidSchoolEmail("user@gmail.com"));

        assertTrue(ValidationUtil.isValidCccd("079205001234"));
        assertFalse(ValidationUtil.isValidCccd("07920500123"));
    }

    @Test
    void testVal05AndVal06RoundingAnd5LevelGrades() {
        // BR-14: 4.95 -> 5.0; 4.84 -> 4.8; 4.80/4.90 unchanged
        assertEquals(new BigDecimal("5.0"), ValidationUtil.roundGradeHalfUp1(new BigDecimal("4.95")));
        assertEquals(new BigDecimal("4.8"), ValidationUtil.roundGradeHalfUp1(new BigDecimal("4.84")));
        assertEquals(new BigDecimal("4.8"), ValidationUtil.roundGradeHalfUp1(new BigDecimal("4.80")));
        assertEquals(new BigDecimal("4.9"), ValidationUtil.roundGradeHalfUp1(new BigDecimal("4.90")));

        assertTrue(ValidationUtil.isValidWeightSum(20, 30, 50));
        assertFalse(ValidationUtil.isValidWeightSum(20, 30, 40));

        // VAL-06: 5 fixed grades A/B/C/D/F (no '+')
        assertEquals("A", ValidationUtil.convertGradeScale(new BigDecimal("8.5"), false, false).getDiemChu());
        assertEquals(new BigDecimal("4.0"), ValidationUtil.convertGradeScale(new BigDecimal("8.5"), false, false).getDiemHe4());
        assertEquals("B", ValidationUtil.convertGradeScale(new BigDecimal("7.0"), false, false).getDiemChu());
        assertEquals("C", ValidationUtil.convertGradeScale(new BigDecimal("5.5"), false, false).getDiemChu());
        assertEquals("D", ValidationUtil.convertGradeScale(new BigDecimal("4.0"), false, false).getDiemChu());
        assertEquals("F", ValidationUtil.convertGradeScale(new BigDecimal("3.9"), false, false).getDiemChu());
        assertEquals("F", ValidationUtil.convertGradeScale(new BigDecimal("9.5"), true, false).getDiemChu());
        assertEquals("F", ValidationUtil.convertGradeScale(new BigDecimal("9.5"), false, true).getDiemChu());
    }

    @Test
    void testVal07DrlAndVal08Currency() {
        assertTrue(ValidationUtil.isValidDrlCriteria(20, 25, 20, 25, 10));
        assertFalse(ValidationUtil.isValidDrlCriteria(21, 25, 20, 25, 10));
        assertEquals(100, ValidationUtil.clampDrlTotal(112));
        assertEquals(0, ValidationUtil.clampDrlTotal(-5));
        assertEquals("Xuất sắc", ValidationUtil.classifyDrl(90));
        assertEquals("Tốt", ValidationUtil.classifyDrl(80));
        assertEquals("Khá", ValidationUtil.classifyDrl(65));
        assertEquals("Trung bình", ValidationUtil.classifyDrl(50));
        assertEquals("Yếu", ValidationUtil.classifyDrl(35));
        assertEquals("Kém", ValidationUtil.classifyDrl(34));

        assertTrue(ValidationUtil.isValidVndAmount(new BigDecimal("9750000")));
        assertFalse(ValidationUtil.isValidVndAmount(new BigDecimal("-100")));
        assertEquals(BigDecimal.ZERO, ValidationUtil.calculateRemainingDebt(new BigDecimal("5000"), new BigDecimal("6000")));
    }

    @Test
    void testVal12ToVal17() {
        String ref = ValidationUtil.generateVietQrRef("HK1_2627", "DH52302228");
        assertTrue(ValidationUtil.isValidVietQrRef(ref));
        assertTrue(ValidationUtil.isValidBankTransactionId("FT261008819201"));
        assertFalse(ValidationUtil.isValidBankTransactionId(" FT261008819201"));

        String rvBase64 = Base64.getEncoder().encodeToString(new byte[]{0, 0, 0, 0, 0, 0, 7, 1});
        assertEquals(8, ValidationUtil.decodeRowVersionOrThrow(rvBase64).length);

        // VAL-15: Chính +14d, Hè +5d
        LocalDate lockDate = LocalDate.of(2026, 12, 1);
        assertTrue(ValidationUtil.isValidTuitionDeadline(lockDate, LocalDate.of(2026, 12, 15), "Chính"));
        assertFalse(ValidationUtil.isValidTuitionDeadline(lockDate, LocalDate.of(2026, 12, 14), "Chính"));
        assertTrue(ValidationUtil.isValidTuitionDeadline(lockDate, LocalDate.of(2026, 12, 6), "Hè"));
        assertFalse(ValidationUtil.isValidTuitionDeadline(lockDate, LocalDate.of(2026, 12, 5), "Hè"));

        // VAL-16 Pagination
        ValidationUtil.PageRequest pr = ValidationUtil.parsePagination("2", "25", "TUAN", "asc");
        assertEquals(25, pr.getOffset());
        assertEquals("ASC", pr.getSortDir());
        assertThrows(AppException.class, () -> ValidationUtil.parsePagination("0", "20", "", "DESC"));
        assertThrows(AppException.class, () -> ValidationUtil.parsePagination("1", "200", "", "DESC"));

        // VAL-17 MaSV, MaLopHC, MaHocKy
        assertTrue(ValidationUtil.isValidMaSVFormat("DH52302228"));
        assertTrue(ValidationUtil.matchesMaSVPrefix("DH52302228", "DH", "5", "D23"));
        assertFalse(ValidationUtil.matchesMaSVPrefix("DH52402228", "DH", "5", "D23"));
        assertTrue(ValidationUtil.isValidMaLopHC("D23_TH03"));
        assertTrue(ValidationUtil.isValidMaHocKy("HK1_2627"));
        assertFalse(ValidationUtil.isValidMaHocKy("HK4_2627"));
    }
}
