package vn.edu.stu.portal;

import org.junit.jupiter.api.Test;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.RegistrationRuleEvaluator;
import vn.edu.stu.portal.common.RegistrationRuleEvaluator.CourseClassification;
import vn.edu.stu.portal.common.RegistrationRuleEvaluator.LockedGradeAttempt;
import vn.edu.stu.portal.common.RegistrationRuleEvaluator.RegistrationWindow;
import vn.edu.stu.portal.common.RegistrationRuleEvaluator.SectionSnapshot;
import vn.edu.stu.portal.common.ScheduleConflictUtil;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests verifying Phase 3 (a):
 * - 3 sequential BR-05 course registration conditions (strictly NO prerequisite checks)
 * - Automatic course labeling (Học mới / Học lại / Học cải thiện) & blocking B/A improvement (422 ERR-REG-005)
 * - Registration eligibility & time window (422 ERR-REG-001)
 * - Tuition formula SoTinChi * DonGiaTinChi * HeSoHocPhi (PROJECT_RULES)
 */
class RegistrationRuleEvaluatorTest {

    private static final Set<Integer> W1_15 = ScheduleConflictUtil.parseWeeks("1-15");

    @Test
    void testCourseClassificationAndBlockBAndAImprovement() {
        // 1. No prior locked attempts -> Học mới
        CourseClassification fresh = RegistrationRuleEvaluator.classifyCourse(List.of());
        assertEquals("Học mới", fresh.getLabel());
        assertFalse(fresh.isBlocked());

        // 2. Failed (F / 3.4) -> Học lại
        CourseClassification retake = RegistrationRuleEvaluator.classifyCourse(List.of(
                new LockedGradeAttempt("CS210", new BigDecimal("3.4"), "F", new BigDecimal("0.0"))
        ));
        assertEquals("Học lại", retake.getLabel());
        assertFalse(retake.isBlocked());

        // 3. Passed with D (4.9) or C (6.5) -> Học cải thiện (allowed)
        CourseClassification improveD = RegistrationRuleEvaluator.classifyCourse(List.of(
                new LockedGradeAttempt("CS205", new BigDecimal("4.9"), "D", new BigDecimal("1.0"))
        ));
        assertEquals("Học cải thiện", improveD.getLabel());
        assertFalse(improveD.isBlocked());

        CourseClassification improveC = RegistrationRuleEvaluator.classifyCourse(List.of(
                new LockedGradeAttempt("CS205", new BigDecimal("6.5"), "C", new BigDecimal("2.0"))
        ));
        assertEquals("Học cải thiện", improveC.getLabel());
        assertFalse(improveC.isBlocked());

        // 4. Already passed with B (7.0) -> BLOCKED (422 ERR-REG-005)
        SectionSnapshot secB = new SectionSnapshot("LHP_CS201_02", "CS201", "CTDL", 3, 3, 1, 3, W1_15, 20, 60, "Mở đăng ký");
        AppException exB = assertThrows(AppException.class, () ->
                RegistrationRuleEvaluator.evaluateRegistrationRules(
                        secB, List.of(),
                        List.of(new LockedGradeAttempt("CS201", new BigDecimal("7.0"), "B", new BigDecimal("3.0"))),
                        "Đang học"
                )
        );
        assertEquals(422, exB.getHttpStatus());
        assertEquals(ErrorCodes.ERR_REG_005.getCode(), exB.getCode());

        // 5. Previously failed F then retook and achieved A (9.0) -> best score is A -> BLOCKED (422 ERR-REG-005)
        AppException exA = assertThrows(AppException.class, () ->
                RegistrationRuleEvaluator.evaluateRegistrationRules(
                        secB, List.of(),
                        List.of(
                                new LockedGradeAttempt("CS201", new BigDecimal("2.9"), "F", new BigDecimal("0.0")),
                                new LockedGradeAttempt("CS201", new BigDecimal("9.0"), "A", new BigDecimal("4.0"))
                        ),
                        "Đang học"
                )
        );
        assertEquals(422, exA.getHttpStatus());
        assertEquals(ErrorCodes.ERR_REG_005.getCode(), exA.getCode());
    }

