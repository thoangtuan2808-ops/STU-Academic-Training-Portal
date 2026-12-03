package vn.edu.stu.portal;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.GradeCalculationUtil;
import vn.edu.stu.portal.common.GradeCalculationUtil.AttendanceMetrics;
import vn.edu.stu.portal.common.GradeCalculationUtil.BlindGradeRowDto;
import vn.edu.stu.portal.common.GradeCalculationUtil.CourseAttempt;
import vn.edu.stu.portal.common.GradeCalculationUtil.CpaSummary;
import vn.edu.stu.portal.common.GradeCalculationUtil.FinalGradeResult;
import vn.edu.stu.portal.common.GradeCalculationUtil.GradeWeights;
import vn.edu.stu.portal.common.ReceiptPdfGenerator;
import vn.edu.stu.portal.common.RegistrationRuleEvaluator;
import vn.edu.stu.portal.common.ScheduleConflictUtil;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.common.VietQrEmvCoUtil;
import vn.edu.stu.portal.common.WorkingHoursCalculator;
import vn.edu.stu.portal.config.JsonUtil;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive Phase 4 JUnit 5 verification suite covering Modules 5 & 6 (UC-25..UC-37 | API-060..API-089):
 * 1. BR-14 HALF_UP 1-decimal grade rounding (4.95 -> 5.0, 4.84 -> 4.8, 4.80 -> 4.8, 4.90 -> 4.9) & weighted scores.
 * 2. VAL-06 fixed 5-level grade scale (A/B/C/D/F strictly without '+') & MAX-per-course CPA calculation.
 * 3. UC-29 / BR-11 24h administrative working-hours counter excluding Saturdays, Sundays, and LichNghiLeJSON holidays.
 * 4. BR-13 strict 5-column anonymity on BlindGradeRowDto JSON & BM-EXAM-02.xlsx export (zero MaSV/HoTen/MaLopHC).
 * 5. BR-02 / BR-08 / BR-15 Segregation of Duties self-approval guard (403 ERR-RBAC-002).
 * 6. Mandatory tuition & refund formula SoTinChi * DonGiaTinChi * HeSoHocPhi, VietQR EMVCo Method 12 + CRC16,
 *    OpenPDF BM-FIN-01.pdf generation, and BR-12 attendance conversion FLOOR(SoLanTre / 2).
 */
class Phase4FinanceAndExamTest {

    // ==================== 1. BR-14 HALF_UP Rounding ====================

    @Test
    void testBr14HalfUpRoundingExactCases() {
        assertEquals(new BigDecimal("5.0"), GradeCalculationUtil.roundHalfUp1(new BigDecimal("4.95")));
        assertEquals(new BigDecimal("4.8"), GradeCalculationUtil.roundHalfUp1(new BigDecimal("4.84")));
        assertEquals(new BigDecimal("4.8"), GradeCalculationUtil.roundHalfUp1(new BigDecimal("4.80")));
        assertEquals(new BigDecimal("4.9"), GradeCalculationUtil.roundHalfUp1(new BigDecimal("4.90")));
        assertEquals(new BigDecimal("8.5"), GradeCalculationUtil.roundHalfUp1(new BigDecimal("8.45")));
        assertEquals(new BigDecimal("8.4"), GradeCalculationUtil.roundHalfUp1(new BigDecimal("8.44")));

        // Weighted 20-30-50 producing 4.95 -> rounds HALF_UP to 5.0 (D / 1.0)
        // 5.0*20% + 5.0*30% + 4.9*50% = 1.00 + 1.50 + 2.45 = 4.95 -> 5.0
        GradeWeights w203050 = GradeCalculationUtil.parseWeights("20-30-50");
        FinalGradeResult r495 = GradeCalculationUtil.computeFinalGrade(
                new BigDecimal("5.00"), new BigDecimal("5.00"), new BigDecimal("4.90"), w203050, false, false);
        assertEquals(new BigDecimal("5.0"), r495.getDiemTKHe10());
        assertEquals("D", r495.getDiemChu());
        assertEquals(new BigDecimal("1.0"), r495.getDiemHe4());
        assertTrue(r495.isPassed());

        // Weighted 20-30-50 producing 4.84 -> rounds HALF_UP to 4.8 (D / 1.0)
        // 4.2*20% + 5.0*30% + 5.0*50% = 0.84 + 1.50 + 2.50 = 4.84 -> 4.8
        FinalGradeResult r484 = GradeCalculationUtil.computeFinalGrade(
                new BigDecimal("4.20"), new BigDecimal("5.00"), new BigDecimal("5.00"), w203050, false, false);
        assertEquals(new BigDecimal("4.8"), r484.getDiemTKHe10());

        // Weighted 20-20-60 producing exact 4.80 and 4.90 stay untouched (no double rounding)
        GradeWeights w202060 = GradeCalculationUtil.parseWeights("20-20-60");
        FinalGradeResult r480 = GradeCalculationUtil.computeFinalGrade(
                new BigDecimal("4.80"), new BigDecimal("4.80"), new BigDecimal("4.80"), w202060, false, false);
        assertEquals(new BigDecimal("4.8"), r480.getDiemTKHe10());

        FinalGradeResult r490 = GradeCalculationUtil.computeFinalGrade(
                new BigDecimal("4.90"), new BigDecimal("4.90"), new BigDecimal("4.90"), w202060, false, false);
        assertEquals(new BigDecimal("4.9"), r490.getDiemTKHe10());
    }

