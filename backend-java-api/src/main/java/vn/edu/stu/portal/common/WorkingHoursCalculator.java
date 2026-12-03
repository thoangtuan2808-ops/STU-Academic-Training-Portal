package vn.edu.stu.portal.common;

import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Pure business-time & tuition-deadline calculator enforcing BR-11, BR-23 & UC-29 (API-070):
 * - Computes elapsed administrative working hours from CreatedAt to NOW (UTC+07:00),
 *   strictly excluding Saturdays, Sundays, and semester holiday ranges in NAM_HOC_HOC_KY.LichNghiLeJSON.
 * - Flags CoQuaHan24h = 1 strictly when elapsed working hours > 24.0h (> 86,400 working seconds).
 * - Evaluates on-time submission (<= 23:59:59 NgayHanChotHocPhi) and 00:00:00 post-deadline portal lock.
 */
public final class WorkingHoursCalculator {

    public static final long WORKING_24H_THRESHOLD_SECONDS = 24L * 3600L;

    private WorkingHoursCalculator() {
    }

    /**
     * Checks whether a given date is a non-working day (Saturday, Sunday, or inside any holiday range).
     */
    public static boolean isNonWorkingDay(LocalDate date, List<ScheduleConflictUtil.HolidayItem> holidays) {
        if (date == null) {
            return true;
        }
        DayOfWeek dow = date.getDayOfWeek();
        if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
            return true;
        }
        return ScheduleConflictUtil.findHolidayOnDate(date, holidays) != null;
    }

    /**
     * Calculates exact elapsed working seconds between start and end (UTC+07:00),
     * excluding 100% of Saturdays, Sundays, and holidays in LichNghiLeJSON.
     */
    public static long calculateWorkingSeconds(LocalDateTime start, LocalDateTime end,
                                               List<ScheduleConflictUtil.HolidayItem> holidays) {
        if (start == null || end == null || !end.isAfter(start)) {
            return 0L;
        }
        List<ScheduleConflictUtil.HolidayItem> safeHolidays = holidays == null ? Collections.emptyList() : holidays;

        long totalSeconds = 0L;
        LocalDate curDate = start.toLocalDate();
        LocalDate endDate = end.toLocalDate();

        while (!curDate.isAfter(endDate)) {
            if (!isNonWorkingDay(curDate, safeHolidays)) {
                LocalDateTime dayStart = curDate.atStartOfDay();
                LocalDateTime dayEnd = curDate.plusDays(1).atStartOfDay();

                LocalDateTime segStart = start.isAfter(dayStart) ? start : dayStart;
                LocalDateTime segEnd = end.isBefore(dayEnd) ? end : dayEnd;
                if (segEnd.isAfter(segStart)) {
                    totalSeconds += Duration.between(segStart, segEnd).getSeconds();
                }
            }
            curDate = curDate.plusDays(1);
        }
        return totalSeconds;
    }

    /**
     * Calculates elapsed working hours as a decimal (e.g. 24.5 hours).
     */
    public static double calculateWorkingHours(LocalDateTime start, LocalDateTime end,
                                               List<ScheduleConflictUtil.HolidayItem> holidays) {
        return calculateWorkingSeconds(start, end, holidays) / 3600.0;
    }

    /**
     * UC-29 Job 2 rule: strictly overdue when working hours > 24.0h (> 86,400 working seconds).
     */
    public static boolean isOverdue24hWorkingHours(LocalDateTime createdAt, LocalDateTime nowVn,
                                                   List<ScheduleConflictUtil.HolidayItem> holidays) {
        return calculateWorkingSeconds(createdAt, nowVn, holidays) > WORKING_24H_THRESHOLD_SECONDS;
    }

    /**
     * BR-23: Receipt submitted <= 23:59:59 on NgayHanChotHocPhi is considered on-time (exempt from 00:00 lock).
     */
    public static boolean isSubmittedOnTime(LocalDateTime createdAt, LocalDate ngayHanChotHocPhi) {
        if (createdAt == null || ngayHanChotHocPhi == null) {
            return false;
        }
        LocalDateTime cutoff = ngayHanChotHocPhi.atTime(23, 59, 59);
        return !createdAt.isAfter(cutoff);
    }

    /**
     * BR-23: Returns true at or after 00:00:00 on the day immediately following NgayHanChotHocPhi.
     */
    public static boolean isPastTuitionDeadline(LocalDateTime nowVn, LocalDate ngayHanChotHocPhi) {
        if (nowVn == null || ngayHanChotHocPhi == null) {
            return false;
        }
        LocalDateTime lockStart = ngayHanChotHocPhi.plusDays(1).atStartOfDay();
        return !nowVn.isBefore(lockStart);
    }

    /**
     * Human-readable working-hours elapsed string for Portal 2 reconciliation queue (SCR-037).
     */
    public static String formatWorkingDuration(long workingSeconds) {
        long clamped = Math.max(0L, workingSeconds);
        long hours = clamped / 3600L;
        long minutes = (clamped % 3600L) / 60L;
        return hours + "h " + minutes + "p LV";
    }

    /**
     * Parses NAM_HOC_HOC_KY.LichNghiLeJSON array into HolidayItem objects.
     */
    @SuppressWarnings("unchecked")
    public static List<ScheduleConflictUtil.HolidayItem> parseHolidaysJson(String lichNghiLeJson) {
        if (lichNghiLeJson == null || lichNghiLeJson.isBlank()) {
            return Collections.emptyList();
        }
        try {
            List<Map<String, Object>> rawList = JsonUtil.mapper().readValue(lichNghiLeJson, List.class);
            List<ScheduleConflictUtil.HolidayItem> out = new ArrayList<>();
            for (Map<String, Object> item : rawList) {
                if (item == null) continue;
                String ma = item.get("maKyNghi") == null ? "" : String.valueOf(item.get("maKyNghi")).trim();
                String ten = item.get("tenNgayLe") == null ? "" : String.valueOf(item.get("tenNgayLe")).trim();
                String tuStr = item.get("tuNgay") == null ? null : String.valueOf(item.get("tuNgay")).trim();
                String denStr = item.get("denNgay") == null ? null : String.valueOf(item.get("denNgay")).trim();
                if (tuStr != null && !tuStr.isBlank() && denStr != null && !denStr.isBlank()) {
                    LocalDate tu = LocalDate.parse(tuStr, TimeUtil.DATE_FORMATTER);
                    LocalDate den = LocalDate.parse(denStr, TimeUtil.DATE_FORMATTER);
                    out.add(new ScheduleConflictUtil.HolidayItem(ma, ten, tu, den));
                }
            }
            return out;
        } catch (Exception ignored) {
            return Collections.emptyList();
        }
    }
}
