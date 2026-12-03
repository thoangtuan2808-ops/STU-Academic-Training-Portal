package vn.edu.stu.portal.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure domain rule evaluator for Course Registration (UC-23 | API-055..057 | BR-05, BR-06, FR-SV-02, PROJECT_RULES):
 * - Auto-classifies courses: 'Học mới' / 'Học lại' (F) / 'Học cải thiện' (D, C) / Blocked (B, A -> 422 ERR-REG-005).
 * - Sequentially enforces EXACTLY the 3 BR-05 conditions (strictly NO prerequisite checks):
 *     (1) Available seats (SiSoHienTai < SiSoToiDa) -> 409 ERR-REG-002
 *     (2) No duplicate MaMonHoc in semester & no 3D TKB overlap -> 422 ERR-REG-003
 *     (3) Credit cap <= 30 TC (normal) / <= 15 TC (Cảnh báo học vụ) -> 422 ERR-REG-004
 * - Computes tuition fee strictly via SoTinChi * DonGiaTinChi * HeSoHocPhi.
 */
public final class RegistrationRuleEvaluator {

    public static final int MAX_CREDITS_NORMAL = 30;
    public static final int MAX_CREDITS_WARNING = 15;

    private static final Set<String> ELIGIBLE_STUDENT_STATUSES = Set.of("Đang học", "Cảnh báo học vụ");
    private static final Set<String> OPEN_REGISTRATION_PHASES = Set.of(
            "Mở ĐK chính thức",
            "Mở đăng ký chính thức",
            "Mở điều chỉnh bổ sung"
    );

    private RegistrationRuleEvaluator() {
    }

    public static final class LockedGradeAttempt {
        private final String maMonHoc;
        private final BigDecimal diemTKHe10;
        private final String diemChu;
        private final BigDecimal diemHe4;

        public LockedGradeAttempt(String maMonHoc, BigDecimal diemTKHe10, String diemChu, BigDecimal diemHe4) {
            this.maMonHoc = maMonHoc;
            this.diemTKHe10 = diemTKHe10;
            this.diemChu = diemChu;
            this.diemHe4 = diemHe4;
        }

        public String getMaMonHoc() { return maMonHoc; }
        public BigDecimal getDiemTKHe10() { return diemTKHe10; }
        public String getDiemChu() { return diemChu; }
        public BigDecimal getDiemHe4() { return diemHe4; }
    }

    public static final class CourseClassification {
        private final String label;         // Học mới | Học lại | Học cải thiện | Đã đạt (B/A)
        private final boolean blocked;      // true if already B or A (>= 7.0)
        private final String highestLetter; // null, F, D, C, B, A
        private final BigDecimal highestScore;

        public CourseClassification(String label, boolean blocked, String highestLetter, BigDecimal highestScore) {
            this.label = label;
            this.blocked = blocked;
            this.highestLetter = highestLetter;
            this.highestScore = highestScore;
        }

        public String getLabel() { return label; }
        public boolean isBlocked() { return blocked; }
        public String getHighestLetter() { return highestLetter; }
        public BigDecimal getHighestScore() { return highestScore; }
    }

    public static final class RegistrationWindow {
        private final LocalDateTime dotChinhStart;
        private final LocalDateTime dotChinhEnd;
        private final LocalDateTime dotDieuChinhStart;
        private final LocalDateTime dotDieuChinhEnd;

        public RegistrationWindow(LocalDateTime dotChinhStart, LocalDateTime dotChinhEnd,
                                  LocalDateTime dotDieuChinhStart, LocalDateTime dotDieuChinhEnd) {
            this.dotChinhStart = dotChinhStart;
            this.dotChinhEnd = dotChinhEnd;
            this.dotDieuChinhStart = dotDieuChinhStart;
            this.dotDieuChinhEnd = dotDieuChinhEnd;
        }

        public LocalDateTime getDotChinhStart() { return dotChinhStart; }
        public LocalDateTime getDotChinhEnd() { return dotChinhEnd; }
        public LocalDateTime getDotDieuChinhStart() { return dotDieuChinhStart; }
        public LocalDateTime getDotDieuChinhEnd() { return dotDieuChinhEnd; }
    }

