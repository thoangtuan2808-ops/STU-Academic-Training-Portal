package vn.edu.stu.portal;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil.BiWidgetScope;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil.CurriculumCourseSpec;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil.DismissalEvaluation;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil.Graduation4ConditionResult;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil.PreGraduationEvaluation;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil.RequiredCertificateSpec;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil.ScholarshipCourseRow;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil.ScholarshipEvaluation;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil.StudentCertificateRecord;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil.WarningEvaluation;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil.WarningOutcome;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.GradeCalculationUtil;
import vn.edu.stu.portal.common.GradeCalculationUtil.FinalGradeResult;
import vn.edu.stu.portal.common.GradeCalculationUtil.GradeWeights;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.service.AnalyticsService;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive Phase 5 JUnit 5 verification suite covering Module 7 (UC-38..UC-44 | API-090..API-106):
 * 1. BR-17 & VAL-07: CTSV Section 2 deductions (SHCD -10, Health Check -5, Residence -10; never tuition/BHYT),
 *    overdue C1 auto-transition formula, 5-criteria validation, 6-level DRL ranking, and BM-CTSV-01.xlsx export.
 * 2. BR-19: Section 3 activity bonus capped at 20 vs uncapped CTXH day accumulation.
 * 3. BR-20: Academic Warning, Warning Lift, Dismissal (3 conditions), Scholarship tiers, and dynamic Pre-Graduation
 *    thresholds across heterogeneous cohorts.
 * 4. UC-42: Thesis 3-component scoring (= 100%, BR-14 HALF_UP rounding) & deterministic composite-PK integer ID.
 * 5. BR-21: Dynamic 4-Condition Graduation evaluation across heterogeneous cohorts & NguongApDungJSON snapshot.
 * 6. EXEC-01: BI Dashboard role-based widget scope filtering & 30-second in-memory cache TTL behavior.
 */
class Phase5CtsvGradBiTest {

    // ==================== 1. BR-17 & VAL-07: CTSV Discipline, 5-Criteria DRL & BM-CTSV-01.xlsx ====================