    @Test
    void testBr05Condition1FullSeatsReturns409ErrReg002() {
        SectionSnapshot fullSection = new SectionSnapshot(
                "LHP_CS315_01", "CS315", "Web Backend", 4, 2, 1, 4, W1_15, 60, 60, "Mở đăng ký");
        AppException ex = assertThrows(AppException.class, () ->
                RegistrationRuleEvaluator.evaluateRegistrationRules(fullSection, List.of(), List.of(), "Đang học")
        );
        assertEquals(409, ex.getHttpStatus());
        assertEquals(ErrorCodes.ERR_REG_002.getCode(), ex.getCode());
    }

    @Test
    void testBr05Condition2DuplicateCourseAnd3DTimetableClashReturn422ErrReg003() {
        SectionSnapshot existing = new SectionSnapshot(
                "LHP_CS402_01", "CS402", "SQL Server", 3, 3, 7, 3, W1_15, 41, 45, "Mở đăng ký");

        // 2a. Same MaMonHoc in same semester (even on different day/time) -> 422 ERR-REG-003
        SectionSnapshot dupCourse = new SectionSnapshot(
                "LHP_CS402_02", "CS402", "SQL Server", 3, 6, 1, 3, W1_15, 10, 45, "Mở đăng ký");
        AppException exDup = assertThrows(AppException.class, () ->
                RegistrationRuleEvaluator.evaluateRegistrationRules(dupCourse, List.of(existing), List.of(), "Đang học")
        );
        assertEquals(422, exDup.getHttpStatus());
        assertEquals(ErrorCodes.ERR_REG_003.getCode(), exDup.getCode());

        // 2b. Different course but overlapping Thứ 3 Tiết 7-9 & Weeks 1-15 -> 422 ERR-REG-003
        SectionSnapshot clashTkb = new SectionSnapshot(
                "LHP_CS420_01", "CS420", "Microservices", 3, 3, 8, 2, ScheduleConflictUtil.parseWeeks("5-15"), 28, 60, "Mở đăng ký");
        AppException exClash = assertThrows(AppException.class, () ->
                RegistrationRuleEvaluator.evaluateRegistrationRules(clashTkb, List.of(existing), List.of(), "Đang học")
        );
        assertEquals(422, exClash.getHttpStatus());
        assertEquals(ErrorCodes.ERR_REG_003.getCode(), exClash.getCode());

        // 2c. Same Thứ & Tiết but DISJOINT weeks (1-7 vs 8-15) -> ALLOWED!
        SectionSnapshot existingFirstHalf = new SectionSnapshot(
                "LHP_CS402_A", "CS402", "SQL Server", 3, 3, 7, 3, ScheduleConflictUtil.parseWeeks("1-7"), 20, 45, "Mở đăng ký");
        SectionSnapshot secondHalf = new SectionSnapshot(
                "LHP_CS420_B", "CS420", "Microservices", 3, 3, 7, 3, ScheduleConflictUtil.parseWeeks("8-15"), 20, 45, "Mở đăng ký");
        String label = RegistrationRuleEvaluator.evaluateRegistrationRules(
                secondHalf, List.of(existingFirstHalf), List.of(), "Đang học");
        assertEquals("Học mới", label);
    }

