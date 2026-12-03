package vn.edu.stu.portal.common;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure 3-dimensional schedule conflict engine (Thứ – Tiết – Tuần) implementing BR-07 & UC-15/19/20/21/23:
 * - Parses and validates LOP_HOC_PHAN.Thu_TietBD_SoTiet ('T2|1|4'), TuanHoc ('1-15', '1-5,7-15'),
 *   PHIEU_DAY_BU.TietBD_SoTiet ('1|4'), and TUI_BAI_THI.CaThi ('Ca 1 (07:30)').
 * - Detects room and lecturer collisions across Course Sections (LOP_HOC_PHAN),
 *   Approved Makeup Classes (PHIEU_DAY_BU), and Exam Bags (TUI_BAI_THI) -> 422 ERR-PLAN-001.
 * - Validates and checks holiday ranges (NAM_HOC_HOC_KY.LichNghiLeJSON).
 */
public final class ScheduleConflictUtil {

    private static final Pattern PERIOD_EXPLICIT_PATTERN = Pattern.compile("(\\d{1,2})\\s*[-|]\\s*(\\d{1,2})");
    private static final Pattern TIET_RANGE_PATTERN = Pattern.compile("(?i)ti[ếe]t\\s*(\\d{1,2})\\s*[-–]\\s*(\\d{1,2})");

    private ScheduleConflictUtil() {
    }

    public static final class DayPeriodSpec {
        private final int thu;      // 2 (Mon) .. 8 (Sun)
        private final int tietBD;   // 1 .. 15
        private final int soTiet;   // >= 1, tietBD + soTiet - 1 <= 15

        public DayPeriodSpec(int thu, int tietBD, int soTiet) {
            if (thu < 2 || thu > 8) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Thứ học phải nằm trong khoảng từ Thứ 2 đến Chủ nhật (2..8).");
            }
            validatePeriodRange(tietBD, soTiet);
            this.thu = thu;
            this.tietBD = tietBD;
            this.soTiet = soTiet;
        }

        public int getThu() { return thu; }
        public int getTietBD() { return tietBD; }
        public int getSoTiet() { return soTiet; }
        public int getTietKT() { return tietBD + soTiet - 1; }