    // ==================== 2. VAL-06 Fixed 5-Level Conversion & MAX-per-Course CPA ====================

    @Test
    void testVal06FiveLevelConversionAndCumulativeCpa() {
        // Strict 5 levels: A (8.5-10.0), B (7.0-8.4), C (5.5-6.9), D (4.0-5.4), F (< 4.0) — NO '+' grades
        assertGrade("A", "4.0", true, new BigDecimal("10.0"));
        assertGrade("A", "4.0", true, new BigDecimal("8.5"));
        assertGrade("B", "3.0", true, new BigDecimal("8.4"));
        assertGrade("B", "3.0", true, new BigDecimal("7.0"));
        assertGrade("C", "2.0", true, new BigDecimal("6.9"));
        assertGrade("C", "2.0", true, new BigDecimal("5.5"));
        assertGrade("D", "1.0", true, new BigDecimal("5.4"));
        assertGrade("D", "1.0", true, new BigDecimal("4.0"));
        assertGrade("F", "0.0", false, new BigDecimal("3.9"));
        assertGrade("F", "0.0", false, new BigDecimal("0.0"));

        // Banned or absent -> forced 0.0 / F regardless of QT/GK
        GradeWeights w = GradeCalculationUtil.parseWeights("20-30-50");
        FinalGradeResult banned = GradeCalculationUtil.computeFinalGrade(
                new BigDecimal("9.5"), new BigDecimal("9.5"), new BigDecimal("9.5"), w, true, false);
        assertEquals(new BigDecimal("0.0"), banned.getDiemTKHe10());
        assertEquals("F", banned.getDiemChu());
        assertEquals(new BigDecimal("0.0"), banned.getDiemHe4());
        assertFalse(banned.isPassed());

        FinalGradeResult absent = GradeCalculationUtil.computeFinalGrade(
                new BigDecimal("9.0"), new BigDecimal("9.0"), new BigDecimal("0.0"), w, false, true);
        assertEquals(new BigDecimal("0.0"), absent.getDiemTKHe10());
        assertEquals("F", absent.getDiemChu());
        assertFalse(absent.isPassed());

        // Cumulative CPA & TinChiTichLuy: take MAX per MaMonHoc, never double-count retaken course credits
        // CS101 (3 TC): first F (0.0), retaken B (3.0) -> counts once as 3 TC * 3.0 = 9.0
        // CS102 (4 TC): first D (1.0), improved A (4.0) -> counts once as 4 TC * 4.0 = 16.0
        // CS103 (3 TC): F (0.0) -> not earned, still in CPA denominator (3 TC * 0.0 = 0.0)
        // Earned credits = 3 + 4 = 7 TC; CPA = (9.0 + 16.0 + 0.0) / 10 = 2.50
        CpaSummary cpa = GradeCalculationUtil.computeCumulativeCpaAndCredits(List.of(
                new CourseAttempt("CS101", 3, new BigDecimal("0.0")),
                new CourseAttempt("CS101", 3, new BigDecimal("3.0")),
                new CourseAttempt("CS102", 4, new BigDecimal("1.0")),
                new CourseAttempt("CS102", 4, new BigDecimal("4.0")),
                new CourseAttempt("CS103", 3, new BigDecimal("0.0"))
        ));
        assertEquals(7, cpa.getTinChiTichLuy());
        assertEquals(10, cpa.getTongTinChiTinhCPA());
        assertEquals(new BigDecimal("2.50"), cpa.getCpaToanKhoa());

        // Semester GPA reflects actual term attempts (e.g. CS101=3.0 (3TC), CS103=0.0 (3TC) -> 1.50)
        BigDecimal termGpa = GradeCalculationUtil.computeSemesterGpa(List.of(
                new CourseAttempt("CS101", 3, new BigDecimal("3.0")),
                new CourseAttempt("CS103", 3, new BigDecimal("0.0"))
        ));
        assertEquals(new BigDecimal("1.50"), termGpa);
    }

