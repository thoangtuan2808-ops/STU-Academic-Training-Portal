package vn.edu.stu.portal.config;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Centralized time utility enforcing Asia/Ho_Chi_Minh (UTC+07:00) and ISO-8601 (VAL-01, BR-23).
 */
public final class TimeUtil {

    public static final ZoneId ZONE_VN = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final ZoneOffset OFFSET_VN = ZoneOffset.ofHours(7);
    public static final DateTimeFormatter ISO_VN_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");
    public static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;
    public static final DateTimeFormatter COMPACT_TS_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private TimeUtil() {
    }

    public static ZonedDateTime nowZoned() {
        return ZonedDateTime.now(ZONE_VN);
    }

    public static OffsetDateTime now() {
        return OffsetDateTime.now(ZONE_VN);
    }

    public static LocalDateTime nowLocal() {
        return LocalDateTime.now(ZONE_VN).withNano(0);
    }

    public static LocalDate today() {
        return LocalDate.now(ZONE_VN);
    }

    public static String nowIso() {
        return ISO_VN_FORMATTER.format(now());
    }

    public static String formatIso(OffsetDateTime dt) {
        if (dt == null) {
            return null;
        }
        return ISO_VN_FORMATTER.format(dt.atZoneSameInstant(ZONE_VN));
    }

    public static String formatIso(LocalDateTime ldt) {
        if (ldt == null) {
            return null;
        }
        return ISO_VN_FORMATTER.format(ldt.atZone(ZONE_VN));
    }

    public static String formatIso(Timestamp ts) {
        if (ts == null) {
            return null;
        }
        return formatIso(ts.toLocalDateTime());
    }

    public static String formatIso(Instant instant) {
        if (instant == null) {
            return null;
        }
        return ISO_VN_FORMATTER.format(instant.atZone(ZONE_VN));
    }

    public static String formatDate(LocalDate date) {
        return date == null ? null : DATE_FORMATTER.format(date);
    }

    public static String formatDate(Date sqlDate) {
        return sqlDate == null ? null : DATE_FORMATTER.format(sqlDate.toLocalDate());
    }

    public static Timestamp toTimestamp(LocalDateTime ldt) {
        return ldt == null ? null : Timestamp.valueOf(ldt.withNano(0));
    }

    public static Timestamp nowTimestamp() {
        return Timestamp.valueOf(nowLocal());
    }

    public static LocalDateTime fromTimestamp(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }

    public static String compactNow() {
        return COMPACT_TS_FORMATTER.format(nowZoned());
    }

    /**
     * Parses an ISO-8601 date-time string (with +07:00/Z offset or yyyy-MM-dd) into LocalDateTime in Asia/Ho_Chi_Minh.
     */
    public static LocalDateTime parseIsoToLocalVn(String value, boolean endOfDayIfDateOnly) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        try {
            OffsetDateTime odt = OffsetDateTime.parse(trimmed);
            return odt.atZoneSameInstant(ZONE_VN).toLocalDateTime().withNano(0);
        } catch (DateTimeParseException ignored) {
            // Try LocalDateTime or LocalDate
        }
        try {
            return LocalDateTime.parse(trimmed).withNano(0);
        } catch (DateTimeParseException ignored) {
            // Try LocalDate
        }
        LocalDate date = LocalDate.parse(trimmed, DATE_FORMATTER);
        return endOfDayIfDateOnly ? date.atTime(23, 59, 59) : date.atStartOfDay();
    }
}
