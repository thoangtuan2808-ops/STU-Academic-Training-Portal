package vn.edu.stu.portal;

import org.junit.jupiter.api.Test;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ScheduleConflictUtil;
import vn.edu.stu.portal.common.ScheduleConflictUtil.CandidateSchedule;
import vn.edu.stu.portal.common.ScheduleConflictUtil.ConflictResult;
import vn.edu.stu.portal.common.ScheduleConflictUtil.ExamSchedule;
import vn.edu.stu.portal.common.ScheduleConflictUtil.HolidayItem;
import vn.edu.stu.portal.common.ScheduleConflictUtil.MakeupSchedule;
import vn.edu.stu.portal.common.ScheduleConflictUtil.SectionSchedule;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests verifying Phase 3 (b):
 * - 3-dimensional schedule conflict engine (Thứ – Tiết – Tuần, BR-07) across:
 *     (1) LOP_HOC_PHAN (room & lecturer)
 *     (2) Approved PHIEU_DAY_BU (room & lecturer; ignoring pending/rejected)
 *     (3) TUI_BAI_THI exam schedules (exam room & proctor/grader)
 * - Holiday calendar validation & collision detection (LichNghiLeJSON)
 */
class ScheduleConflictUtilTest {

    // HK1_2627 starts Monday 2026-09-07 (Week 1)
    private static final LocalDate SEM_START = LocalDate.of(2026, 9, 7);

    @Test
    void testScheduleParsingAnd3DOverlapPrimitives() {
        ScheduleConflictUtil.DayPeriodSpec dp = ScheduleConflictUtil.parseThuTietSoTiet("T2|1|4");
        assertEquals(2, dp.getThu());
        assertEquals(1, dp.getTietBD());
        assertEquals(4, dp.getSoTiet());
        assertEquals(4, dp.getTietKT());
        assertEquals("T2|1|4", dp.toCanonicalString());

        // Invalid period overflowing beyond 15 -> 400 ERR-VAL-001
        assertThrows(AppException.class, () -> ScheduleConflictUtil.parseThuTietSoTiet("T2|13|4"));
        // Invalid weekday 9 -> 400 ERR-VAL-001
        assertThrows(AppException.class, () -> ScheduleConflictUtil.parseThuTietSoTiet("T9|1|3"));

        Set<Integer> weeks = ScheduleConflictUtil.parseWeeks("1-3, 5, 7-8");
        assertEquals(Set.of(1, 2, 3, 5, 7, 8), weeks);

        // Same day, adjacent non-overlapping periods (1..4 vs 5..7) -> NO overlap
        assertFalse(ScheduleConflictUtil.has3DOverlap(2, 1, 4, Set.of(1, 2), 2, 5, 3, Set.of(1, 2)));
        // Same day & overlapping periods (1..4 vs 4..6) but disjoint weeks (1-7 vs 8-15) -> NO overlap
        assertFalse(ScheduleConflictUtil.has3DOverlap(
                2, 1, 4, ScheduleConflictUtil.parseWeeks("1-7"),
                2, 4, 3, ScheduleConflictUtil.parseWeeks("8-15")));
        // All 3 dimensions overlap (Thứ 2, Tiết 4, Tuần 7) -> OVERLAP!
        assertTrue(ScheduleConflictUtil.has3DOverlap(
                2, 1, 4, ScheduleConflictUtil.parseWeeks("1-7"),
                2, 4, 3, ScheduleConflictUtil.parseWeeks("7-15")));
    }

    @Test
    void testSectionRoomAndLecturerConflictReturns422ErrPlan001() {
        List<SectionSchedule> existing = List.of(
                new SectionSchedule("LHP_CS315_01", "CS315", "Web Backend", "C502", "GV0142",
                        2, 1, 4, ScheduleConflictUtil.parseWeeks("1-15"), "Mở đăng ký"),
                new SectionSchedule("LHP_CANCELLED", "CS101", "Cancelled", "C501", "GV0310",
                        2, 1, 4, ScheduleConflictUtil.parseWeeks("1-15"), "Đã hủy")
        );

        // 1. Room clash on C502 (T2, Tiết 3-5 overlaps 1-4, weeks 10-15 overlaps 1-15) -> 422 ERR-PLAN-001
        CandidateSchedule roomClash = new CandidateSchedule(
                null, null, "C502", "GV0089", "TS. Phạm Minh Đức",
                2, 3, 3, ScheduleConflictUtil.parseWeeks("10-15"), null);
        AppException exRoom = assertThrows(AppException.class, () ->
                ScheduleConflictUtil.assertNoConflict(roomClash, SEM_START, existing, List.of(), List.of()));
        assertEquals(422, exRoom.getHttpStatus());
        assertEquals(ErrorCodes.ERR_PLAN_001.getCode(), exRoom.getCode());
        assertTrue(exRoom.getMessage().contains("LHP_CS315_01"));

        // 2. Lecturer clash on GV0142 in a different room C503 -> 422 ERR-PLAN-001
        CandidateSchedule gvClash = new CandidateSchedule(
                null, null, "C503", "GV0142", "ThS. Nguyễn Minh Tâm",
                2, 2, 2, ScheduleConflictUtil.parseWeeks("5-10"), null);
        AppException exGv = assertThrows(AppException.class, () ->
                ScheduleConflictUtil.assertNoConflict(gvClash, SEM_START, existing, List.of(), List.of()));
        assertEquals(ErrorCodes.ERR_PLAN_001.getCode(), exGv.getCode());

        // 3. Cancelled section LHP_CANCELLED on C501/GV0310 does NOT block new section
        CandidateSchedule reuseCancelledRoom = new CandidateSchedule(
                null, null, "C501", "GV0310", "ThS. Trần Thanh Tùng",
                2, 1, 4, ScheduleConflictUtil.parseWeeks("1-15"), null);
        assertDoesNotThrow(() ->
                ScheduleConflictUtil.assertNoConflict(reuseCancelledRoom, SEM_START, existing, List.of(), List.of()));

        // 4. Editing LHP_CS315_01 itself (excludeMaLHP) does NOT conflict with itself
        CandidateSchedule selfEdit = new CandidateSchedule(
                "LHP_CS315_01", null, "C502", "GV0142", "ThS. Nguyễn Minh Tâm",
                2, 1, 4, ScheduleConflictUtil.parseWeeks("1-15"), null);
        assertDoesNotThrow(() ->
                ScheduleConflictUtil.assertNoConflict(selfEdit, SEM_START, existing, List.of(), List.of()));
    }