    public static final class SectionSnapshot {
        private final String maLHP;
        private final String maMonHoc;
        private final String tenMonHoc;
        private final int soTinChi;
        private final int thu;
        private final int tietBD;
        private final int soTiet;
        private final Set<Integer> weeks;
        private final int siSoHienTai;
        private final int siSoToiDa;
        private final String trangThaiLHP;

        public SectionSnapshot(String maLHP, String maMonHoc, String tenMonHoc, int soTinChi,
                               int thu, int tietBD, int soTiet, Set<Integer> weeks,
                               int siSoHienTai, int siSoToiDa, String trangThaiLHP) {
            this.maLHP = maLHP;
            this.maMonHoc = maMonHoc;
            this.tenMonHoc = tenMonHoc;
            this.soTinChi = soTinChi;
            this.thu = thu;
            this.tietBD = tietBD;
            this.soTiet = soTiet;
            this.weeks = weeks;
            this.siSoHienTai = siSoHienTai;
            this.siSoToiDa = siSoToiDa;
            this.trangThaiLHP = trangThaiLHP;
        }

        public String getMaLHP() { return maLHP; }
        public String getMaMonHoc() { return maMonHoc; }
        public String getTenMonHoc() { return tenMonHoc; }
        public int getSoTinChi() { return soTinChi; }
        public int getThu() { return thu; }
        public int getTietBD() { return tietBD; }
        public int getSoTiet() { return soTiet; }
        public Set<Integer> getWeeks() { return weeks; }
        public int getSiSoHienTai() { return siSoHienTai; }
        public int getSiSoToiDa() { return siSoToiDa; }
        public String getTrangThaiLHP() { return trangThaiLHP; }
    }

    public static int maxCreditsForStatus(String trangThaiHocVu) {
        return "Cảnh báo học vụ".equals(trangThaiHocVu) ? MAX_CREDITS_WARNING : MAX_CREDITS_NORMAL;
    }

    public static boolean isOpenPhase(String trangThaiDotDK) {
        return trangThaiDotDK != null && OPEN_REGISTRATION_PHASES.contains(trangThaiDotDK.trim());
    }

    /**
     * Classifies a course based on all locked historical attempts for a student (FR-SV-02 / API-055 / API-056).
     * - No history -> 'Học mới'
     * - Best grade F (< 4.0) -> 'Học lại'
     * - Best grade D or C (4.0 .. 6.9) -> 'Học cải thiện'
     * - Best grade B or A (>= 7.0) -> blocked (422 ERR-REG-005)
     */
    public static CourseClassification classifyCourse(List<LockedGradeAttempt> attemptsForCourse) {
        if (attemptsForCourse == null || attemptsForCourse.isEmpty()) {
            return new CourseClassification("Học mới", false, null, null);
        }

        LockedGradeAttempt best = null;
        for (LockedGradeAttempt a : attemptsForCourse) {
            if (a == null) continue;
            if (a.getDiemTKHe10() == null && a.getDiemHe4() == null && a.getDiemChu() == null) {
                continue;
            }
            if (best == null || compareAttempts(a, best) > 0) {
                best = a;
            }
        }
        if (best == null) {
            return new CourseClassification("Học mới", false, null, null);
        }

        String letter = resolveLetter(best);
        BigDecimal score10 = best.getDiemTKHe10();
        if ("A".equals(letter) || "B".equals(letter)
                || (score10 != null && score10.compareTo(new BigDecimal("7.0")) >= 0)) {
            String displayLetter = (letter == null || letter.isBlank()) ? "B" : letter;
            return new CourseClassification("Đã đạt (" + displayLetter + ")", true, displayLetter, score10);
        }
        if ("C".equals(letter) || "D".equals(letter)
                || (score10 != null && score10.compareTo(new BigDecimal("4.0")) >= 0)) {
            return new CourseClassification("Học cải thiện", false, letter, score10);
        }
        return new CourseClassification("Học lại", false, "F", score10);
    }