    @Test
    void testBr17DeductionsAutoTransitionVal07AndBmCtsv01Export() throws Exception {
        // 1a. BR-17 Section 2 deductions: -10 SHCD, -5 Health Check, -10 Residence (never tuition/BHYT)
        assertEquals(0, DrlAndEvaluationUtil.calculateDiemTruMuc2(true, true, false));
        assertEquals(10, DrlAndEvaluationUtil.calculateDiemTruMuc2(false, true, false));
        assertEquals(5, DrlAndEvaluationUtil.calculateDiemTruMuc2(true, false, false));
        assertEquals(15, DrlAndEvaluationUtil.calculateDiemTruMuc2(false, false, false));
        assertEquals(25, DrlAndEvaluationUtil.calculateDiemTruMuc2(false, false, true));

        // 1b. Overdue Level 1 auto-transition: CLAMP(70 - DiemTruMuc2 + MIN(20, DiemCongMuc3), 0, 100)
        assertEquals(70, DrlAndEvaluationUtil.calculateAutoTransitionC1Score(70, 0, 0));
        assertEquals(75, DrlAndEvaluationUtil.calculateAutoTransitionC1Score(70, 15, 25)); // 70 - 15 + 20 = 75
        assertEquals(45, DrlAndEvaluationUtil.calculateAutoTransitionC1Score(70, 25, 0));  // 70 - 25 + 0 = 45
        assertEquals(90, DrlAndEvaluationUtil.calculateAutoTransitionC1Score(70, 0, 20));  // 70 - 0 + 20 = 90
        assertEquals(100, DrlAndEvaluationUtil.calculateAutoTransitionC1Score(95, 0, 20)); // Clamped at 100

        // 1c. VAL-07 5-criteria bounds (M1: 0-20 independent of GPA, M2: 0-25, M3: 0-20, M4: 0-25, M5: 0-10)
        assertEquals(80, DrlAndEvaluationUtil.validateAndSumFiveCriteria(18, 20, 12, 22, 8, 20, 12));
        assertEquals(100, DrlAndEvaluationUtil.validateAndSumFiveCriteria(20, 25, 20, 25, 10, null, null));

        // Out-of-range M1 (21 > 20) -> 400 ERR-VAL-001
        AppException m1Ex = assertThrows(AppException.class, () ->
                DrlAndEvaluationUtil.validateAndSumFiveCriteria(21, 20, 10, 20, 5, null, null));
        assertEquals(400, m1Ex.getHttpStatus());
        assertEquals(ErrorCodes.ERR_VAL_001.getCode(), m1Ex.getCode());

        // C1 M2 exceeds (25 - DiemTruMuc2 = 15) -> 400 ERR-VAL-001
        AppException m2Ex = assertThrows(AppException.class, () ->
                DrlAndEvaluationUtil.validateAndSumFiveCriteria(18, 20, 10, 20, 5, 15, 10));
        assertEquals(400, m2Ex.getHttpStatus());
        assertEquals(ErrorCodes.ERR_VAL_001.getCode(), m2Ex.getCode());

        // C1 M3 tampered (submitted 15 != locked 10) -> 400 ERR-VAL-001
        AppException m3Ex = assertThrows(AppException.class, () ->
                DrlAndEvaluationUtil.validateAndSumFiveCriteria(18, 15, 15, 20, 5, 15, 10));
        assertEquals(400, m3Ex.getHttpStatus());
        assertEquals(ErrorCodes.ERR_VAL_001.getCode(), m3Ex.getCode());

        // 1d. 6-level DRL classification boundaries
        assertEquals("Xuất sắc", ValidationUtil.classifyDrl(100));
        assertEquals("Xuất sắc", ValidationUtil.classifyDrl(90));
        assertEquals("Tốt", ValidationUtil.classifyDrl(89));
        assertEquals("Tốt", ValidationUtil.classifyDrl(80));
        assertEquals("Khá", ValidationUtil.classifyDrl(79));
        assertEquals("Khá", ValidationUtil.classifyDrl(65));
        assertEquals("Trung bình", ValidationUtil.classifyDrl(64));
        assertEquals("Trung bình", ValidationUtil.classifyDrl(50));
        assertEquals("Yếu", ValidationUtil.classifyDrl(49));
        assertEquals("Yếu", ValidationUtil.classifyDrl(35));
        assertEquals("Kém", ValidationUtil.classifyDrl(34));
        assertEquals("Kém", ValidationUtil.classifyDrl(0));

        // 1e. BM-CTSV-01.xlsx generation & POI readback
        Map<String, Object> sampleRow = new LinkedHashMap<>();
        sampleRow.put("maPhieuDRL", 1001L);
        sampleRow.put("maSV", "DH52302228");
        sampleRow.put("hoTenSV", "Nguyễn Hoàng Bảo");
        sampleRow.put("maLopHC", "D23_TH05");
        sampleRow.put("maHocKy", "HK1_2627");
        sampleRow.put("diemSan", 70);
        sampleRow.put("kqSHCD", true);
        sampleRow.put("kqKhamSK", true);
        sampleRow.put("trangThaiCuTru", "Đã khai báo");
        sampleRow.put("diemTruMuc2", 0);
        sampleRow.put("diemCongMuc3", 15);
        sampleRow.put("muc1_HocTap", 18);
        sampleRow.put("muc2_NoiQuy", 25);
        sampleRow.put("muc3_HoatDong", 15);
        sampleRow.put("muc4_CongDan", 22);
        sampleRow.put("muc5_CanBoThanhTich", 8);
        sampleRow.put("diemCap1_SV", 88);
        sampleRow.put("diemCap2_CVHT", 88);
        sampleRow.put("diemCap3_CTSV", 88);
        sampleRow.put("xepLoaiDRL", "Tốt");
        sampleRow.put("trangThaiDRL", "Đã chốt Cấp 3");

        byte[] xlsx = DrlAndEvaluationUtil.buildBmCtsv01Xlsx("HK1_2627", List.of(sampleRow));
        assertTrue(ValidationUtil.hasXlsxOoxmlSignature(xlsx));
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet sheet = wb.getSheet("BM-CTSV-01");
            assertNotNull(sheet);
            Row header = sheet.getRow(0);
            assertEquals(22, header.getLastCellNum());
            Row data = sheet.getRow(1);
            assertEquals("DH52302228", data.getCell(2).getStringCellValue());
            assertEquals(88.0, data.getCell(19).getNumericCellValue(), 0.001);
            assertEquals("Tốt", data.getCell(20).getStringCellValue());
            assertEquals("Đã chốt Cấp 3", data.getCell(21).getStringCellValue());
        }
    }

    // ==================== 2. BR-19: Capped M3 Activity Bonus vs Uncapped CTXH Days ====================

    @Test
    void testBr19ActivityBonusCapped20AndCtxhUncapped() {
        int m3 = 0;
        m3 = DrlAndEvaluationUtil.addDiemCongMuc3Capped(m3, 8);
        assertEquals(8, m3);
        m3 = DrlAndEvaluationUtil.addDiemCongMuc3Capped(m3, 7);
        assertEquals(15, m3);
        m3 = DrlAndEvaluationUtil.addDiemCongMuc3Capped(m3, 10);
        assertEquals(20, m3, "DiemCongMuc3 must be capped at 20 points per semester (BR-19)");
        m3 = DrlAndEvaluationUtil.addDiemCongMuc3Capped(m3, 5);
        assertEquals(20, m3);

        BigDecimal ctxh = BigDecimal.ZERO;
        ctxh = DrlAndEvaluationUtil.addCtxhDaysUncapped(ctxh, new BigDecimal("2.5"));
        ctxh = DrlAndEvaluationUtil.addCtxhDaysUncapped(ctxh, new BigDecimal("8.0"));
        ctxh = DrlAndEvaluationUtil.addCtxhDaysUncapped(ctxh, new BigDecimal("12.0"));
        assertEquals(new BigDecimal("22.5"), ctxh, "TongNgayCTXH must accumulate without cap (BR-19)");
    }

    @Test
    void testDrlCumulativeSummaryCalculationAndSixLevelRanking() {
        // 6 historical locked semesters (matching DH52302228 D23 migration: 88,90,92,91,94,93 -> avg 91.33 Xuất sắc)
        // plus 1 open HK1_2627 form that must NOT be counted in lockedSemesters / averageDrl
        List<Map<String, Object>> history = List.of(
                Map.of("maHocKy", "HK1_2627", "tongDiem", 70, "trangThaiDRL", "Sinh viên đang chấm"),
                Map.of("maHocKy", "HK2_2526", "diemCap3_CTSV", 93, "tongDiem", 93, "trangThaiDRL", "Đã chốt cấp Trường"),
                Map.of("maHocKy", "HK1_2526", "diemCap3_CTSV", 94, "tongDiem", 94, "trangThaiDRL", "Đã chốt cấp Trường"),
                Map.of("maHocKy", "HK2_2425", "diemCap3_CTSV", 91, "tongDiem", 91, "trangThaiDRL", "Đã chốt cấp Trường"),
                Map.of("maHocKy", "HK1_2425", "diemCap3_CTSV", 92, "tongDiem", 92, "trangThaiDRL", "Đã chốt cấp Trường"),
                Map.of("maHocKy", "HK2_2324", "diemCap3_CTSV", 90, "tongDiem", 90, "trangThaiDRL", "Đã chốt cấp Trường"),
                Map.of("maHocKy", "HK1_2324", "diemCap3_CTSV", 88, "tongDiem", 88, "trangThaiDRL", "Đã chốt cấp Trường")
        );

        Map<String, Object> summary = DrlAndEvaluationUtil.computeDrlSummary(history, new BigDecimal("17.5"));
        assertEquals(7, summary.get("totalSemesters"));
        assertEquals(6, summary.get("lockedSemesters"));
        assertEquals(new BigDecimal("91.33"), summary.get("averageDrl"));
        assertEquals("Xuất sắc", summary.get("overallRank"));
        assertEquals(new BigDecimal("17.5"), summary.get("totalCtxhDays"));

        // HALF_UP rounding boundary check: (89 + 90) / 2 = 89.50 -> Tốt (not 90)
        Map<String, Object> halfUp = DrlAndEvaluationUtil.computeDrlSummary(List.of(
                Map.of("tongDiem", 89, "trangThaiDRL", "Đã chốt cấp Trường"),
                Map.of("tongDiem", 90, "trangThaiDRL", "Đã chốt cấp Trường")
        ), new BigDecimal("5.0"));
        assertEquals(new BigDecimal("89.50"), halfUp.get("averageDrl"));
        assertEquals("Tốt", halfUp.get("overallRank"));

        // 0 locked semesters -> averageDrl = 0.00
        Map<String, Object> noneLocked = DrlAndEvaluationUtil.computeDrlSummary(List.of(
                Map.of("tongDiem", 85, "trangThaiDRL", "Chờ CVHT duyệt")
        ), BigDecimal.ZERO);
        assertEquals(1, noneLocked.get("totalSemesters"));
        assertEquals(0, noneLocked.get("lockedSemesters"));
        assertEquals(new BigDecimal("0.00"), noneLocked.get("averageDrl"));
        assertEquals("Chưa xếp loại", noneLocked.get("overallRank"));

        // All 6-level rank thresholds on BigDecimal average
        assertEquals("Xuất sắc", DrlAndEvaluationUtil.classifyDrlAverage(new BigDecimal("90.00")));
        assertEquals("Tốt", DrlAndEvaluationUtil.classifyDrlAverage(new BigDecimal("80.00")));
        assertEquals("Khá", DrlAndEvaluationUtil.classifyDrlAverage(new BigDecimal("65.00")));
        assertEquals("Trung bình", DrlAndEvaluationUtil.classifyDrlAverage(new BigDecimal("50.00")));
        assertEquals("Yếu", DrlAndEvaluationUtil.classifyDrlAverage(new BigDecimal("35.00")));
        assertEquals("Kém", DrlAndEvaluationUtil.classifyDrlAverage(new BigDecimal("34.99")));
    }

    // ==================== 3. BR-20: Academic Warning, Dismissal, Scholarship & Dynamic Pre-Graduation ====================

    @Test
    void testBr20AcademicWarningLiftDismissalAndScholarship() {
        // 3a. Year-of-study & dynamic warning thresholds
        assertEquals(1, DrlAndEvaluationUtil.resolveYearOfStudy("D26", "2026-2027", "HK1_2627"));
        assertEquals(new BigDecimal("0.80"), DrlAndEvaluationUtil.resolveGpaWarningThreshold(1, "HK1_2627"));
        assertEquals(new BigDecimal("1.00"), DrlAndEvaluationUtil.resolveGpaWarningThreshold(1, "HK2_2627"));
        assertEquals(new BigDecimal("1.20"), DrlAndEvaluationUtil.resolveCpaWarningThreshold(1));
        assertEquals(new BigDecimal("1.40"), DrlAndEvaluationUtil.resolveCpaWarningThreshold(2));
        assertEquals(new BigDecimal("1.60"), DrlAndEvaluationUtil.resolveCpaWarningThreshold(3));
        assertEquals(new BigDecimal("1.80"), DrlAndEvaluationUtil.resolveCpaWarningThreshold(4));
        assertEquals(new BigDecimal("1.80"), DrlAndEvaluationUtil.resolveCpaWarningThreshold(5));

        // Y1 HK1 GPA 0.79 -> WARN; GPA 0.80 & CPA 1.20 -> NONE
        WarningEvaluation y1Warn = DrlAndEvaluationUtil.evaluateAcademicWarning(
                "Đang học", new BigDecimal("0.79"), new BigDecimal("1.50"), 1, "HK1_2627");
        assertEquals(WarningOutcome.WARN, y1Warn.outcome);

        WarningEvaluation y1Safe = DrlAndEvaluationUtil.evaluateAcademicWarning(
                "Đang học", new BigDecimal("0.80"), new BigDecimal("1.20"), 1, "HK1_2627");
        assertEquals(WarningOutcome.NONE, y1Safe.outcome);

        // Y4 CPA 1.79 (< 1.80) -> WARN even with good semester GPA
        WarningEvaluation y4Warn = DrlAndEvaluationUtil.evaluateAcademicWarning(
                "Đang học", new BigDecimal("2.40"), new BigDecimal("1.79"), 4, "HK1_2627");
        assertEquals(WarningOutcome.WARN, y4Warn.outcome);

        // Lift warning: currently 'Cảnh báo học vụ', Y3, GPA >= 2.00 & CPA >= 1.60 -> LIFT_WARNING
        WarningEvaluation lifted = DrlAndEvaluationUtil.evaluateAcademicWarning(
                "Cảnh báo học vụ", new BigDecimal("2.00"), new BigDecimal("1.60"), 3, "HK2_2627");
        assertEquals(WarningOutcome.LIFT_WARNING, lifted.outcome);

        // Not lifted if GPA = 1.99
        WarningEvaluation notLifted = DrlAndEvaluationUtil.evaluateAcademicWarning(
                "Cảnh báo học vụ", new BigDecimal("1.99"), new BigDecimal("1.80"), 3, "HK2_2627");
        assertEquals(WarningOutcome.NONE, notLifted.outcome);

        // 3b. Dismissal (3 conditions)
        // Cond 1: 2 consecutive main semesters
        DismissalEvaluation dConsec = DrlAndEvaluationUtil.evaluateDismissal(
                true, 1, true, "D23", LocalDate.of(2027, 1, 31), new BigDecimal("7.0"));
        assertTrue(dConsec.dismissed);

        // Cond 2: 4th cumulative warning (> 3)
        DismissalEvaluation dCumulative = DrlAndEvaluationUtil.evaluateDismissal(
                false, 3, true, "D23", LocalDate.of(2027, 1, 31), new BigDecimal("7.0"));
        assertTrue(dCumulative.dismissed);

        // Safe: 3rd cumulative warning, not consecutive, within 7.0 years
        DismissalEvaluation dSafe = DrlAndEvaluationUtil.evaluateDismissal(
                false, 2, true, "D23", LocalDate.of(2027, 1, 31), new BigDecimal("7.0"));
        assertFalse(dSafe.dismissed);

        // Cond 3: Exceeded max training duration (D18 at 2026-01-31 -> ~7.42 years > 7.0)
        DismissalEvaluation dExpired = DrlAndEvaluationUtil.evaluateDismissal(
                false, 0, false, "D18", LocalDate.of(2026, 1, 31), new BigDecimal("7.0"));
        assertTrue(dExpired.dismissed);

        // 3c. Scholarship evaluation (Main semester, >= 15 TC first-attempt, no < C, DiemTruMuc2 == 0, DRL C3 locked)
        List<ScholarshipCourseRow> courses15TcExcellent = List.of(
                new ScholarshipCourseRow(3, new BigDecimal("4.0"), true, false),
                new ScholarshipCourseRow(3, new BigDecimal("4.0"), true, false),
                new ScholarshipCourseRow(3, new BigDecimal("4.0"), true, false),
                new ScholarshipCourseRow(3, new BigDecimal("3.0"), true, false),
                new ScholarshipCourseRow(3, new BigDecimal("3.0"), true, false)
        ); // 15 TC, GPA = (12+12+12+9+9)/15 = 3.60

        ScholarshipEvaluation sExcel = DrlAndEvaluationUtil.evaluateScholarship(
                "Đang học", courses15TcExcellent, 90, true, 0);
        assertTrue(sExcel.eligible);
        assertEquals("Xuất sắc", sExcel.tier);
        assertEquals(new BigDecimal("3.60"), sExcel.firstAttemptGpa);

        // High GPA 3.60 but DRL 85 -> Giỏi
        ScholarshipEvaluation sGood = DrlAndEvaluationUtil.evaluateScholarship(
                "Đang học", courses15TcExcellent, 85, true, 0);
        assertTrue(sGood.eligible);
        assertEquals("Giỏi", sGood.tier);

        // Discipline deduction (DiemTruMuc2 = 5) -> Ineligible
        ScholarshipEvaluation sViolated = DrlAndEvaluationUtil.evaluateScholarship(
                "Đang học", courses15TcExcellent, 92, true, 5);
        assertFalse(sViolated.eligible);

        // DRL not locked at Level 3 -> Ineligible
        ScholarshipEvaluation sUnlocked = DrlAndEvaluationUtil.evaluateScholarship(
                "Đang học", courses15TcExcellent, 92, false, 0);
        assertFalse(sUnlocked.eligible);

        // Only 14 TC first attempt (+ 3 TC retake ignored) -> Ineligible
        List<ScholarshipCourseRow> under15 = List.of(
                new ScholarshipCourseRow(4, new BigDecimal("4.0"), true, false),
                new ScholarshipCourseRow(4, new BigDecimal("4.0"), true, false),
                new ScholarshipCourseRow(3, new BigDecimal("4.0"), true, false),
                new ScholarshipCourseRow(3, new BigDecimal("4.0"), true, false),
                new ScholarshipCourseRow(3, new BigDecimal("4.0"), false, false) // Retake ignored
        );
        assertFalse(DrlAndEvaluationUtil.evaluateScholarship("Đang học", under15, 95, true, 0).eligible);

        // Contains a D grade (1.0 < 2.0) -> Ineligible
        List<ScholarshipCourseRow> withGradeD = List.of(
                new ScholarshipCourseRow(4, new BigDecimal("4.0"), true, false),
                new ScholarshipCourseRow(4, new BigDecimal("4.0"), true, false),
                new ScholarshipCourseRow(4, new BigDecimal("4.0"), true, false),
                new ScholarshipCourseRow(3, new BigDecimal("1.0"), true, false)
        );
        assertFalse(DrlAndEvaluationUtil.evaluateScholarship("Đang học", withGradeD, 95, true, 0).eligible);
    }

    @Test
    void testBr20DynamicPreGraduationAcrossTwoCohorts() {
        Map<String, BigDecimal> gradesPassPrereq = Map.of(
                "CS301", new BigDecimal("2.0"),
                "CS302", new BigDecimal("3.0")
        );
        // Cohort D23 (Standard): 130 TC, 80% (=104 TC), max owed 8 TC, CPA >= 2.00, prereq CS301
        PreGraduationEvaluation d23Pass = DrlAndEvaluationUtil.evaluatePreGraduation(
                104, new BigDecimal("2.00"), 130, 80, 8, new BigDecimal("2.00"),
                8, List.of("CS301"), gradesPassPrereq);
        assertTrue(d23Pass.eligible);
        assertEquals(104, d23Pass.requiredCredits);

        // Missing thesis prerequisite CS301 -> NOT eligible
        PreGraduationEvaluation d23MissingPrereq = DrlAndEvaluationUtil.evaluatePreGraduation(
                115, new BigDecimal("3.10"), 130, 80, 3, new BigDecimal("2.00"),
                3, List.of("CS301"), Map.of("CS301", new BigDecimal("0.0")));
        assertFalse(d23MissingPrereq.eligible);
        assertEquals(List.of("CS301"), d23MissingPrereq.missingPrereqCourses);

        // Cohort D24 CLC (Higher dynamic CTK thresholds): 135 TC, 85% (=115 TC), max owed 6 TC, CPA >= 2.20
        // Student with 110 TC, owed 7 TC, CPA 2.10 would pass D23, but MUST fail under D24 CLC!
        PreGraduationEvaluation d24ClcFail = DrlAndEvaluationUtil.evaluatePreGraduation(
                110, new BigDecimal("2.10"), 135, 85, 6, new BigDecimal("2.20"),
                7, List.of("CS301", "CS302"), gradesPassPrereq);
        assertFalse(d24ClcFail.eligible);
        assertEquals(115, d24ClcFail.requiredCredits);
        assertTrue(d24ClcFail.reason.contains("85%"));
        assertTrue(d24ClcFail.reason.contains("7 TC > tối đa 6 TC"));
        assertTrue(d24ClcFail.reason.contains("2.10 < 2.20"));
    }

    // ==================== 4. UC-42: Thesis 3-Component Scoring & Deterministic ID ====================

    @Test
    void testUc42ThesisThreeComponentScoringAndDeterministicId() {
        // 30% GVHD + 20% GVPB + 50% Hội đồng = 100%
        GradeWeights thesisWeights = GradeCalculationUtil.parseWeights("30-20-50");
        // 8.5*0.30 + 8.0*0.20 + 8.6*0.50 = 2.55 + 1.60 + 4.30 = 8.45 -> BR-14 HALF_UP -> 8.5 (A / 4.0)
        FinalGradeResult res = GradeCalculationUtil.computeFinalGrade(
                new BigDecimal("8.50"), new BigDecimal("8.00"), new BigDecimal("8.60"),
                thesisWeights, false, false);
        assertEquals(new BigDecimal("8.5"), res.getDiemTKHe10());
        assertEquals("A", res.getDiemChu());
        assertEquals(new BigDecimal("4.0"), res.getDiemHe4());
        assertTrue(res.isPassed());

        // Non-100% weights rejected with 422 ERR-PLAN-004
        AppException badWeights = assertThrows(AppException.class, () ->
                GradeCalculationUtil.parseWeights("30-30-50"));
        assertEquals(422, badWeights.getHttpStatus());
        assertEquals(ErrorCodes.ERR_PLAN_004.getCode(), badWeights.getCode());

        // Deterministic composite PK (MaKhoaLuan, MaSV) -> positive 31-bit int ID
        int id1 = DrlAndEvaluationUtil.computeThesisRegIntId(10, "DH52302228");
        int id2 = DrlAndEvaluationUtil.computeThesisRegIntId(10, " dh52302228 ");
        int id3 = DrlAndEvaluationUtil.computeThesisRegIntId(10, "DH52302229");
        assertTrue(id1 > 0);
        assertEquals(id1, id2, "Thesis registration synthetic ID must be deterministic & case-insensitive");
        assertNotEquals(id1, id3);
    }

    // ==================== 5. BR-21: Dynamic 4-Condition Graduation Across Heterogeneous Cohorts ====================

    @Test
    void testBr21DynamicFourConditionGraduationAcrossCohorts() {
        List<CurriculumCourseSpec> ctkCourses = List.of(
                new CurriculumCourseSpec("CS101", "Nhập môn CNTT", 3, true, false, false),
                new CurriculumCourseSpec("CS201", "Cấu trúc dữ liệu", 4, true, true, false),
                new CurriculumCourseSpec("CS499", "Khóa luận tốt nghiệp", 10, true, false, false),
                new CurriculumCourseSpec("CS491", "Chuyên đề thay thế TN 1", 4, false, false, true),
                new CurriculumCourseSpec("CS492", "Chuyên đề thay thế TN 2", 6, false, false, true)
        );
        Map<String, BigDecimal> passedMandatoryOnly = Map.of(
                "CS101", new BigDecimal("3.0"),
                "CS201", new BigDecimal("4.0")
        );
        List<RequiredCertificateSpec> d23Certs = List.of(
                new RequiredCertificateSpec("TOEIC_550", "TOEIC >= 550", "Quốc tế", "550 điểm"),
                new RequiredCertificateSpec("MOS_700", "MOS Excel/Word", "Quốc tế", "700 điểm"),
                new RequiredCertificateSpec("GDQP_INT", "Chứng chỉ GDQP-AN", "Nội bộ", "Hoàn thành"),
                new RequiredCertificateSpec("GDTC_INT", "Chứng chỉ GDTC", "Nội bộ", "Hoàn thành")
        );
        List<StudentCertificateRecord> all4CertsValid = List.of(
                new StudentCertificateRecord("TOEIC_550", "T-001", "685", "Hợp lệ"),
                new StudentCertificateRecord("MOS_700", "M-001", "850", "Hợp lệ"),
                new StudentCertificateRecord("GDQP_INT", "QP-001", "Đạt", "Đã cấp phát"),
                new StudentCertificateRecord("GDTC_INT", "TC-001", "Đạt", "Đã cấp phát")
        );

        // Case A (D23): All 4 conditions passed with locked thesis -> Đủ điều kiện + Giỏi + NguongApDungJSON
        Graduation4ConditionResult passThesis = DrlAndEvaluationUtil.evaluateGraduation4Conditions(
                "CTK_CNTT_D23", "CNTT", "D23",
                130, 130,
                new BigDecimal("3.25"), new BigDecimal("2.00"),
                new BigDecimal("12.0"), new BigDecimal("10.0"),
                ctkCourses, passedMandatoryOnly, true, d23Certs, all4CertsValid);
        assertTrue(passThesis.eligibleAll4);
        assertEquals("Đủ điều kiện", passThesis.ketQuaXet);
        assertEquals("Giỏi", passThesis.xepLoaiTN);
        assertNull(passThesis.lyDoChuaDat);
        assertTrue(passThesis.nguongApDungJson.contains("\"maCTK\":\"CTK_CNTT_D23\""));
        assertTrue(passThesis.nguongApDungJson.contains("\"tongTC\":130"));

        // Case B (D23): No thesis, but passed ALL CoMonThayTheTN=1 replacement courses -> DK2 satisfied
        Map<String, BigDecimal> withReplacements = new LinkedHashMap<>(passedMandatoryOnly);
        withReplacements.put("CS491", new BigDecimal("3.0"));
        withReplacements.put("CS492", new BigDecimal("3.0"));
        Graduation4ConditionResult passReplacement = DrlAndEvaluationUtil.evaluateGraduation4Conditions(
                "CTK_CNTT_D23", "CNTT", "D23",
                130, 130,
                new BigDecimal("2.80"), new BigDecimal("2.00"),
                new BigDecimal("10.0"), new BigDecimal("10.0"),
                ctkCourses, withReplacements, false, d23Certs, all4CertsValid);
        assertTrue(passReplacement.dk2MonBatBuocCpa);
        assertTrue(passReplacement.eligibleAll4);
        assertEquals("Khá", passReplacement.xepLoaiTN);

        // Case C (D23): Missing ONLY DK3 (CTXH = 9.5 < 10.0) -> strictly Chưa đủ điều kiện
        Graduation4ConditionResult failCtxh = DrlAndEvaluationUtil.evaluateGraduation4Conditions(
                "CTK_CNTT_D23", "CNTT", "D23",
                132, 130,
                new BigDecimal("3.70"), new BigDecimal("2.00"),
                new BigDecimal("9.5"), new BigDecimal("10.0"),
                ctkCourses, passedMandatoryOnly, true, d23Certs, all4CertsValid);
        assertFalse(failCtxh.eligibleAll4);
        assertTrue(failCtxh.dk1TinChi && failCtxh.dk2MonBatBuocCpa && failCtxh.dk4ChungChi);
        assertFalse(failCtxh.dk3Ctxh);
        assertEquals("Chưa đủ điều kiện", failCtxh.ketQuaXet);
        assertNull(failCtxh.xepLoaiTN);
        assertTrue(failCtxh.lyDoChuaDat.contains("CTXH 9.5 < 10.0"));

        // Case D (D23): Missing ONLY DK4 (TOEIC is still 'Chờ duyệt') -> strictly Chưa đủ điều kiện
        List<StudentCertificateRecord> pendingToeic = List.of(
                new StudentCertificateRecord("TOEIC_550", "T-002", "650", "Chờ duyệt"),
                new StudentCertificateRecord("MOS_700", "M-001", "850", "Hợp lệ"),
                new StudentCertificateRecord("GDQP_INT", "QP-001", "Đạt", "Đã cấp phát"),
                new StudentCertificateRecord("GDTC_INT", "TC-001", "Đạt", "Đã cấp phát")
        );
        Graduation4ConditionResult failCert = DrlAndEvaluationUtil.evaluateGraduation4Conditions(
                "CTK_CNTT_D23", "CNTT", "D23",
                130, 130,
                new BigDecimal("3.00"), new BigDecimal("2.00"),
                new BigDecimal("12.0"), new BigDecimal("10.0"),
                ctkCourses, passedMandatoryOnly, true, d23Certs, pendingToeic);
        assertFalse(failCert.eligibleAll4);
        assertFalse(failCert.dk4ChungChi);
        assertTrue(failCert.lyDoChuaDat.contains("Chờ duyệt"));

        // Case E (D25 CLC): Higher dynamic thresholds (135 TC, CPA >= 2.20, CTXH >= 15.0) fail a D23-passing profile
        Graduation4ConditionResult failD25Clc = DrlAndEvaluationUtil.evaluateGraduation4Conditions(
                "CTK_CNTT_D25_CLC", "CNTT", "D25",
                130, 135,
                new BigDecimal("2.10"), new BigDecimal("2.20"),
                new BigDecimal("12.0"), new BigDecimal("15.0"),
                ctkCourses, passedMandatoryOnly, true, d23Certs, all4CertsValid);
        assertFalse(failD25Clc.dk1TinChi);
        assertFalse(failD25Clc.dk2MonBatBuocCpa);
        assertFalse(failD25Clc.dk3Ctxh);
        assertTrue(failD25Clc.dk4ChungChi);
        assertFalse(failD25Clc.eligibleAll4);
        assertTrue(failD25Clc.nguongApDungJson.contains("\"maCTK\":\"CTK_CNTT_D25_CLC\""));
    }

    // ==================== 6. EXEC-01: BI Role Widget Scope & 30-Second Cache TTL ====================

    @Test
    void testExec01DashboardBiRoleScopeAnd30SecondCacheTtl() {
        // 6a. Role-based widget scope filtering
        BiWidgetScope bgh = DrlAndEvaluationUtil.resolveDashboardWidgetScope(Set.of("ROLE_BANGIAMHIEU"));
        assertTrue(bgh.showAcademicBlock && bgh.showFinanceBlock && bgh.showCtsvBlock && bgh.executiveBgh);
        assertEquals("AFCE", bgh.scopeMask);

        BiWidgetScope finance = DrlAndEvaluationUtil.resolveDashboardWidgetScope(Set.of("ROLE_KETOAN"));
        assertFalse(finance.showAcademicBlock);
        assertTrue(finance.showFinanceBlock);
        assertFalse(finance.showCtsvBlock);
        assertFalse(finance.executiveBgh);
        assertEquals("-F--", finance.scopeMask);

        BiWidgetScope ctsv = DrlAndEvaluationUtil.resolveDashboardWidgetScope(Set.of("ROLE_CTSV"));
        assertFalse(ctsv.showAcademicBlock);
        assertFalse(ctsv.showFinanceBlock);
        assertTrue(ctsv.showCtsvBlock);
        assertEquals("--C-", ctsv.scopeMask);

        BiWidgetScope pdt = DrlAndEvaluationUtil.resolveDashboardWidgetScope(Set.of("ROLE_DAOTAO_TRUONG"));
        assertTrue(pdt.showAcademicBlock);
        assertFalse(pdt.showFinanceBlock);
        assertFalse(pdt.showCtsvBlock);
        assertEquals("A---", pdt.scopeMask);

        BiWidgetScope multi = DrlAndEvaluationUtil.resolveDashboardWidgetScope(Set.of("ROLE_KETOAN", "ROLE_CTSV"));
        assertFalse(multi.showAcademicBlock);
        assertTrue(multi.showFinanceBlock);
        assertTrue(multi.showCtsvBlock);
        assertEquals("-FC-", multi.scopeMask);

        // 6b. 30-second TTL cache hit/miss & invalidation
        AnalyticsService svc = AnalyticsService.getInstance();
        svc.invalidateCache();
        AtomicInteger dbCalls = new AtomicInteger(0);
        String key = "HK1_2627|ALL|ALL|AFCE";

        Map<String, Object> first = svc.getOrComputeCached(key, 1_000L, () -> {
            int n = dbCalls.incrementAndGet();
            return Map.of("run", n, "revenue", new BigDecimal("12.50"));
        });
        assertEquals(1, dbCalls.get());
        assertEquals(false, first.get("cacheHit"));
        assertEquals(1, first.get("run"));

        // 29.999 seconds later -> still cache HIT
        Map<String, Object> second = svc.getOrComputeCached(key, 30_999L, () -> {
            int n = dbCalls.incrementAndGet();
            return Map.of("run", n);
        });
        assertEquals(1, dbCalls.get(), "Must serve cached snapshot within 30s TTL");
        assertEquals(true, second.get("cacheHit"));
        assertEquals(1, second.get("run"));

        // At exactly 30.000 seconds elapsed (1_000 + 30_000 = 31_000) -> expired -> fresh DB load
        Map<String, Object> third = svc.getOrComputeCached(key, 31_000L, () -> {
            int n = dbCalls.incrementAndGet();
            return Map.of("run", n);
        });
        assertEquals(2, dbCalls.get(), "Must reload from DB once 30s TTL expires");
        assertEquals(false, third.get("cacheHit"));
        assertEquals(2, third.get("run"));

        // Explicit invalidation forces reload
        svc.invalidateCache();
        Map<String, Object> fourth = svc.getOrComputeCached(key, 32_000L, () -> {
            int n = dbCalls.incrementAndGet();
            return Map.of("run", n);
        });
        assertEquals(3, dbCalls.get());
        assertEquals(false, fourth.get("cacheHit"));
    }
}