    private static void assertGrade(String expectedLetter, String expectedScale4, boolean expectedPass, BigDecimal score10) {
        ValidationUtil.GradeConversion c = GradeCalculationUtil.convertFiveLevelGrade(score10, false, false);
        assertEquals(expectedLetter, c.getDiemChu(), "Unexpected letter for " + score10);
        assertFalse(c.getDiemChu().contains("+"), "VAL-06 forbids '+' grades");
        assertEquals(new BigDecimal(expectedScale4), c.getDiemHe4(), "Unexpected 4-scale for " + score10);
        assertEquals(expectedPass, c.isPassed());
    }

    // ==================== 3. 24h Working Hours Counter (Excluding Sat/Sun & Holidays) ====================

    @Test
    void testWorkingHours24hExcludesWeekendsAndLichNghiLeJson() {
        String lichNghiLeJson = "["
                + "{\"maKyNghi\":\"LE_3004\",\"tenNgayLe\":\"Giải phóng miền Nam & Quốc tế Lao động\","
                + "\"tuNgay\":\"2026-04-30\",\"denNgay\":\"2026-05-01\"}"
                + "]";
        List<ScheduleConflictUtil.HolidayItem> holidays = WorkingHoursCalculator.parseHolidaysJson(lichNghiLeJson);
        assertEquals(1, holidays.size());

        // Case A: Pure weekday exact boundary (Tue 2026-04-07 10:00 -> Wed 2026-04-08 10:00 = exactly 24.0h -> NOT overdue)
        LocalDateTime tue10 = LocalDateTime.of(2026, 4, 7, 10, 0, 0);
        LocalDateTime wed10 = LocalDateTime.of(2026, 4, 8, 10, 0, 0);
        assertEquals(86_400L, WorkingHoursCalculator.calculateWorkingSeconds(tue10, wed10, holidays));
        assertFalse(WorkingHoursCalculator.isOverdue24hWorkingHours(tue10, wed10, holidays));
        assertTrue(WorkingHoursCalculator.isOverdue24hWorkingHours(tue10, wed10.plusSeconds(1), holidays));

        // Case B: Spans Saturday (2026-04-11) & Sunday (2026-04-12)
        // Submitted Fri 2026-04-10 14:00 -> Checked Mon 2026-04-13 13:59:59 => Fri (10h) + Mon (13h59m59s) = 23h59m59s -> NOT overdue
        LocalDateTime fri14 = LocalDateTime.of(2026, 4, 10, 14, 0, 0);
        LocalDateTime monBefore24h = LocalDateTime.of(2026, 4, 13, 13, 59, 59);
        LocalDateTime monAfter24h = LocalDateTime.of(2026, 4, 13, 14, 0, 1);
        assertEquals(86_399L, WorkingHoursCalculator.calculateWorkingSeconds(fri14, monBefore24h, holidays));
        assertFalse(WorkingHoursCalculator.isOverdue24hWorkingHours(fri14, monBefore24h, holidays));
        assertEquals(86_401L, WorkingHoursCalculator.calculateWorkingSeconds(fri14, monAfter24h, holidays));
        assertTrue(WorkingHoursCalculator.isOverdue24hWorkingHours(fri14, monAfter24h, holidays));

        // Case C: Spans BOTH Holidays (Thu 2026-04-30 & Fri 2026-05-01) AND Weekend (Sat 2026-05-02 & Sun 2026-05-03)
        // Submitted Wed 2026-04-29 16:00 -> Wed contributes 8h (16:00..24:00); Thu/Fri/Sat/Sun = 0h!
        // Mon 2026-05-04 15:59:59 -> Mon contributes 15h59m59s -> Total = 23h59m59s -> NOT overdue!
        // Mon 2026-05-04 16:00:01 -> Total = 24h00m01s -> OVERDUE!
        LocalDateTime wedBeforeHoliday = LocalDateTime.of(2026, 4, 29, 16, 0, 0);
        LocalDateTime monAfterHolidayJustUnder = LocalDateTime.of(2026, 5, 4, 15, 59, 59);
        LocalDateTime monAfterHolidayJustOver = LocalDateTime.of(2026, 5, 4, 16, 0, 1);
        assertEquals(86_399L, WorkingHoursCalculator.calculateWorkingSeconds(wedBeforeHoliday, monAfterHolidayJustUnder, holidays));
        assertFalse(WorkingHoursCalculator.isOverdue24hWorkingHours(wedBeforeHoliday, monAfterHolidayJustUnder, holidays));
        assertEquals(86_401L, WorkingHoursCalculator.calculateWorkingSeconds(wedBeforeHoliday, monAfterHolidayJustOver, holidays));
        assertTrue(WorkingHoursCalculator.isOverdue24hWorkingHours(wedBeforeHoliday, monAfterHolidayJustOver, holidays));

        // Case D: Submitted on Saturday -> 0h counted during weekend, clock starts Mon 00:00
        LocalDateTime sat11 = LocalDateTime.of(2026, 4, 11, 11, 0, 0);
        LocalDateTime mon23 = LocalDateTime.of(2026, 4, 13, 23, 0, 0);
        LocalDateTime tue0001 = LocalDateTime.of(2026, 4, 14, 0, 0, 1);
        assertEquals(23 * 3600L, WorkingHoursCalculator.calculateWorkingSeconds(sat11, mon23, holidays));
        assertFalse(WorkingHoursCalculator.isOverdue24hWorkingHours(sat11, mon23, holidays));
        assertTrue(WorkingHoursCalculator.isOverdue24hWorkingHours(sat11, tue0001, holidays));

        // Case E: BR-23 Tuition deadline (<= 23:59:59 is on-time; >= next day 00:00:00 is past deadline)
        LocalDate deadline = LocalDate.of(2026, 10, 15);
        assertTrue(WorkingHoursCalculator.isSubmittedOnTime(LocalDateTime.of(2026, 10, 15, 23, 59, 59), deadline));
        assertFalse(WorkingHoursCalculator.isSubmittedOnTime(LocalDateTime.of(2026, 10, 16, 0, 0, 0), deadline));
        assertFalse(WorkingHoursCalculator.isPastTuitionDeadline(LocalDateTime.of(2026, 10, 15, 23, 59, 59), deadline));
        assertTrue(WorkingHoursCalculator.isPastTuitionDeadline(LocalDateTime.of(2026, 10, 16, 0, 0, 0), deadline));
    }