    public static void validateStudentEligibilityAndPeriod(String trangThaiHocVu, String trangThaiDotDK,
                                                           LocalDateTime nowVn, RegistrationWindow window) {
        if (trangThaiHocVu == null || !ELIGIBLE_STUDENT_STATUSES.contains(trangThaiHocVu.trim())) {
            throw AppException.of(ErrorCodes.ERR_REG_001,
                    "Trạng thái học vụ [" + trangThaiHocVu + "] không đủ điều kiện đăng ký học phần.");
        }
        if (!isOpenPhase(trangThaiDotDK)) {
            throw AppException.of(ErrorCodes.ERR_REG_001,
                    "Hiện không trong thời gian mở cổng đăng ký học phần (Trạng thái đợt: " + trangThaiDotDK + ").");
        }
        if (window != null && nowVn != null) {
            boolean hasPhase1 = window.getDotChinhStart() != null && window.getDotChinhEnd() != null;
            boolean hasPhase2 = window.getDotDieuChinhStart() != null && window.getDotDieuChinhEnd() != null;
            if (hasPhase1 || hasPhase2) {
                boolean inPhase1 = hasPhase1
                        && !nowVn.isBefore(window.getDotChinhStart()) && !nowVn.isAfter(window.getDotChinhEnd());
                boolean inPhase2 = hasPhase2
                        && !nowVn.isBefore(window.getDotDieuChinhStart()) && !nowVn.isAfter(window.getDotDieuChinhEnd());
                if (!inPhase1 && !inPhase2) {
                    throw AppException.of(ErrorCodes.ERR_REG_001,
                            "Thời điểm hiện tại nằm ngoài khung giờ Đợt đăng ký chính thức và Đợt điều chỉnh bổ sung.");
                }
            }
        }
    }

    /**
     * Checks course improvement block (ERR-REG-005) and then sequentially enforces EXACTLY the 3 BR-05 conditions
     * (explicitly NO prerequisite validation!).
     *
     * @return computed CoPhanLoai ('Học mới' | 'Học lại' | 'Học cải thiện')
     */
    public static String evaluateRegistrationRules(SectionSnapshot target,
                                                   List<SectionSnapshot> activeRegisteredSections,
                                                   List<LockedGradeAttempt> courseGradeHistory,
                                                   String trangThaiHocVu) {
        if (target == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp học phần yêu cầu.");
        }
        if (!"Mở đăng ký".equals(target.getTrangThaiLHP())) {
            throw AppException.of(ErrorCodes.ERR_REG_001,
                    "Lớp học phần [" + target.getMaLHP() + "] hiện không ở trạng thái Mở đăng ký.");
        }

        // Check improvement rule (FR-SV-02): Block B / A (>= 7.0) -> 422 ERR-REG-005
        CourseClassification classification = classifyCourse(courseGradeHistory);
        if (classification.isBlocked()) {
            throw AppException.of(ErrorCodes.ERR_REG_005,
                    "Môn học [" + target.getMaMonHoc() + "] đã đạt điểm " + classification.getHighestLetter()
                            + ", không thuộc diện đăng ký học cải thiện.");
        }

        // Condition 1 (BR-05 ĐK1): Available seats
        if (target.getSiSoHienTai() >= target.getSiSoToiDa()) {
            throw AppException.of(ErrorCodes.ERR_REG_002,
                    "Lớp học phần [" + target.getMaLHP() + "] vừa đầy chỗ, vui lòng chọn nhóm lớp khác.");
        }

        // Condition 2 (BR-05 ĐK2): No duplicate MaMonHoc in semester & no 3D TKB overlap (Thứ–Tiết–Tuần)
        int currentCredits = 0;
        if (activeRegisteredSections != null) {
            for (SectionSnapshot reg : activeRegisteredSections) {
                currentCredits += Math.max(0, reg.getSoTinChi());
                if (target.getMaMonHoc() != null && target.getMaMonHoc().equalsIgnoreCase(reg.getMaMonHoc())) {
                    throw AppException.of(ErrorCodes.ERR_REG_003,
                            "Bạn đã đăng ký môn [" + target.getMaMonHoc() + "] ở lớp [" + reg.getMaLHP() + "] trong học kỳ này.");
                }
                if (ScheduleConflictUtil.has3DOverlap(
                        target.getThu(), target.getTietBD(), target.getSoTiet(), target.getWeeks(),
                        reg.getThu(), reg.getTietBD(), reg.getSoTiet(), reg.getWeeks())) {
                    throw AppException.of(ErrorCodes.ERR_REG_003,
                            "Lớp học phần [" + target.getMaLHP() + "] bị trùng thời khóa biểu (Thứ " + target.getThu()
                                    + ", Tiết " + target.getTietBD() + "–" + (target.getTietBD() + target.getSoTiet() - 1)
                                    + ") với lớp [" + reg.getMaLHP() + "].");
                }
            }
        }

        // Condition 3 (BR-05 ĐK3): Credit ceiling (<= 30 normal / <= 15 Cảnh báo học vụ)
        int maxCredits = maxCreditsForStatus(trangThaiHocVu);
        int totalAfter = currentCredits + Math.max(0, target.getSoTinChi());
        if (totalAfter > maxCredits) {
            throw AppException.of(ErrorCodes.ERR_REG_004,
                    "Tổng số tín chỉ đăng ký (" + totalAfter + " TC) vượt quá giới hạn tối đa cho phép ("
                            + maxCredits + " tín chỉ đối với diện " + trangThaiHocVu + ").");
        }

        return classification.getLabel();
    }

