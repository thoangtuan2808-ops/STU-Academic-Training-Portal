package vn.edu.stu.portal;

import org.junit.jupiter.api.Test;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.service.StudentService;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests verifying Phase 3 (c):
 * - VAL-17 strict identifier rules for MaSV (INSERT cross-table check -> 422 ERR-VAL-002),
 *   MaLopHC (D23_TH03), MaHocKy (HK1_2627).
 * - VAL-17 UPDATE exemption when changing MaLopHC (student keeps original MaSV).
 * - Permanent freeze of 'Đã tốt nghiệp' profiles (409 ERR-GRAD-002) & dynamic age calculation.
 */
class Val17StudentCodeTest {

    @Test
    void testVal17InsertValidStudentCodesAcrossLevelsFacultiesAndCohorts() {
        // Đại học (DH) + CNTT (5) + D23 (23) -> DH52302228
        assertDoesNotThrow(() -> StudentService.validateStudentCodeOnInsert(
                "DH52302228", "D23_TH03", "DH", "5", "D23"));

        // Cao đẳng (CD) + QTKD (7) + D24 (24) -> CD72400001
        assertDoesNotThrow(() -> StudentService.validateStudentCodeOnInsert(
                "CD72400001", "C24_QT01", "CD", "7", "D24"));

        // Liên thông (LT) + Điện-Điện tử (3) + D25 (25) -> LT32500999
        assertDoesNotThrow(() -> StudentService.validateStudentCodeOnInsert(
                "LT32500999", "L25_DD01", "LT", "3", "D25"));
    }

    @Test
    void testVal17InsertMismatchesThrow422ErrVal002() {
        // Wrong KyHieuBacHe (CD instead of DH)
        AppException wrongLevel = assertThrows(AppException.class, () ->
                StudentService.validateStudentCodeOnInsert("CD52302228", "D23_TH03", "DH", "5", "D23"));
        assertEquals(422, wrongLevel.getHttpStatus());
        assertEquals(ErrorCodes.ERR_VAL_002.getCode(), wrongLevel.getCode());

        // Wrong MaSoKhoa (7 instead of 5)
        AppException wrongFaculty = assertThrows(AppException.class, () ->
                StudentService.validateStudentCodeOnInsert("DH72302228", "D23_TH03", "DH", "5", "D23"));
        assertEquals(422, wrongFaculty.getHttpStatus());
        assertEquals(ErrorCodes.ERR_VAL_002.getCode(), wrongFaculty.getCode());

        // Wrong 2-digit NienKhoa (24 instead of 23)
        AppException wrongCohort = assertThrows(AppException.class, () ->
                StudentService.validateStudentCodeOnInsert("DH52402228", "D23_TH03", "DH", "5", "D23"));
        assertEquals(422, wrongCohort.getHttpStatus());
        assertEquals(ErrorCodes.ERR_VAL_002.getCode(), wrongCohort.getCode());

        // Malformed format (only 9 chars or non-digit tail)
        AppException shortCode = assertThrows(AppException.class, () ->
                StudentService.validateStudentCodeOnInsert("DH5230222", "D23_TH03", "DH", "5", "D23"));
        assertEquals(422, shortCode.getHttpStatus());
        assertEquals(ErrorCodes.ERR_VAL_002.getCode(), shortCode.getCode());

        AppException nonDigitTail = assertThrows(AppException.class, () ->
                StudentService.validateStudentCodeOnInsert("DH5230222X", "D23_TH03", "DH", "5", "D23"));
        assertEquals(ErrorCodes.ERR_VAL_002.getCode(), nonDigitTail.getCode());
    }

    @Test
    void testVal17UpdateExemptionAndGraduatedProfileFreeze() {
        // Student DH52400119 (Bảo lưu) transfers from D24_TH02 -> D23_TH03:
        // Update guard allows editing non-graduated student without running VAL-17 prefix check!
        assertDoesNotThrow(() -> StudentService.validateStudentUpdateEligibility("Bảo lưu", "Bảo lưu"));
        assertDoesNotThrow(() -> StudentService.validateStudentUpdateEligibility("Đang học", null));

        // Direct modification of TrangThaiHocVu on profile update is rejected (must use UC-11 / API-029)
        AppException directStatusChange = assertThrows(AppException.class, () ->
                StudentService.validateStudentUpdateEligibility("Đang học", "Bảo lưu"));
        assertEquals(400, directStatusChange.getHttpStatus());
        assertEquals(ErrorCodes.ERR_VAL_001.getCode(), directStatusChange.getCode());

        // Graduated student ('Đã tốt nghiệp') is permanently frozen -> 409 ERR-GRAD-002
        AppException frozen = assertThrows(AppException.class, () ->
                StudentService.validateStudentUpdateEligibility("Đã tốt nghiệp", null));
        assertEquals(409, frozen.getHttpStatus());
        assertEquals(ErrorCodes.ERR_GRAD_002.getCode(), frozen.getCode());
    }

    @Test
    void testVal17ClassAndSemesterCodeFormatsAndDynamicAge() {
        assertTrue(ValidationUtil.isValidMaLopHC("D23_TH03"));
        assertTrue(ValidationUtil.isValidMaLopHC("D25_CLC01"));
        assertFalse(ValidationUtil.isValidMaLopHC("23_TH03"));
        assertFalse(ValidationUtil.isValidMaLopHC("D23TH03"));

        assertTrue(ValidationUtil.isValidMaHocKy("HK1_2627"));
        assertTrue(ValidationUtil.isValidMaHocKy("HK3_2627"));
        assertFalse(ValidationUtil.isValidMaHocKy("HK4_2627"));
        assertFalse(ValidationUtil.isValidMaHocKy("HK1_26"));

        // Dynamic age = Year(NOW) - Year(NgaySinh) (API-026)
        assertEquals(21, StudentService.calculateDynamicAge(
                LocalDate.of(2005, 5, 15), LocalDate.of(2026, 12, 3)));
    }
}