        public String toCanonicalString() {
            return "T" + thu + "|" + tietBD + "|" + soTiet;
        }
    }

    public static final class PeriodRange {
        private final int tietBD;
        private final int soTiet;

        public PeriodRange(int tietBD, int soTiet) {
            validatePeriodRange(tietBD, soTiet);
            this.tietBD = tietBD;
            this.soTiet = soTiet;
        }

        public int getTietBD() { return tietBD; }
        public int getSoTiet() { return soTiet; }
        public int getTietKT() { return tietBD + soTiet - 1; }

        public String toCanonicalString() {
            return tietBD + "|" + soTiet;
        }
    }

    public static final class DateWeekSlot {
        private final int thu;
        private final int weekNumber;

        public DateWeekSlot(int thu, int weekNumber) {
            this.thu = thu;
            this.weekNumber = weekNumber;
        }

        public int getThu() { return thu; }
        public int getWeekNumber() { return weekNumber; }
    }

    public static final class SectionSchedule {
        private final String maLHP;
        private final String maMonHoc;
        private final String tenMonHoc;
        private final String maPhong;
        private final String maGV;
        private final int thu;
        private final int tietBD;
        private final int soTiet;
        private final Set<Integer> weeks;
        private final String trangThaiLHP;

        public SectionSchedule(String maLHP, String maMonHoc, String tenMonHoc, String maPhong, String maGV,
                               int thu, int tietBD, int soTiet, Set<Integer> weeks, String trangThaiLHP) {
            this.maLHP = maLHP;
            this.maMonHoc = maMonHoc;
            this.tenMonHoc = tenMonHoc;
            this.maPhong = maPhong;
            this.maGV = maGV;
            this.thu = thu;
            this.tietBD = tietBD;
            this.soTiet = soTiet;
            this.weeks = weeks == null ? Collections.emptySet() : Collections.unmodifiableSet(new TreeSet<>(weeks));
            this.trangThaiLHP = trangThaiLHP;
        }

        public String getMaLHP() { return maLHP; }
        public String getMaMonHoc() { return maMonHoc; }
        public String getTenMonHoc() { return tenMonHoc; }
        public String getMaPhong() { return maPhong; }
        public String getMaGV() { return maGV; }
        public int getThu() { return thu; }
        public int getTietBD() { return tietBD; }
        public int getSoTiet() { return soTiet; }
        public Set<Integer> getWeeks() { return weeks; }
        public String getTrangThaiLHP() { return trangThaiLHP; }
    }

    public static final class MakeupSchedule {
        private final int maPhieuDayBu;
        private final String maLHP;
        private final String maGV;
        private final String maPhongBu;
        private final LocalDate ngayDayBu;
        private final int tietBD;
        private final int soTiet;
        private final String trangThai;

        public MakeupSchedule(int maPhieuDayBu, String maLHP, String maGV, String maPhongBu,
                              LocalDate ngayDayBu, int tietBD, int soTiet, String trangThai) {
            this.maPhieuDayBu = maPhieuDayBu;
            this.maLHP = maLHP;
            this.maGV = maGV;
            this.maPhongBu = maPhongBu;
            this.ngayDayBu = ngayDayBu;
            this.tietBD = tietBD;
            this.soTiet = soTiet;
            this.trangThai = trangThai;
        }

        public int getMaPhieuDayBu() { return maPhieuDayBu; }
        public String getMaLHP() { return maLHP; }
        public String getMaGV() { return maGV; }
        public String getMaPhongBu() { return maPhongBu; }
        public LocalDate getNgayDayBu() { return ngayDayBu; }
        public int getTietBD() { return tietBD; }
        public int getSoTiet() { return soTiet; }
        public String getTrangThai() { return trangThai; }
    }

    public static final class ExamSchedule {
        private final String maTuiBaiThi;
        private final String maLHP;
        private final String maPhongThi;
        private final LocalDate ngayThi;
        private final String caThi;
        private final String maGVCham;
        private final String canBoCoiThi1;
        private final String canBoCoiThi2;

        public ExamSchedule(String maTuiBaiThi, String maLHP, String maPhongThi, LocalDate ngayThi,
                            String caThi, String maGVCham, String canBoCoiThi1, String canBoCoiThi2) {
            this.maTuiBaiThi = maTuiBaiThi;
            this.maLHP = maLHP;
            this.maPhongThi = maPhongThi;
            this.ngayThi = ngayThi;
            this.caThi = caThi;
            this.maGVCham = maGVCham;
            this.canBoCoiThi1 = canBoCoiThi1;
            this.canBoCoiThi2 = canBoCoiThi2;
        }

        public String getMaTuiBaiThi() { return maTuiBaiThi; }
        public String getMaLHP() { return maLHP; }
        public String getMaPhongThi() { return maPhongThi; }
        public LocalDate getNgayThi() { return ngayThi; }
        public String getCaThi() { return caThi; }
        public String getMaGVCham() { return maGVCham; }
        public String getCanBoCoiThi1() { return canBoCoiThi1; }
        public String getCanBoCoiThi2() { return canBoCoiThi2; }
    }

    public static final class CandidateSchedule {
        private final String excludeMaLHP;
        private final Integer excludeMaPhieuDayBu;
        private final String maPhong;
        private final String maGV;
        private final String tenGV;
        private final int thu;
        private final int tietBD;
        private final int soTiet;
        private final Set<Integer> weeks;
        private final LocalDate exactDate; // non-null for single-date makeup class check

        public CandidateSchedule(String excludeMaLHP, Integer excludeMaPhieuDayBu, String maPhong,
                                 String maGV, String tenGV, int thu, int tietBD, int soTiet,
                                 Set<Integer> weeks, LocalDate exactDate) {
            this.excludeMaLHP = excludeMaLHP;
            this.excludeMaPhieuDayBu = excludeMaPhieuDayBu;
            this.maPhong = maPhong;
            this.maGV = maGV;
            this.tenGV = tenGV;
            this.thu = thu;
            this.tietBD = tietBD;
            this.soTiet = soTiet;
            this.weeks = weeks == null ? Collections.emptySet() : Collections.unmodifiableSet(new TreeSet<>(weeks));
            this.exactDate = exactDate;
        }

        public String getExcludeMaLHP() { return excludeMaLHP; }
        public Integer getExcludeMaPhieuDayBu() { return excludeMaPhieuDayBu; }
        public String getMaPhong() { return maPhong; }
        public String getMaGV() { return maGV; }
        public String getTenGV() { return tenGV; }
        public int getThu() { return thu; }
        public int getTietBD() { return tietBD; }
        public int getSoTiet() { return soTiet; }
        public Set<Integer> getWeeks() { return weeks; }
        public LocalDate getExactDate() { return exactDate; }
    }

    public static final class ConflictResult {
        private final boolean conflict;
        private final String conflictSource; // LOP_HOC_PHAN | PHIEU_DAY_BU | TUI_BAI_THI
        private final String conflictCode;
        private final String resourceType;   // ROOM | LECTURER
        private final String message;

        private ConflictResult(boolean conflict, String conflictSource, String conflictCode,
                               String resourceType, String message) {
            this.conflict = conflict;
            this.conflictSource = conflictSource;
            this.conflictCode = conflictCode;
            this.resourceType = resourceType;
            this.message = message;
        }

        public static ConflictResult ok() {
            return new ConflictResult(false, null, null, null, null);
        }

        public static ConflictResult of(String source, String code, String resourceType, String message) {
            return new ConflictResult(true, source, code, resourceType, message);
        }

        public boolean hasConflict() { return conflict; }
        public String getConflictSource() { return conflictSource; }
        public String getConflictCode() { return conflictCode; }
        public String getResourceType() { return resourceType; }
        public String getMessage() { return message; }
    }

    public static final class HolidayItem {
        private final String maKyNghi;
        private final String tenNgayLe;
        private final LocalDate tuNgay;
        private final LocalDate denNgay;

        public HolidayItem(String maKyNghi, String tenNgayLe, LocalDate tuNgay, LocalDate denNgay) {
            this.maKyNghi = maKyNghi;
            this.tenNgayLe = tenNgayLe;
            this.tuNgay = tuNgay;
            this.denNgay = denNgay;
        }

        public String getMaKyNghi() { return maKyNghi; }
        public String getTenNgayLe() { return tenNgayLe; }
        public LocalDate getTuNgay() { return tuNgay; }
        public LocalDate getDenNgay() { return denNgay; }
    }

    // ==================== Parsers & Formatters ====================

    public static void validatePeriodRange(int tietBD, int soTiet) {
        if (tietBD < 1 || tietBD > 15) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tiết bắt đầu phải nằm trong khoảng [1..15].");
        }
        if (soTiet < 1 || tietBD + soTiet - 1 > 15) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Số tiết không hợp lệ: tiết bắt đầu (" + tietBD + ") + số tiết (" + soTiet + ") - 1 không được vượt quá tiết 15.");
        }
    }

    public static DayPeriodSpec parseThuTietSoTiet(String raw) {
        if (raw == null || raw.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu thông tin lịch học Thứ|Tiết bắt đầu|Số tiết.");
        }
        String[] parts = raw.trim().split("\\|");
        if (parts.length != 3) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Định dạng lịch học không hợp lệ (chuẩn: T2|1|4): " + raw);
        }
        try {
            String thuPart = parts[0].trim().toUpperCase(Locale.ROOT);
            if (thuPart.startsWith("T")) {
                thuPart = thuPart.substring(1);
            }
            int thu = Integer.parseInt(thuPart);
            int tietBD = Integer.parseInt(parts[1].trim());
            int soTiet = Integer.parseInt(parts[2].trim());
            return new DayPeriodSpec(thu, tietBD, soTiet);
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Giá trị số trong Thứ|Tiết|Số tiết không hợp lệ: " + raw);
        }
    }

    public static PeriodRange parseTietBDSoTiet(String raw) {
        if (raw == null || raw.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu thông tin tiết dạy bù (định dạng TiếtBĐ|SốTiết).");
        }
        String[] parts = raw.trim().split("\\|");
        if (parts.length != 2) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Định dạng tiết dạy bù không hợp lệ (chuẩn: 1|4): " + raw);
        }
        try {
            int tietBD = Integer.parseInt(parts[0].trim());
            int soTiet = Integer.parseInt(parts[1].trim());
            return new PeriodRange(tietBD, soTiet);
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Giá trị tiết dạy bù không phải số nguyên: " + raw);
        }
    }

    /**
     * Parses week specification such as '1-15', '1-5,7-15', '2,4,6' into an ordered Set of week numbers (1..52).
     */
    public static Set<Integer> parseWeeks(String tuanHoc) {
        if (tuanHoc == null || tuanHoc.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Chuỗi tuần học (tuanHoc) không được để trống.");
        }
        Set<Integer> result = new TreeSet<>();
        String[] tokens = tuanHoc.trim().split(",");
        for (String token : tokens) {
            String t = token.trim();
            if (t.isEmpty()) {
                continue;
            }
            if (t.contains("-")) {
                String[] bounds = t.split("-");
                if (bounds.length != 2) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Định dạng khoảng tuần học không hợp lệ: " + t);
                }
                try {
                    int start = Integer.parseInt(bounds[0].trim());
                    int end = Integer.parseInt(bounds[1].trim());
                    if (start < 1 || end > 52 || start > end) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001,
                                "Khoảng tuần học phải nằm trong [1..52] và tuần đầu <= tuần cuối: " + t);
                    }
                    for (int w = start; w <= end; w++) {
                        result.add(w);
                    }
                } catch (NumberFormatException ex) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Tuần học không đúng định dạng số: " + t);
                }
            } else {
                try {
                    int w = Integer.parseInt(t);
                    if (w < 1 || w > 52) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001, "Số tuần học phải nằm trong [1..52]: " + t);
                    }
                    result.add(w);
                } catch (NumberFormatException ex) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Tuần học không đúng định dạng số: " + t);
                }
            }
        }
        if (result.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Chuỗi tuần học không chứa tuần hợp lệ nào.");
        }
        return result;
    }

    public static int toThu(LocalDate date) {
        if (date == null) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Ngày học không được để trống.");
        }
        DayOfWeek dow = date.getDayOfWeek();
        return dow == DayOfWeek.SUNDAY ? 8 : dow.getValue() + 1;
    }

    public static DateWeekSlot toThuAndWeek(LocalDate date, LocalDate semesterStartDate) {
        int thu = toThu(date);
        int weekNum = 1;
        if (semesterStartDate != null) {
            LocalDate week1Monday = semesterStartDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            long days = ChronoUnit.DAYS.between(week1Monday, date);
            weekNum = (int) Math.floorDiv(days, 7L) + 1;
        }
        return new DateWeekSlot(thu, weekNum);
    }

    /**
     * Maps exam shift labels ('Ca 1 (07:30)', 'Ca 2 (09:45)', 'Tiết 7-9', '7|3') into (tietBD, soTiet).
     */
    public static PeriodRange parseExamShift(String caThi) {
        if (caThi == null || caThi.isBlank()) {
            return new PeriodRange(1, 3);
        }
        String raw = caThi.trim();
        Matcher tietMatcher = TIET_RANGE_PATTERN.matcher(raw);
        if (tietMatcher.find()) {
            int start = Integer.parseInt(tietMatcher.group(1));
            int end = Integer.parseInt(tietMatcher.group(2));
            if (start >= 1 && end >= start && end <= 15) {
                return new PeriodRange(start, end - start + 1);
            }
        }
        if (raw.contains("|")) {
            Matcher m = PERIOD_EXPLICIT_PATTERN.matcher(raw);
            if (m.find()) {
                int start = Integer.parseInt(m.group(1));
                int count = Integer.parseInt(m.group(2));
                if (start >= 1 && count >= 1 && start + count - 1 <= 15) {
                    return new PeriodRange(start, count);
                }
            }
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        if (lower.contains("ca 1") || lower.contains("07:30") || lower.contains("7:30")) {
            return new PeriodRange(1, 3);
        }
        if (lower.contains("ca 2") || lower.contains("09:45") || lower.contains("9:45") || lower.contains("09:30")) {
            return new PeriodRange(4, 2);
        }
        if (lower.contains("ca 3") || lower.contains("13:00") || lower.contains("13:15") || lower.contains("13:30")) {
            return new PeriodRange(6, 3);
        }
        if (lower.contains("ca 4") || lower.contains("15:15") || lower.contains("15:30")) {
            return new PeriodRange(9, 2);
        }
        if (lower.contains("ca 5") || lower.contains("17:45") || lower.contains("18:00")) {
            return new PeriodRange(11, 3);
        }
        return new PeriodRange(1, 3);
    }

    // ==================== 3D Overlap Core Logic (BR-07) ====================

    public static boolean hasPeriodOverlap(int startA, int countA, int startB, int countB) {
        int endA = startA + countA - 1;
        int endB = startB + countB - 1;
        return startA <= endB && startB <= endA;
    }

    public static boolean hasWeekOverlap(Set<Integer> weeksA, Set<Integer> weeksB) {
        if (weeksA == null || weeksB == null || weeksA.isEmpty() || weeksB.isEmpty()) {
            return false;
        }
        for (Integer w : weeksA) {
            if (weeksB.contains(w)) {
                return true;
            }
        }
        return false;
    }

    public static boolean has3DOverlap(int thuA, int tietBDA, int soTietA, Set<Integer> weeksA,
                                       int thuB, int tietBDB, int soTietB, Set<Integer> weeksB) {
        if (thuA != thuB) {
            return false;
        }
        if (!hasPeriodOverlap(tietBDA, soTietA, tietBDB, soTietB)) {
            return false;
        }
        return hasWeekOverlap(weeksA, weeksB);
    }

    /**
     * Checks 3D room & lecturer schedule conflicts against:
     * (1) Active LOP_HOC_PHAN (TrangThaiLHP != 'Đã hủy')
     * (2) Approved PHIEU_DAY_BU (TrangThai == 'Đã duyệt dạy bù')
     * (3) TUI_BAI_THI (Room MaPhongThi & Proctors/Grader)
     */
    public static ConflictResult checkConflict(CandidateSchedule candidate,
                                               LocalDate semesterStartDate,
                                               List<SectionSchedule> existingSections,
                                               List<MakeupSchedule> approvedMakeups,
                                               List<ExamSchedule> examSchedules) {
        String candRoom = normalizeCode(candidate.getMaPhong());
        String candGv = normalizeCode(candidate.getMaGV());
        String candTenGv = normalizeText(candidate.getTenGV());

        // 1. Check against active LOP_HOC_PHAN
        if (existingSections != null) {
            for (SectionSchedule sec : existingSections) {
                if ("Đã hủy".equalsIgnoreCase(sec.getTrangThaiLHP())) {
                    continue;
                }
                if (candidate.getExcludeMaLHP() != null
                        && candidate.getExcludeMaLHP().equalsIgnoreCase(sec.getMaLHP())) {
                    continue;
                }
                if (!has3DOverlap(candidate.getThu(), candidate.getTietBD(), candidate.getSoTiet(), candidate.getWeeks(),
                        sec.getThu(), sec.getTietBD(), sec.getSoTiet(), sec.getWeeks())) {
                    continue;
                }
                if (candRoom != null && candRoom.equals(normalizeCode(sec.getMaPhong()))) {
                    return ConflictResult.of("LOP_HOC_PHAN", sec.getMaLHP(), "ROOM",
                            "Phòng học [" + candidate.getMaPhong() + "] bị trùng lịch Thứ " + candidate.getThu()
                                    + " (Tiết " + candidate.getTietBD() + "–" + (candidate.getTietBD() + candidate.getSoTiet() - 1)
                                    + ") với lớp học phần [" + sec.getMaLHP() + "].");
                }
                if (candGv != null && candGv.equals(normalizeCode(sec.getMaGV()))) {
                    return ConflictResult.of("LOP_HOC_PHAN", sec.getMaLHP(), "LECTURER",
                            "Giảng viên [" + candidate.getMaGV() + "] bị trùng lịch giảng dạy Thứ " + candidate.getThu()
                                    + " (Tiết " + candidate.getTietBD() + "–" + (candidate.getTietBD() + candidate.getSoTiet() - 1)
                                    + ") với lớp học phần [" + sec.getMaLHP() + "].");
                }
            }
        }

        // 2. Check against Approved PHIEU_DAY_BU
        if (approvedMakeups != null) {
            for (MakeupSchedule mk : approvedMakeups) {
                if (!"Đã duyệt dạy bù".equalsIgnoreCase(mk.getTrangThai())) {
                    continue;
                }
                if (candidate.getExcludeMaPhieuDayBu() != null
                        && candidate.getExcludeMaPhieuDayBu().intValue() == mk.getMaPhieuDayBu()) {
                    continue;
                }
                if (mk.getNgayDayBu() == null) {
                    continue;
                }
                boolean timeOverlap;
                if (candidate.getExactDate() != null) {
                    timeOverlap = candidate.getExactDate().equals(mk.getNgayDayBu())
                            && hasPeriodOverlap(candidate.getTietBD(), candidate.getSoTiet(), mk.getTietBD(), mk.getSoTiet());
                } else {
                    DateWeekSlot mkSlot = toThuAndWeek(mk.getNgayDayBu(), semesterStartDate);
                    timeOverlap = has3DOverlap(
                            candidate.getThu(), candidate.getTietBD(), candidate.getSoTiet(), candidate.getWeeks(),
                            mkSlot.getThu(), mk.getTietBD(), mk.getSoTiet(), Set.of(mkSlot.getWeekNumber())
                    );
                }
                if (!timeOverlap) {
                    continue;
                }
                String mkCode = "DAYBU#" + mk.getMaPhieuDayBu() + " (" + mk.getMaLHP() + ")";
                if (candRoom != null && candRoom.equals(normalizeCode(mk.getMaPhongBu()))) {
                    return ConflictResult.of("PHIEU_DAY_BU", mkCode, "ROOM",
                            "Phòng học [" + candidate.getMaPhong() + "] bị trùng lịch với phiếu dạy bù đã duyệt ["
                                    + mkCode + "] ngày " + mk.getNgayDayBu() + ".");
                }
                if (candGv != null && candGv.equals(normalizeCode(mk.getMaGV()))) {
                    return ConflictResult.of("PHIEU_DAY_BU", mkCode, "LECTURER",
                            "Giảng viên [" + candidate.getMaGV() + "] bị trùng lịch với phiếu dạy bù đã duyệt ["
                                    + mkCode + "] ngày " + mk.getNgayDayBu() + ".");
                }
            }
        }

        // 3. Check against TUI_BAI_THI (Exam Rooms & Proctoring/Grading Schedule)
        if (examSchedules != null) {
            for (ExamSchedule ex : examSchedules) {
                if (ex.getNgayThi() == null) {
                    continue;
                }
                PeriodRange examPeriods = parseExamShift(ex.getCaThi());
                boolean timeOverlap;
                if (candidate.getExactDate() != null) {
                    timeOverlap = candidate.getExactDate().equals(ex.getNgayThi())
                            && hasPeriodOverlap(candidate.getTietBD(), candidate.getSoTiet(),
                            examPeriods.getTietBD(), examPeriods.getSoTiet());
                } else {
                    DateWeekSlot exSlot = toThuAndWeek(ex.getNgayThi(), semesterStartDate);
                    timeOverlap = has3DOverlap(
                            candidate.getThu(), candidate.getTietBD(), candidate.getSoTiet(), candidate.getWeeks(),
                            exSlot.getThu(), examPeriods.getTietBD(), examPeriods.getSoTiet(), Set.of(exSlot.getWeekNumber())
                    );
                }
                if (!timeOverlap) {
                    continue;
                }
                if (candRoom != null && candRoom.equals(normalizeCode(ex.getMaPhongThi()))) {
                    return ConflictResult.of("TUI_BAI_THI", ex.getMaTuiBaiThi(), "ROOM",
                            "Phòng học [" + candidate.getMaPhong() + "] bị trùng lịch với ca thi ["
                                    + ex.getMaTuiBaiThi() + "] ngày " + ex.getNgayThi() + " (" + ex.getCaThi() + ").");
                }
                if (candGv != null && matchesExamLecturer(candGv, candTenGv, ex)) {
                    return ConflictResult.of("TUI_BAI_THI", ex.getMaTuiBaiThi(), "LECTURER",
                            "Giảng viên [" + candidate.getMaGV() + "] bị trùng lịch coi thi với ca thi ["
                                    + ex.getMaTuiBaiThi() + "] ngày " + ex.getNgayThi() + " (" + ex.getCaThi() + ").");
                }
            }
        }

        return ConflictResult.ok();
    }

    public static void assertNoConflict(CandidateSchedule candidate,
                                        LocalDate semesterStartDate,
                                        List<SectionSchedule> existingSections,
                                        List<MakeupSchedule> approvedMakeups,
                                        List<ExamSchedule> examSchedules) {
        ConflictResult res = checkConflict(candidate, semesterStartDate, existingSections, approvedMakeups, examSchedules);
        if (res.hasConflict()) {
            throw AppException.of(ErrorCodes.ERR_PLAN_001, res.getMessage());
        }
    }

    // ==================== Holiday Validation & Lookup (UC-15 / UC-21) ====================

    public static void validateHolidayList(List<HolidayItem> holidays) {
        if (holidays == null) {
            return;
        }
        Set<String> seenIds = new HashSet<>();
        List<HolidayItem> checked = new ArrayList<>();
        for (HolidayItem item : holidays) {
            if (item == null || item.getMaKyNghi() == null || item.getMaKyNghi().isBlank()
                    || item.getTenNgayLe() == null || item.getTenNgayLe().isBlank()
                    || item.getTuNgay() == null || item.getDenNgay() == null) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Mỗi kỳ nghỉ lễ phải có đầy đủ maKyNghi, tenNgayLe, tuNgay và denNgay (VAL-01).");
            }
            if (item.getTuNgay().isAfter(item.getDenNgay())) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Kỳ nghỉ [" + item.getMaKyNghi() + "] có ngày bắt đầu lớn hơn ngày kết thúc.");
            }
            String idKey = item.getMaKyNghi().trim().toUpperCase(Locale.ROOT);
            if (!seenIds.add(idKey)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Trùng mã kỳ nghỉ lễ [" + item.getMaKyNghi() + "].");
            }
            for (HolidayItem prev : checked) {
                boolean overlaps = !item.getTuNgay().isAfter(prev.getDenNgay())
                        && !prev.getTuNgay().isAfter(item.getDenNgay());
                if (overlaps) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Khoảng ngày kỳ nghỉ [" + item.getMaKyNghi() + "] bị giao trùng với kỳ nghỉ ["
                                    + prev.getMaKyNghi() + "].");
                }
            }
            checked.add(item);
        }
    }

    public static HolidayItem findHolidayOnDate(LocalDate date, List<HolidayItem> holidays) {
        if (date == null || holidays == null) {
            return null;
        }
        for (HolidayItem h : holidays) {
            if (h.getTuNgay() != null && h.getDenNgay() != null
                    && !date.isBefore(h.getTuNgay()) && !date.isAfter(h.getDenNgay())) {
                return h;
            }
        }
        return null;
    }

    private static boolean matchesExamLecturer(String candGvUpper, String candTenLower, ExamSchedule ex) {
        if (candGvUpper.equals(normalizeCode(ex.getMaGVCham()))) {
            return true;
        }
        String c1 = normalizeText(ex.getCanBoCoiThi1());
        String c2 = normalizeText(ex.getCanBoCoiThi2());
        String gvLower = candGvUpper.toLowerCase(Locale.ROOT);
        if (c1 != null && (c1.equals(gvLower) || (candTenLower != null && c1.equals(candTenLower)))) {
            return true;
        }
        return c2 != null && (c2.equals(gvLower) || (candTenLower != null && c2.equals(candTenLower)));
    }

    private static String normalizeCode(String s) {
        return (s == null || s.isBlank()) ? null : s.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizeText(String s) {
        return (s == null || s.isBlank()) ? null : s.trim().toLowerCase(Locale.ROOT);
    }

    public static String formatWeeksCompact(Set<Integer> weeks) {
        if (weeks == null || weeks.isEmpty()) {
            return "";
        }
        List<Integer> sorted = new ArrayList<>(new LinkedHashSet<>(new TreeSet<>(weeks)));
        StringBuilder sb = new StringBuilder();
        int rangeStart = sorted.get(0);
        int prev = rangeStart;
        for (int i = 1; i < sorted.size(); i++) {
            int cur = sorted.get(i);
            if (cur == prev + 1) {
                prev = cur;
            } else {
                appendWeekRange(sb, rangeStart, prev);
                rangeStart = cur;
                prev = cur;
            }
        }
        appendWeekRange(sb, rangeStart, prev);
        return sb.toString();
    }

    private static void appendWeekRange(StringBuilder sb, int start, int end) {
        if (sb.length() > 0) {
            sb.append(',');
        }
        if (start == end) {
            sb.append(start);
        } else {
            sb.append(start).append('-').append(end);
        }
    }
}