    @Test
    void testBr05Condition3CreditCap30NormalAnd15AcademicWarningAndNoPrerequisites() {
        // Build 9 non-overlapping 3-credit courses = 27 credits
        List<SectionSnapshot> registered27 = new ArrayList<>();
        int[] days = {2, 2, 3, 3, 4, 4, 5, 5, 6};
        int[] starts = {1, 7, 1, 7, 1, 7, 1, 7, 1};
        for (int i = 0; i < 9; i++) {
            registered27.add(new SectionSnapshot(
                    "LHP_M" + i, "MON" + i, "Môn " + i, 3, days[i], starts[i], 3, W1_15, 20, 60, "Mở đăng ký"));
        }

        // Normal student: 27 + 3 = 30 TC -> ALLOWED (even for senior course with empty transcript = NO prerequisite check!)
        SectionSnapshot senior3TC = new SectionSnapshot(
                "LHP_CS490_01", "CS490", "Chuyên đề nâng cao", 3, 6, 7, 3, W1_15, 10, 60, "Mở đăng ký");
        assertEquals("Học mới", RegistrationRuleEvaluator.evaluateRegistrationRules(
                senior3TC, registered27, List.of(), "Đang học"));

        // Normal student: 27 + 4 = 31 TC > 30 -> 422 ERR-REG-004
        SectionSnapshot course4TC = new SectionSnapshot(
                "LHP_CS315_09", "CS315", "Web Backend", 4, 7, 1, 4, W1_15, 10, 60, "Mở đăng ký");
        AppException exNormal = assertThrows(AppException.class, () ->
                RegistrationRuleEvaluator.evaluateRegistrationRules(course4TC, registered27, List.of(), "Đang học")
        );
        assertEquals(422, exNormal.getHttpStatus());
        assertEquals(ErrorCodes.ERR_REG_004.getCode(), exNormal.getCode());

        // Cảnh báo học vụ student: 12 TC registered -> +3 = 15 TC ALLOWED, +4 = 16 TC > 15 -> 422 ERR-REG-004
        List<SectionSnapshot> registered12 = registered27.subList(0, 4);
        assertEquals("Học mới", RegistrationRuleEvaluator.evaluateRegistrationRules(
                senior3TC, registered12, List.of(), "Cảnh báo học vụ"));

        AppException exWarn = assertThrows(AppException.class, () ->
                RegistrationRuleEvaluator.evaluateRegistrationRules(course4TC, registered12, List.of(), "Cảnh báo học vụ")
        );
        assertEquals(422, exWarn.getHttpStatus());
        assertEquals(ErrorCodes.ERR_REG_004.getCode(), exWarn.getCode());
    }

    @Test
    void testEligibilityWindowAndHeSoHocPhiTuitionFormula() {
        RegistrationWindow win = new RegistrationWindow(
                LocalDateTime.of(2026, 11, 20, 8, 0),
                LocalDateTime.of(2026, 11, 30, 23, 59),
                LocalDateTime.of(2026, 12, 3, 8, 0),
                LocalDateTime.of(2026, 12, 5, 23, 59)
        );
        // Valid within Phase 2 window
        assertDoesNotThrow(() -> RegistrationRuleEvaluator.validateStudentEligibilityAndPeriod(
                "Đang học", "Mở điều chỉnh bổ sung", LocalDateTime.of(2026, 12, 4, 10, 0), win));

        // Bảo lưu student -> 422 ERR-REG-001
        AppException exStatus = assertThrows(AppException.class, () ->
                RegistrationRuleEvaluator.validateStudentEligibilityAndPeriod(
                        "Bảo lưu", "Mở đăng ký chính thức", LocalDateTime.of(2026, 11, 22, 9, 0), win));
        assertEquals(ErrorCodes.ERR_REG_001.getCode(), exStatus.getCode());

        // Outside both registration windows -> 422 ERR-REG-001
        AppException exTime = assertThrows(AppException.class, () ->
                RegistrationRuleEvaluator.validateStudentEligibilityAndPeriod(
                        "Đang học", "Mở đăng ký chính thức", LocalDateTime.of(2026, 12, 2, 10, 0), win));
        assertEquals(ErrorCodes.ERR_REG_001.getCode(), exTime.getCode());

        // PROJECT_RULES: SoTinChi * DonGiaTinChi * HeSoHocPhi
        BigDecimal unit = new BigDecimal("650000");
        assertEquals(new BigDecimal("1950000"),
                RegistrationRuleEvaluator.calculateTuitionVnd(3, unit, new BigDecimal("1.00")));
        assertEquals(new BigDecimal("2437500"),
                RegistrationRuleEvaluator.calculateTuitionVnd(3, unit, new BigDecimal("1.25")));
        assertEquals(new BigDecimal("2632500"),
                RegistrationRuleEvaluator.calculateTuitionVnd(3, unit, new BigDecimal("1.35")));
        assertEquals(new BigDecimal("9750000"),
                RegistrationRuleEvaluator.calculateTuitionVnd(10, unit, new BigDecimal("1.50")));
    }
}