    @Test
    void testApprovedMakeupAndExamScheduleConflicts() {
        // Saturday 2026-10-03 is Week 4 (2026-09-07 Mon -> +26 days = Week 4, Saturday = Thứ 7)
        LocalDate satWeek4 = LocalDate.of(2026, 10, 3);
        ScheduleConflictUtil.DateWeekSlot slot = ScheduleConflictUtil.toThuAndWeek(satWeek4, SEM_START);
        assertEquals(7, slot.getThu());
        assertEquals(4, slot.getWeekNumber());

        List<MakeupSchedule> makeups = List.of(
                new MakeupSchedule(101, "LHP_CS315_01", "GV0142", "C503", satWeek4, 1, 4, "Đã duyệt dạy bù"),
                new MakeupSchedule(102, "LHP_CS201_02", "GV0089", "C501", satWeek4, 7, 3, "Chờ duyệt dạy bù")
        );

        // Candidate section in C503 on T7 Tiết 2-4 weeks 1-15 collides with approved makeup #101 in week 4
        CandidateSchedule hitsMakeup = new CandidateSchedule(
                null, null, "C503", "GV0215", "ThS. Lê Hoàng Nam",
                7, 2, 3, ScheduleConflictUtil.parseWeeks("1-15"), null);
        ConflictResult mkRes = ScheduleConflictUtil.checkConflict(hitsMakeup, SEM_START, List.of(), makeups, List.of());
        assertTrue(mkRes.hasConflict());
        assertEquals("PHIEU_DAY_BU", mkRes.getConflictSource());

        // Candidate in C501 T7 Tiết 7-9 does NOT collide with unapproved makeup #102
        CandidateSchedule ignoresPending = new CandidateSchedule(
                null, null, "C501", "GV0215", "ThS. Lê Hoàng Nam",
                7, 7, 3, ScheduleConflictUtil.parseWeeks("1-15"), null);
        assertFalse(ScheduleConflictUtil.checkConflict(ignoresPending, SEM_START, List.of(), makeups, List.of()).hasConflict());

        // Exam bag on Wednesday 2026-12-16 Ca 1 (07:30 -> Tiết 1-3) in C502 proctored by ThS. Nguyễn Minh Tâm
        LocalDate examDate = LocalDate.of(2026, 12, 16);
        List<ExamSchedule> exams = List.of(
                new ExamSchedule("TUI_261_CS315_01", "LHP_CS315_01", "C502", examDate,
                        "Ca 1 (07:30)", "GV0089", "ThS. Nguyễn Minh Tâm", "ThS. Lê Hoàng Nam")
        );

        // Makeup request by GV0142 (ThS. Nguyễn Minh Tâm) on exact exam date 2026-12-16 Tiết 1-4 -> lecturer proctor clash!
        CandidateSchedule makeupHitsProctor = new CandidateSchedule(
                null, null, "PM04", "GV0142", "ThS. Nguyễn Minh Tâm",
                4, 1, 4, Set.of(ScheduleConflictUtil.toThuAndWeek(examDate, SEM_START).getWeekNumber()), examDate);
        ConflictResult exRes = ScheduleConflictUtil.checkConflict(makeupHitsProctor, SEM_START, List.of(), List.of(), exams);
        assertTrue(exRes.hasConflict());
        assertEquals("TUI_BAI_THI", exRes.getConflictSource());
        assertEquals("TUI_261_CS315_01", exRes.getConflictCode());
        assertEquals("LECTURER", exRes.getResourceType());
    }

    @Test
    void testHolidayValidationAndDateLookup() {
        List<HolidayItem> valid = List.of(
                new HolidayItem("LE_0209", "Quốc khánh", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 2)),
                new HolidayItem("TET_2027", "Tết Dương lịch", LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 1))
        );
        assertDoesNotThrow(() -> ScheduleConflictUtil.validateHolidayList(valid));
        assertNotNull(ScheduleConflictUtil.findHolidayOnDate(LocalDate.of(2026, 9, 2), valid));
        assertNull(ScheduleConflictUtil.findHolidayOnDate(LocalDate.of(2026, 9, 3), valid));

        // Overlapping holidays -> 400 ERR-VAL-001
        List<HolidayItem> overlapping = List.of(
                new HolidayItem("H1", "Nghỉ A", LocalDate.of(2026, 4, 29), LocalDate.of(2026, 5, 1)),
                new HolidayItem("H2", "Nghỉ B", LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 3))
        );
        AppException ex = assertThrows(AppException.class, () -> ScheduleConflictUtil.validateHolidayList(overlapping));
        assertEquals(ErrorCodes.ERR_VAL_001.getCode(), ex.getCode());
    }
}