    /**
     * PROJECT_RULES mandatory formula: SoTinChi * DonGiaTinChi * HeSoHocPhi (rounded HALF_UP to VND integer).
     */
    public static BigDecimal calculateTuitionVnd(int soTinChi, BigDecimal donGiaTinChi, BigDecimal heSoHocPhi) {
        if (soTinChi <= 0 || donGiaTinChi == null || donGiaTinChi.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal heSo = (heSoHocPhi == null || heSoHocPhi.compareTo(BigDecimal.ZERO) <= 0)
                ? BigDecimal.ONE : heSoHocPhi;
        return BigDecimal.valueOf(soTinChi)
                .multiply(donGiaTinChi)
                .multiply(heSo)
                .setScale(0, RoundingMode.HALF_UP);
    }

    private static int compareAttempts(LockedGradeAttempt a, LockedGradeAttempt b) {
        BigDecimal scoreA = a.getDiemTKHe10() != null ? a.getDiemTKHe10()
                : (a.getDiemHe4() != null ? a.getDiemHe4().multiply(new BigDecimal("2.5")) : BigDecimal.ZERO);
        BigDecimal scoreB = b.getDiemTKHe10() != null ? b.getDiemTKHe10()
                : (b.getDiemHe4() != null ? b.getDiemHe4().multiply(new BigDecimal("2.5")) : BigDecimal.ZERO);
        return scoreA.compareTo(scoreB);
    }

    private static String resolveLetter(LockedGradeAttempt attempt) {
        if (attempt.getDiemChu() != null && !attempt.getDiemChu().isBlank()) {
            return attempt.getDiemChu().trim().toUpperCase(Locale.ROOT);
        }
        if (attempt.getDiemTKHe10() != null) {
            return ValidationUtil.convertGradeScale(attempt.getDiemTKHe10(), false, false).getDiemChu();
        }
        if (attempt.getDiemHe4() != null) {
            BigDecimal g4 = attempt.getDiemHe4();
            if (g4.compareTo(new BigDecimal("4.0")) >= 0) return "A";
            if (g4.compareTo(new BigDecimal("3.0")) >= 0) return "B";
            if (g4.compareTo(new BigDecimal("2.0")) >= 0) return "C";
            if (g4.compareTo(new BigDecimal("1.0")) >= 0) return "D";
        }
        return "F";
    }
}