    // ==================== 4. BR-13 Strict 5-Column Anonymity (DTO JSON & BM-EXAM-02.xlsx) ====================

    @Test
    void testBr13StrictFiveColumnAnonymityInDtoAndBmExam02Excel() throws Exception {
        // 4a. Reflection verification on BlindGradeRowDto: strictly ZERO identity fields
        Set<String> fieldNames = Arrays.stream(BlindGradeRowDto.class.getDeclaredFields())
                .map(Field::getName)
                .collect(Collectors.toSet());
        assertEquals(
                Set.of("stt", "maTuiBaiThi", "soPhachAnDanh", "diemThiPhach", "vangThi", "ghiChuBaiThi"),
                fieldNames
        );
        for (String forbidden : List.of("maSV", "hoTen", "hoTenSV", "maLopHC", "soBaoDanh", "email", "cccd")) {
            assertFalse(fieldNames.contains(forbidden), "BlindGradeRowDto must NEVER contain " + forbidden);
        }

        // 4b. JSON payload verification
        List<BlindGradeRowDto> rows = List.of(
                new BlindGradeRowDto(1, "TUI_261_CS201_01", "PH261-4821A", new BigDecimal("8.50"), false, "Bài làm tốt"),
                new BlindGradeRowDto(2, "TUI_261_CS201_01", "PH261-7392K", new BigDecimal("0.00"), true, "Vắng thi")
        );
        String json = JsonUtil.toJson(rows);
        assertTrue(json.contains("\"soPhachAnDanh\":\"PH261-4821A\""));
        assertTrue(json.contains("\"maTuiBaiThi\":\"TUI_261_CS201_01\""));
        assertFalse(json.toLowerCase().contains("masv"));
        assertFalse(json.toLowerCase().contains("hoten"));
        assertFalse(json.toLowerCase().contains("malophc"));
        assertFalse(json.toLowerCase().contains("sobaodanh"));

        // 4c. BM-EXAM-02.xlsx Apache POI readback verification: EXACTLY 5 columns
        byte[] xlsxBytes = GradeCalculationUtil.buildBmExam02Xlsx("TUI_261_CS201_01", rows);
        assertTrue(ValidationUtil.hasXlsxOoxmlSignature(xlsxBytes), "BM-EXAM-02 must be a valid OOXML .xlsx");

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            Sheet sheet = wb.getSheet("BM-EXAM-02");
            assertNotNull(sheet);

            Row header = sheet.getRow(0);
            assertNotNull(header);
            assertEquals(5, header.getLastCellNum(), "BM-EXAM-02 MUST contain EXACTLY 5 columns (BR-13)");
            assertEquals("STT", header.getCell(0).getStringCellValue());
            assertEquals("MaTuiBaiThi", header.getCell(1).getStringCellValue());
            assertEquals("SoPhachAnDanh", header.getCell(2).getStringCellValue());
            assertEquals("DiemThiPhach / VangThi", header.getCell(3).getStringCellValue());
            assertEquals("GhiChuBaiThi", header.getCell(4).getStringCellValue());

            for (int c = 0; c < header.getLastCellNum(); c++) {
                String h = header.getCell(c).getStringCellValue().toLowerCase();
                assertFalse(h.contains("masv") || h.contains("mssv") || h.contains("hoten") || h.contains("lophc") || h.contains("sbd"));
            }

            Row row1 = sheet.getRow(1);
            assertEquals(5, row1.getLastCellNum());
            assertEquals(1.0, row1.getCell(0).getNumericCellValue(), 0.001);
            assertEquals("TUI_261_CS201_01", row1.getCell(1).getStringCellValue());
            assertEquals("PH261-4821A", row1.getCell(2).getStringCellValue());
            assertEquals(8.5, row1.getCell(3).getNumericCellValue(), 0.001);
            assertEquals("Bài làm tốt", row1.getCell(4).getStringCellValue());

            Row row2 = sheet.getRow(2);
            assertEquals(5, row2.getLastCellNum());
            assertEquals("PH261-7392K", row2.getCell(2).getStringCellValue());
            assertEquals("Vắng thi", row2.getCell(3).getStringCellValue());
        }
    }

    // ==================== 5. Segregation of Duties Guard (403 ERR-RBAC-002) ====================

    @Test
    void testSegregationOfDutiesBlocksSelfApprovalWith403ErrRbac002() {
        // Exact same account -> 403 ERR-RBAC-002
        AppException exactEx = assertThrows(AppException.class, () ->
                GradeCalculationUtil.assertNotSelfApproval("TP_PDT01", "TP_PDT01"));
        assertEquals(403, exactEx.getHttpStatus());
        assertEquals(ErrorCodes.ERR_RBAC_002.getCode(), exactEx.getCode());

        // Case-insensitive + surrounding whitespace -> STILL blocked with 403 ERR-RBAC-002
        AppException caseEx = assertThrows(AppException.class, () ->
                GradeCalculationUtil.assertNotSelfApproval("  nv_pdt01 ", "NV_PDT01"));
        assertEquals(403, caseEx.getHttpStatus());
        assertEquals(ErrorCodes.ERR_RBAC_002.getCode(), caseEx.getCode());

        // Different approver vs creator -> allowed
        assertDoesNotThrow(() -> GradeCalculationUtil.assertNotSelfApproval("TP_PDT01", "NV_PDT01"));
        assertDoesNotThrow(() -> GradeCalculationUtil.assertNotSelfApproval("BGH_HT01", "TP_PDT01"));
    }

    // ==================== 6. Mandatory Tuition Formula, VietQR EMVCo, OpenPDF & Attendance ====================

    @Test
    void testMandatoryTuitionFormulaVietQrOpenPdfAndAttendanceBr12() {
        // 6a. Mandatory tuition/refund formula: SoTinChi * DonGiaTinChi * HeSoHocPhi
        BigDecimal donGia = new BigDecimal("650000");
        assertEquals(new BigDecimal("1950000"), RegistrationRuleEvaluator.calculateTuitionVnd(3, donGia, new BigDecimal("1.00")));
        assertEquals(new BigDecimal("2437500"), RegistrationRuleEvaluator.calculateTuitionVnd(3, donGia, new BigDecimal("1.25")));
        assertEquals(new BigDecimal("2632500"), RegistrationRuleEvaluator.calculateTuitionVnd(3, donGia, new BigDecimal("1.35")));
        assertEquals(new BigDecimal("9750000"), RegistrationRuleEvaluator.calculateTuitionVnd(10, donGia, new BigDecimal("1.50")));

        // 6b. VietQR EMVCo Napas247 Dynamic QR (Method 12) + VAL-12 Reference + CRC16 checksum
        String qrRef = VietQrEmvCoUtil.generateReference("HK1_2627", "DH52302228");
        assertTrue(qrRef.startsWith("STU261DH52302228"));
        assertEquals(20, qrRef.length());
        assertTrue(ValidationUtil.isValidVietQrRef(qrRef));

        String payload = VietQrEmvCoUtil.buildEmvCoNapas247Payload("970436", "0071000888999", new BigDecimal("8550000"), qrRef);
        assertTrue(payload.startsWith("000201010212"), "Must declare EMVCo format 01 & Dynamic Method 12");
        assertTrue(payload.contains("A000000727"), "Must contain NAPAS247 AID");
        assertTrue(payload.contains("QRIBFTTA"), "Must specify Napas247 account transfer service");
        assertTrue(payload.contains("5303704"), "Must specify VND currency 704");
        assertTrue(payload.contains("54078550000"), "Must encode exact VND amount");
        assertTrue(payload.contains(qrRef), "Must embed MaThamChieuQR in Tag 62.08");
        assertTrue(VietQrEmvCoUtil.verifyEmvCoCrc(payload), "Trailing Tag 63 CRC-16/CCITT-FALSE must verify");

        // Tampered payload fails CRC16 check
        String tampered = payload.substring(0, payload.length() - 1) + (payload.endsWith("0") ? "1" : "0");
        assertFalse(VietQrEmvCoUtil.verifyEmvCoCrc(tampered));

        // 6c. OpenPDF BM-FIN-01.pdf generation produces valid %PDF- binary
        ReceiptPdfGenerator.ReceiptData rd = new ReceiptPdfGenerator.ReceiptData();
        rd.maCongNo = 101L;
        rd.soBienLai = "BL-STU-101-2026";
        rd.maSV = "DH52302228";
        rd.hoTenSV = "Nguyễn Hoàng Bảo";
        rd.maLopHC = "D23_TH05";
        rd.maHocKy = "HK1_2627";
        rd.namHoc = "2026-2027";
        rd.maThamChieuQR = qrRef;
        rd.maGDNganHang = "FT262799881122";
        rd.thoiGianDoiSoat = "2026-10-15T14:20:00+07:00";
        rd.nguoiDoiSoat = "Trần Kế Toán (KT_01)";
        rd.hocPhiTC = new BigDecimal("7800000");
        rd.phiBHYT = new BigDecimal("680000");
        rd.coDangKyBHTN = true;
        rd.phiBHTN = new BigDecimal("70000");
        rd.tienMienGiam = BigDecimal.ZERO;
        rd.khauTruKyTruoc = BigDecimal.ZERO;
        rd.tongPhaiThu = new BigDecimal("8550000");
        rd.daThanhToan = new BigDecimal("8550000");
        rd.conNo = BigDecimal.ZERO;

        byte[] pdfBytes = ReceiptPdfGenerator.generateReceiptPdf(rd);
        assertTrue(pdfBytes.length > 1000, "Generated PDF should be non-trivial");
        assertTrue(ValidationUtil.hasPdfMagicBytes(pdfBytes), "Receipt must start with %PDF- magic bytes");

        // 6d. BR-12 Attendance conversion: FLOOR(SoLanTre / 2) & TyLeVang > 20.0% exam ban threshold
        // 45-period course, 3 periods/session: 3 lates -> FLOOR(3/2)=1 session (3p) + 6 direct absent = 9p / 45p = 20.00% -> NOT banned
        AttendanceMetrics boundary20 = GradeCalculationUtil.calculateAttendance(3, 6, 3, 45);
        assertEquals(1, boundary20.getSoBuoiVangQuyDoi());
        assertEquals(9, boundary20.getTongTietVangKP());
        assertEquals(new BigDecimal("20.00"), boundary20.getTyLeVang());
        assertFalse(boundary20.isVuotNguongCamThi(), "Exactly 20.00% is NOT banned (> 20.0% required)");

        // 4 lates -> FLOOR(4/2)=2 sessions (6p) + 6 direct absent = 12p / 45p = 26.67% > 20.0% -> BANNED
        AttendanceMetrics over20 = GradeCalculationUtil.calculateAttendance(4, 6, 3, 45);
        assertEquals(2, over20.getSoBuoiVangQuyDoi());
        assertEquals(12, over20.getTongTietVangKP());
        assertEquals(new BigDecimal("26.67"), over20.getTyLeVang());
        assertTrue(over20.isVuotNguongCamThi());
    }
}
