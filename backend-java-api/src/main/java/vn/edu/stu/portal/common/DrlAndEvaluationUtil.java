package vn.edu.stu.portal.common;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import vn.edu.stu.portal.config.JsonUtil;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

/**
 * Pure domain calculation, threshold evaluation, Excel export, and RBAC widget-scope utility
 * for Module 7 (UC-38..UC-44 | API-090..API-106 | BR-17..BR-21, VAL-07, EXEC-01).
 */
public final class DrlAndEvaluationUtil {

    private static final Pattern TWO_DIGIT_COHORT = Pattern.compile("(\\d{2})$");
    private static final Pattern FOUR_DIGIT_YEAR = Pattern.compile("(20\\d{2})");

    private static final BigDecimal ZERO_2 = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal GPA_Y1_S1_THRESHOLD = new BigDecimal("0.80");
    private static final BigDecimal GPA_DEFAULT_THRESHOLD = new BigDecimal("1.00");
    private static final BigDecimal GPA_LIFT_WARNING = new BigDecimal("2.00");

    private static final BigDecimal CPA_Y1_THRESHOLD = new BigDecimal("1.20");
    private static final BigDecimal CPA_Y2_THRESHOLD = new BigDecimal("1.40");
    private static final BigDecimal CPA_Y3_THRESHOLD = new BigDecimal("1.60");
    private static final BigDecimal CPA_Y4_THRESHOLD = new BigDecimal("1.80");

    private static final BigDecimal SCHOLARSHIP_EXCELLENT_GPA = new BigDecimal("3.60");
    private static final BigDecimal SCHOLARSHIP_GOOD_GPA = new BigDecimal("3.20");
    private static final BigDecimal SCHOLARSHIP_FAIR_GPA = new BigDecimal("2.50");

    private static final BigDecimal PASS_GRADE_4 = new BigDecimal("1.0");
    private static final BigDecimal MIN_SCHOLARSHIP_COURSE_GRADE_4 = new BigDecimal("2.0"); // Grade C

    private DrlAndEvaluationUtil() {
    }

    // ==================== BR-17 / VAL-07: CTSV Discipline & 3-Level DRL ====================

    /**
     * BR-17: Calculates Section 2 deduction (max 25 points):
     * - Absent/Failed SHCD: -10 pts
     * - Failed/Skipped Health Check: -5 pts
     * - Missing Residence Declaration (when penalty applies): -10 pts
     * STRICTLY NEVER deducts for overdue tuition or BHYT (AC-17).
     */
    public static int calculateDiemTruMuc2(boolean kqSHCD, boolean kqKhamSK, boolean applyResidencePenalty) {
        int penalty = 0;
        if (!kqSHCD) penalty += 10;
        if (!kqKhamSK) penalty += 5;
        if (applyResidencePenalty) penalty += 10;
        return Math.min(25, penalty);
    }

    /**
     * BR-17: Auto-transition score when student misses Level 1 deadline:
     * CLAMP(DiemSan - DiemTruMuc2 + MIN(20, DiemCongMuc3), 0, 100).
     */
    public static int calculateAutoTransitionC1Score(int diemSan, int diemTruMuc2, int diemCongMuc3) {
        int cappedM3 = Math.max(0, Math.min(20, diemCongMuc3));
        int cleanTru = Math.max(0, Math.min(25, diemTruMuc2));
        return ValidationUtil.clampDrlTotal(diemSan - cleanTru + cappedM3);
    }

    /**
     * BR-19: Section 3 activity bonus is capped at 20 points per semester,
     * while CTXH days accumulate without cap across the entire program.
     */
    public static int addDiemCongMuc3Capped(int currentM3, int bonusM3) {
        int cur = Math.max(0, currentM3);
        int add = Math.max(0, bonusM3);
        return Math.min(20, cur + add);
    }

    public static BigDecimal addCtxhDaysUncapped(BigDecimal currentCtxh, BigDecimal addDays) {
        BigDecimal cur = currentCtxh == null ? BigDecimal.ZERO : currentCtxh;
        BigDecimal add = addDays == null ? BigDecimal.ZERO : addDays;
        return cur.add(add).setScale(1, RoundingMode.HALF_UP);
    }

    /**
     * VAL-07 / BR-17 / BR-18: Validates 5 DRL criteria (M1: 0-20 independent of GPA,
     * M2: 0-25 [at C1 <= 25 - DiemTruMuc2], M3: 0-20 [at C1 locked to DiemCongMuc3],
     * M4: 0-25, M5: 0-10) and returns CLAMP(sum, 0, 100).
     */
    public static int validateAndSumFiveCriteria(int m1, int m2, int m3, int m4, int m5,
                                                 Integer maxM2Allowed, Integer lockedM3) {
        if (!ValidationUtil.isValidDrlCriteria(m1, m2, m3, m4, m5)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Điểm 5 tiêu chí ĐRL vượt khung cho phép (M1: 0–20, M2: 0–25, M3: 0–20, M4: 0–25, M5: 0–10 – VAL-07).");
        }
        if (maxM2Allowed != null && m2 > maxM2Allowed) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Mục 2 (Chấp hành nội quy) tối đa " + maxM2Allowed + " điểm sau khi trừ vi phạm đầu kỳ (BR-17).");
        }
        if (lockedM3 != null && m3 != lockedM3) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Mục 3 (Hoạt động CT-XH) tại Cấp 1 khóa tự động theo điểm cộng hoạt động (" + lockedM3 + " điểm).");
        }
        return ValidationUtil.clampDrlTotal(m1 + m2 + m3 + m4 + m5);
    }

    /**
     * Classifies a cumulative average DRL score using STU's 6-level scale matching ValidationUtil.classifyDrl.
     */
    public static String classifyDrlAverage(BigDecimal avgScore) {
        if (avgScore == null) return "Chưa xếp loại";
        if (avgScore.compareTo(new BigDecimal("90")) >= 0) return "Xuất sắc";
        if (avgScore.compareTo(new BigDecimal("80")) >= 0) return "Tốt";
        if (avgScore.compareTo(new BigDecimal("65")) >= 0) return "Khá";
        if (avgScore.compareTo(new BigDecimal("50")) >= 0) return "Trung bình";
        if (avgScore.compareTo(new BigDecimal("35")) >= 0) return "Yếu";
        return "Kém";
    }

    /**
     * Computes student cumulative DRL summary across all semesters:
     * - totalSemesters: total DRL forms across semesters
     * - lockedSemesters: forms with TrangThaiDRL == 'Đã chốt cấp Trường'
     * - averageDrl: HALF_UP 2-decimal average of TongDiem across locked semesters (0.00 if none locked)
     * - overallRank: STU 6-level rank from averageDrl ('Chưa xếp loại' if none locked)
     * - totalCtxhDays: uncapped cumulative CTXH days from SINH_VIEN.TongNgayCTXH
     */
    public static Map<String, Object> computeDrlSummary(List<Map<String, Object>> drlHistory, BigDecimal totalCtxhDays) {
        int totalSemesters = drlHistory == null ? 0 : drlHistory.size();
        int lockedSemesters = 0;
        long lockedScoreSum = 0L;

        if (drlHistory != null) {
            for (Map<String, Object> row : drlHistory) {
                if (row == null) continue;
                String status = strVal(row.get("trangThaiDRL"));
                if (!"Đã chốt cấp Trường".equals(status)) continue;
                Object scoreObj = row.get("diemCap3_CTSV");
                if (scoreObj == null) scoreObj = row.get("tongDiem");
                if (scoreObj instanceof Number) {
                    lockedSemesters++;
                    lockedScoreSum += ValidationUtil.clampDrlTotal(((Number) scoreObj).intValue());
                }
            }
        }

        BigDecimal averageDrl = lockedSemesters == 0
                ? ZERO_2
                : BigDecimal.valueOf(lockedScoreSum).divide(BigDecimal.valueOf(lockedSemesters), 2, RoundingMode.HALF_UP);
        String overallRank = lockedSemesters == 0 ? "Chưa xếp loại" : classifyDrlAverage(averageDrl);
        BigDecimal ctxh = (totalCtxhDays == null ? BigDecimal.ZERO : totalCtxhDays).setScale(1, RoundingMode.HALF_UP);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalSemesters", totalSemesters);
        summary.put("lockedSemesters", lockedSemesters);
        summary.put("averageDrl", averageDrl);
        summary.put("overallRank", overallRank);
        summary.put("totalCtxhDays", ctxh);
        return summary;
    }

    /**
     * Exports BM-CTSV-01.xlsx (3-level DRL summary with 5-criteria breakdown & 6-level classification).
     */
    public static byte[] buildBmCtsv01Xlsx(String maHocKy, List<Map<String, Object>> rows) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("BM-CTSV-01");
            CellStyle headerStyle = createBoldStyle(wb);

            String[] headers = {
                    "STT", "Mã phiếu", "MSSV", "Họ và tên", "Lớp HC", "Học kỳ",
                    "Điểm sàn", "SHCD", "Khám SK", "Cư trú", "Trừ M2", "Cộng M3",
                    "M1 (0-20)", "M2 (0-25)", "M3 (0-20)", "M4 (0-25)", "M5 (0-10)",
                    "Điểm C1 (SV)", "Điểm C2 (CVHT)", "Điểm C3 (CTSV)", "Xếp loại ĐRL", "Trạng thái"
            };
            Row header = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            int rIdx = 1;
            if (rows != null) {
                for (Map<String, Object> row : rows) {
                    Row r = sheet.createRow(rIdx);
                    r.createCell(0).setCellValue(rIdx);
                    r.createCell(1).setCellValue(strVal(row.get("maPhieuDRL")));
                    r.createCell(2).setCellValue(strVal(row.get("maSV")));
                    r.createCell(3).setCellValue(strVal(row.get("hoTenSV")));
                    r.createCell(4).setCellValue(strVal(row.get("maLopHC")));
                    r.createCell(5).setCellValue(row.get("maHocKy") != null ? strVal(row.get("maHocKy")) : strVal(maHocKy));
                    r.createCell(6).setCellValue(intOrZero(row.get("diemSan")));
                    r.createCell(7).setCellValue(Boolean.TRUE.equals(row.get("kqSHCD")) ? "Đạt" : "Không đạt (-10)");
                    r.createCell(8).setCellValue(Boolean.TRUE.equals(row.get("kqKhamSK")) ? "Đạt" : "Không đạt (-5)");
                    r.createCell(9).setCellValue(strVal(row.get("trangThaiCuTru")));
                    r.createCell(10).setCellValue(intOrZero(row.get("diemTruMuc2")));
                    r.createCell(11).setCellValue(intOrZero(row.get("diemCongMuc3")));
                    r.createCell(12).setCellValue(intOrZero(row.get("muc1_HocTap")));
                    r.createCell(13).setCellValue(intOrZero(row.get("muc2_NoiQuy")));
                    r.createCell(14).setCellValue(intOrZero(row.get("muc3_HoatDong")));
                    r.createCell(15).setCellValue(intOrZero(row.get("muc4_CongDan")));
                    r.createCell(16).setCellValue(intOrZero(row.get("muc5_CanBoThanhTich")));
                    setOptionalIntCell(r.createCell(17), row.get("diemCap1_SV"));
                    setOptionalIntCell(r.createCell(18), row.get("diemCap2_CVHT"));
                    setOptionalIntCell(r.createCell(19), row.get("diemCap3_CTSV"));
                    r.createCell(20).setCellValue(strVal(row.get("xepLoaiDRL")));
                    r.createCell(21).setCellValue(strVal(row.get("trangThaiDRL")));
                    rIdx++;
                }
            }

            for (int i = 0; i < headers.length; i++) {
                sheet.setColumnWidth(i, (i == 3 || i == 20 || i == 21) ? 6500 : 3600);
            }
            wb.write(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new AppException(500, "ERR-SYS-500", "Lỗi xuất bảng tổng hợp Điểm rèn luyện BM-CTSV-01.xlsx.");
        }
    }

    // ==================== BR-20: Academic Warning, Dismissal, Scholarship & Pre-Graduation ====================

    /**
     * Resolves cohort entry calendar year from NienKhoa (e.g. 'D23' -> 2023, '2023' -> 2023).
     */
    public static int resolveCohortStartYear(String nienKhoa) {
        if (nienKhoa == null || nienKhoa.isBlank()) {
            return LocalDate.now().getYear();
        }
        String trimmed = nienKhoa.trim();
        Matcher m4 = FOUR_DIGIT_YEAR.matcher(trimmed);
        if (m4.find()) {
            return Integer.parseInt(m4.group(1));
        }
        Matcher m2 = TWO_DIGIT_COHORT.matcher(trimmed);
        if (m2.find()) {
            return 2000 + Integer.parseInt(m2.group(1));
        }
        return LocalDate.now().getYear();
    }

    /**
     * Resolves academic start year from NamHoc (e.g. '2026-2027' -> 2026) or MaHocKy (e.g. 'HK1_2627' -> 2026).
     */
    public static int resolveAcademicStartYear(String namHoc, String maHocKy) {
        if (namHoc != null) {
            Matcher m4 = FOUR_DIGIT_YEAR.matcher(namHoc);
            if (m4.find()) {
                return Integer.parseInt(m4.group(1));
            }
        }
        if (maHocKy != null && maHocKy.length() >= 8) {
            String yy = maHocKy.substring(4, 6);
            if (yy.matches("\\d{2}")) {
                return 2000 + Integer.parseInt(yy);
            }
        }
        return LocalDate.now().getYear();
    }

    /**
     * Computes student's academic year of study (1, 2, 3, 4+) for BR-20 warning thresholds.
     */
    public static int resolveYearOfStudy(String nienKhoa, String namHoc, String maHocKy) {
        int cohortYear = resolveCohortStartYear(nienKhoa);
        int acadYear = resolveAcademicStartYear(namHoc, maHocKy);
        return Math.max(1, acadYear - cohortYear + 1);
    }

    public static BigDecimal resolveGpaWarningThreshold(int yearOfStudy, String maHocKy) {
        boolean isHk1 = maHocKy != null && maHocKy.trim().toUpperCase(Locale.ROOT).startsWith("HK1_");
        return (yearOfStudy <= 1 && isHk1) ? GPA_Y1_S1_THRESHOLD : GPA_DEFAULT_THRESHOLD;
    }

    public static BigDecimal resolveCpaWarningThreshold(int yearOfStudy) {
        if (yearOfStudy <= 1) return CPA_Y1_THRESHOLD;
        if (yearOfStudy == 2) return CPA_Y2_THRESHOLD;
        if (yearOfStudy == 3) return CPA_Y3_THRESHOLD;
        return CPA_Y4_THRESHOLD;
    }

    public enum WarningOutcome {
        WARN,
        LIFT_WARNING,
        NONE
    }

    public static final class WarningEvaluation {
        public final WarningOutcome outcome;
        public final BigDecimal gpaThreshold;
        public final BigDecimal cpaThreshold;
        public final String reason;

        public WarningEvaluation(WarningOutcome outcome, BigDecimal gpaThreshold, BigDecimal cpaThreshold, String reason) {
            this.outcome = outcome;
            this.gpaThreshold = gpaThreshold;
            this.cpaThreshold = cpaThreshold;
            this.reason = reason;
        }
    }

    /**
     * BR-20 Academic Warning & Warning-Lift evaluator (Main semester only):
     * - Warn if GPA < 0.80 (Y1 HK1) / < 1.00 (others) OR CPA < 1.20/1.40/1.60/1.80 (Y1/Y2/Y3/Y4+).
     * - Lift warning back to 'Đang học' if currently 'Cảnh báo học vụ' AND GPA >= 2.00 AND CPA >= CPA threshold.
     */
    public static WarningEvaluation evaluateAcademicWarning(String currentStatus, BigDecimal semesterGpa,
                                                            BigDecimal cumulativeCpa, int yearOfStudy, String maHocKy) {
        BigDecimal gpa = semesterGpa == null ? ZERO_2 : semesterGpa;
        BigDecimal cpa = cumulativeCpa == null ? ZERO_2 : cumulativeCpa;
        BigDecimal gpaMin = resolveGpaWarningThreshold(yearOfStudy, maHocKy);
        BigDecimal cpaMin = resolveCpaWarningThreshold(yearOfStudy);

        boolean lowGpa = gpa.compareTo(gpaMin) < 0;
        boolean lowCpa = cpa.compareTo(cpaMin) < 0;
        if (lowGpa || lowCpa) {
            List<String> reasons = new ArrayList<>();
            if (lowGpa) reasons.add("GPA kỳ " + gpa + " < " + gpaMin);
            if (lowCpa) reasons.add("CPA " + cpa + " < " + cpaMin + " (Năm " + Math.min(yearOfStudy, 4) + ")");
            return new WarningEvaluation(WarningOutcome.WARN, gpaMin, cpaMin, String.join("; ", reasons));
        }

        if ("Cảnh báo học vụ".equals(currentStatus)
                && gpa.compareTo(GPA_LIFT_WARNING) >= 0
                && cpa.compareTo(cpaMin) >= 0) {
            return new WarningEvaluation(WarningOutcome.LIFT_WARNING, gpaMin, cpaMin,
                    "Đạt điều kiện gỡ cảnh báo (GPA " + gpa + " >= 2.00 và CPA " + cpa + " >= " + cpaMin + ").");
        }

        return new WarningEvaluation(WarningOutcome.NONE, gpaMin, cpaMin, "");
    }

    public static final class DismissalEvaluation {
        public final boolean dismissed;
        public final String reason;

        public DismissalEvaluation(boolean dismissed, String reason) {
            this.dismissed = dismissed;
            this.reason = reason;
        }
    }

    /**
     * BR-20 Dismissal evaluator (Main semester only — ANY of 3 conditions):
     * 1. Consecutive warning: CoCanhBaoKyTruoc == true AND warned again in current main semester.
     * 2. Cumulative warnings > 3 (already > 3, OR == 3 and newly warned this semester -> 4th warning).
     * 3. Exceeded max training duration (ThoiGianDaoTaoToiDa of Major).
     */
    public static DismissalEvaluation evaluateDismissal(boolean coCanhBaoKyTruoc, int soLanCanhBaoLuyKe,
                                                        boolean warnedThisSemester, String nienKhoa,
                                                        LocalDate semesterEndDate, BigDecimal thoiGianDaoTaoToiDa) {
        List<String> reasons = new ArrayList<>();

        if (coCanhBaoKyTruoc && warnedThisSemester) {
            reasons.add("Cảnh báo học vụ 02 học kỳ chính liên tiếp");
        }
        int projectedWarnings = soLanCanhBaoLuyKe + (warnedThisSemester ? 1 : 0);
        if (soLanCanhBaoLuyKe > 3 || projectedWarnings > 3) {
            reasons.add("Vượt quá 03 lần cảnh báo học vụ lũy kế (" + Math.max(soLanCanhBaoLuyKe, projectedWarnings) + " lần)");
        }
        if (nienKhoa != null && semesterEndDate != null && thoiGianDaoTaoToiDa != null
                && thoiGianDaoTaoToiDa.compareTo(BigDecimal.ZERO) > 0) {
            int startYear = resolveCohortStartYear(nienKhoa);
            LocalDate cohortEntry = LocalDate.of(startYear, 9, 1);
            long days = ChronoUnit.DAYS.between(cohortEntry, semesterEndDate);
            BigDecimal elapsedYears = BigDecimal.valueOf(Math.max(0, days))
                    .divide(new BigDecimal("365.25"), 2, RoundingMode.HALF_UP);
            if (elapsedYears.compareTo(thoiGianDaoTaoToiDa) > 0) {
                reasons.add("Vượt thời gian đào tạo tối đa (" + elapsedYears + " > " + thoiGianDaoTaoToiDa + " năm)");
            }
        }

        return new DismissalEvaluation(!reasons.isEmpty(), String.join("; ", reasons));
    }

    public static final class ScholarshipCourseRow {
        public final int soTinChi;
        public final BigDecimal diemHe4;
        public final boolean hocMoiLan1;
        public final boolean coCamThi;

        public ScholarshipCourseRow(int soTinChi, BigDecimal diemHe4, boolean hocMoiLan1, boolean coCamThi) {
            this.soTinChi = soTinChi;
            this.diemHe4 = diemHe4;
            this.hocMoiLan1 = hocMoiLan1;
            this.coCamThi = coCamThi;
        }
    }

    public static final class ScholarshipEvaluation {
        public final boolean eligible;
        public final String tier; // Xuất sắc | Giỏi | Khá | null
        public final int firstAttemptCredits;
        public final BigDecimal firstAttemptGpa;
        public final Integer drlScore;
        public final String reason;

        public ScholarshipEvaluation(boolean eligible, String tier, int firstAttemptCredits,
                                     BigDecimal firstAttemptGpa, Integer drlScore, String reason) {
            this.eligible = eligible;
            this.tier = tier;
            this.firstAttemptCredits = firstAttemptCredits;
            this.firstAttemptGpa = firstAttemptGpa;
            this.drlScore = drlScore;
            this.reason = reason;
        }
    }

    /**
     * BR-20 Scholarship evaluator (Main semester only):
     * - First-attempt ('Học mới') credits >= 15 TC
     * - Zero courses < C (DiemHe4 < 2.0) or banned (CoCamThi = 1)
     * - Zero discipline violation (DiemTruMuc2 == 0) and DRL locked at Level 3 (DiemCap3_CTSV != null)
     * - Tiers: Xuất sắc (GPA >= 3.60 & ĐRL >= 90), Giỏi (>= 3.20 & >= 80), Khá (>= 2.50 & >= 70).
     */
    public static ScholarshipEvaluation evaluateScholarship(String trangThaiHocVu,
                                                            Collection<ScholarshipCourseRow> semesterLockedCourses,
                                                            Integer diemCap3Ctsv, boolean drlLockedLevel3,
                                                            int diemTruMuc2) {
        if (!"Đang học".equals(trangThaiHocVu)) {
            return new ScholarshipEvaluation(false, null, 0, ZERO_2, diemCap3Ctsv,
                    "Trạng thái học vụ không phải Đang học (" + trangThaiHocVu + ").");
        }
        if (!drlLockedLevel3 || diemCap3Ctsv == null) {
            return new ScholarshipEvaluation(false, null, 0, ZERO_2, diemCap3Ctsv,
                    "Chưa có Điểm rèn luyện chốt Cấp 3.");
        }
        if (diemTruMuc2 > 0) {
            return new ScholarshipEvaluation(false, null, 0, ZERO_2, diemCap3Ctsv,
                    "Bị trừ điểm kỷ luật/nề nếp đầu kỳ (DiemTruMuc2 = " + diemTruMuc2 + ").");
        }

        int firstAttemptCredits = 0;
        BigDecimal weighted = BigDecimal.ZERO;
        if (semesterLockedCourses != null) {
            for (ScholarshipCourseRow row : semesterLockedCourses) {
                if (row == null || !row.hocMoiLan1) continue;
                if (row.coCamThi || row.diemHe4 == null || row.diemHe4.compareTo(MIN_SCHOLARSHIP_COURSE_GRADE_4) < 0) {
                    return new ScholarshipEvaluation(false, null, firstAttemptCredits, ZERO_2, diemCap3Ctsv,
                            "Có học phần lần 1 dưới điểm C (< 2.0) hoặc bị cấm thi.");
                }
                firstAttemptCredits += row.soTinChi;
                weighted = weighted.add(row.diemHe4.multiply(BigDecimal.valueOf(row.soTinChi)));
            }
        }
        if (firstAttemptCredits < 15) {
            return new ScholarshipEvaluation(false, null, firstAttemptCredits, ZERO_2, diemCap3Ctsv,
                    "Tổng tín chỉ học mới lần 1 chưa đạt tối thiểu 15 TC (" + firstAttemptCredits + " TC).");
        }

        BigDecimal gpa = ValidationUtil.roundCpaHalfUp2(
                weighted.divide(BigDecimal.valueOf(firstAttemptCredits), 6, RoundingMode.HALF_UP));

        if (gpa.compareTo(SCHOLARSHIP_EXCELLENT_GPA) >= 0 && diemCap3Ctsv >= 90) {
            return new ScholarshipEvaluation(true, "Xuất sắc", firstAttemptCredits, gpa, diemCap3Ctsv,
                    "Học bổng loại Xuất sắc (" + firstAttemptCredits + " TC lần 1, GPA " + gpa + ", ĐRL " + diemCap3Ctsv + ").");
        }
        if (gpa.compareTo(SCHOLARSHIP_GOOD_GPA) >= 0 && diemCap3Ctsv >= 80) {
            return new ScholarshipEvaluation(true, "Giỏi", firstAttemptCredits, gpa, diemCap3Ctsv,
                    "Học bổng loại Giỏi (" + firstAttemptCredits + " TC lần 1, GPA " + gpa + ", ĐRL " + diemCap3Ctsv + ").");
        }
        if (gpa.compareTo(SCHOLARSHIP_FAIR_GPA) >= 0 && diemCap3Ctsv >= 70) {
            return new ScholarshipEvaluation(true, "Khá", firstAttemptCredits, gpa, diemCap3Ctsv,
                    "Học bổng loại Khá (" + firstAttemptCredits + " TC lần 1, GPA " + gpa + ", ĐRL " + diemCap3Ctsv + ").");
        }
        return new ScholarshipEvaluation(false, null, firstAttemptCredits, gpa, diemCap3Ctsv,
                "Không đạt ngưỡng điểm GPA/ĐRL học bổng (GPA " + gpa + ", ĐRL " + diemCap3Ctsv + ").");
    }

    public static final class PreGraduationEvaluation {
        public final boolean eligible;
        public final int requiredCredits;
        public final int owedCredits;
        public final List<String> missingPrereqCourses;
        public final String reason;

        public PreGraduationEvaluation(boolean eligible, int requiredCredits, int owedCredits,
                                       List<String> missingPrereqCourses, String reason) {
            this.eligible = eligible;
            this.requiredCredits = requiredCredits;
            this.owedCredits = owedCredits;
            this.missingPrereqCourses = missingPrereqCourses;
            this.reason = reason;
        }
    }

    /**
     * BR-20 Dynamic Pre-Graduation evaluator (INDEPENDENT of Semester):
     * Reads thresholds dynamically from student's CHUONG_TRINH_KHUNG(MaCTK):
     * 1. TinChiTichLuy >= ceil(TyLeTinChiTienTN% * TongTinChiChuan) [exact integer check: TC*100 >= rate*total]
     * 2. Failed/owed credits <= SoTinChiNoToiDaTienTN
     * 3. CPA_ToanKhoa >= CPA_ToiThieuTienTN
     * 4. All prerequisite courses (CT_CHUONG_TRINH_KHUNG.CoTienQuyetKL = 1) passed (best DiemHe4 >= 1.0).
     */
    public static PreGraduationEvaluation evaluatePreGraduation(int tinChiTichLuy, BigDecimal cpaToanKhoa,
                                                                int tongTinChiChuan, int tyLeTinChiTienTN,
                                                                int soTinChiNoToiDaTienTN, BigDecimal cpaToiThieuTienTN,
                                                                int owedCredits, Collection<String> thesisPrereqCodes,
                                                                Map<String, BigDecimal> bestGradeByCourse) {
        BigDecimal cpa = cpaToanKhoa == null ? ZERO_2 : cpaToanKhoa;
        BigDecimal minCpa = cpaToiThieuTienTN == null ? new BigDecimal("2.00") : cpaToiThieuTienTN;
        int requiredCredits = (int) Math.ceil((tongTinChiChuan * (double) tyLeTinChiTienTN) / 100.0);

        List<String> missingPrereqs = new ArrayList<>();
        if (thesisPrereqCodes != null) {
            for (String code : thesisPrereqCodes) {
                BigDecimal best = bestGradeByCourse == null ? null : bestGradeByCourse.get(code);
                if (best == null || best.compareTo(PASS_GRADE_4) < 0) {
                    missingPrereqs.add(code);
                }
            }
        }

        List<String> failures = new ArrayList<>();
        boolean creditRatioOk = ((long) tinChiTichLuy * 100L) >= ((long) tyLeTinChiTienTN * (long) tongTinChiChuan);
        if (!creditRatioOk) {
            failures.add("Tín chỉ tích lũy " + tinChiTichLuy + "/" + requiredCredits + " (" + tyLeTinChiTienTN + "% CTK)");
        }
        if (owedCredits > soTinChiNoToiDaTienTN) {
            failures.add("Nợ " + owedCredits + " TC > tối đa " + soTinChiNoToiDaTienTN + " TC");
        }
        if (cpa.compareTo(minCpa) < 0) {
            failures.add("CPA " + cpa + " < " + minCpa);
        }
        if (!missingPrereqs.isEmpty()) {
            failures.add("Chưa đạt môn tiên quyết KL: " + String.join(", ", missingPrereqs));
        }

        boolean ok = failures.isEmpty();
        String reason = ok
                ? ("Đạt Tiền TN (" + tinChiTichLuy + "/" + tongTinChiChuan + " TC >= " + tyLeTinChiTienTN
                + "%, nợ " + owedCredits + "/" + soTinChiNoToiDaTienTN + " TC, CPA " + cpa + " >= " + minCpa + ").")
                : String.join("; ", failures);
        return new PreGraduationEvaluation(ok, requiredCredits, owedCredits, missingPrereqs, reason);
    }

    // ==================== BR-21: 4-Condition Dynamic Graduation Evaluation ====================

    public static final class CurriculumCourseSpec {
        public final String maMonHoc;
        public final String tenMonHoc;
        public final int soTinChi;
        public final boolean batBuoc;
        public final boolean tienQuyetKL;
        public final boolean monThayTheTN;

        public CurriculumCourseSpec(String maMonHoc, String tenMonHoc, int soTinChi,
                                    boolean batBuoc, boolean tienQuyetKL, boolean monThayTheTN) {
            this.maMonHoc = maMonHoc;
            this.tenMonHoc = tenMonHoc;
            this.soTinChi = soTinChi;
            this.batBuoc = batBuoc;
            this.tienQuyetKL = tienQuyetKL;
            this.monThayTheTN = monThayTheTN;
        }

        public boolean isThesisCourse() {
            String code = maMonHoc == null ? "" : maMonHoc.trim().toUpperCase(Locale.ROOT);
            String name = tenMonHoc == null ? "" : tenMonHoc.toLowerCase(Locale.ROOT);
            return code.endsWith("499") || name.contains("khóa luận") || name.contains("khoa luan");
        }
    }

    public static final class RequiredCertificateSpec {
        public final String maLoaiCC;
        public final String tenChungChi;
        public final String loaiCapPhat;
        public final String dieuKienDat;

        public RequiredCertificateSpec(String maLoaiCC, String tenChungChi, String loaiCapPhat, String dieuKienDat) {
            this.maLoaiCC = maLoaiCC;
            this.tenChungChi = tenChungChi;
            this.loaiCapPhat = loaiCapPhat;
            this.dieuKienDat = dieuKienDat;
        }
    }

    public static final class StudentCertificateRecord {
        public final String maLoaiCC;
        public final String soHieuChungChi;
        public final String ketQuaDiemSo;
        public final String trangThaiCC;

        public StudentCertificateRecord(String maLoaiCC, String soHieuChungChi, String ketQuaDiemSo, String trangThaiCC) {
            this.maLoaiCC = maLoaiCC;
            this.soHieuChungChi = soHieuChungChi;
            this.ketQuaDiemSo = ketQuaDiemSo;
            this.trangThaiCC = trangThaiCC;
        }

        public boolean isSatisfied() {
            return "Hợp lệ".equals(trangThaiCC) || "Đã cấp phát".equals(trangThaiCC);
        }
    }

    public static final class Graduation4ConditionResult {
        public final boolean dk1TinChi;
        public final boolean dk2MonBatBuocCpa;
        public final boolean dk3Ctxh;
        public final boolean dk4ChungChi;
        public final boolean eligibleAll4;
        public final int soMonBatBuocNo;
        public final List<String> missingMandatoryCourses;
        public final List<Map<String, Object>> certDetails;
        public final String nguongApDungJson;
        public final String ketQuaXet;
        public final String xepLoaiTN;
        public final String lyDoChuaDat;

        public Graduation4ConditionResult(boolean dk1TinChi, boolean dk2MonBatBuocCpa, boolean dk3Ctxh,
                                          boolean dk4ChungChi, int soMonBatBuocNo, List<String> missingMandatoryCourses,
                                          List<Map<String, Object>> certDetails, String nguongApDungJson,
                                          String ketQuaXet, String xepLoaiTN, String lyDoChuaDat) {
            this.dk1TinChi = dk1TinChi;
            this.dk2MonBatBuocCpa = dk2MonBatBuocCpa;
            this.dk3Ctxh = dk3Ctxh;
            this.dk4ChungChi = dk4ChungChi;
            this.eligibleAll4 = dk1TinChi && dk2MonBatBuocCpa && dk3Ctxh && dk4ChungChi;
            this.soMonBatBuocNo = soMonBatBuocNo;
            this.missingMandatoryCourses = missingMandatoryCourses;
            this.certDetails = certDetails;
            this.nguongApDungJson = nguongApDungJson;
            this.ketQuaXet = ketQuaXet;
            this.xepLoaiTN = xepLoaiTN;
            this.lyDoChuaDat = lyDoChuaDat;
        }
    }

    /**
     * BR-21 / AC-21 Dynamic 4-Condition Graduation Evaluator:
     * Reads all thresholds dynamically from CHUONG_TRINH_KHUNG(MaCTK) & DANH_MUC_CHUNG_CHI(MaNganh, NienKhoaApDung).
     * Missing even 1 of the 4 conditions strictly yields 'Chưa đủ điều kiện' with clear LyDoChuaDat.
     */
    public static Graduation4ConditionResult evaluateGraduation4Conditions(
            String maCTK, String maNganh, String nienKhoaApDung,
            int tinChiTichLuy, int tongTinChiChuan,
            BigDecimal cpaToanKhoa, BigDecimal cpaToiThieuTN,
            BigDecimal tongNgayCTXH, BigDecimal soNgayCTXHToiThieu,
            Collection<CurriculumCourseSpec> ctkCourses,
            Map<String, BigDecimal> bestCourseGradeByCode,
            boolean hasPassedLockedThesis,
            Collection<RequiredCertificateSpec> requiredCerts,
            Collection<StudentCertificateRecord> studentCerts) {

        BigDecimal cpa = cpaToanKhoa == null ? ZERO_2 : cpaToanKhoa;
        BigDecimal minCpa = cpaToiThieuTN == null ? new BigDecimal("2.00") : cpaToiThieuTN;
        BigDecimal ctxh = tongNgayCTXH == null ? BigDecimal.ZERO : tongNgayCTXH;
        BigDecimal minCtxh = soNgayCTXHToiThieu == null ? new BigDecimal("10.0") : soNgayCTXHToiThieu;

        // DK1: Credits >= CHUONG_TRINH_KHUNG.TongTinChiChuan
        boolean dk1 = tinChiTichLuy >= tongTinChiChuan;

        // DK2: 100% Mandatory courses passed (including locked Thesis or all CoMonThayTheTN=1 replacements) AND CPA >= CPA_ToiThieuTN
        List<CurriculumCourseSpec> replacementCourses = new ArrayList<>();
        if (ctkCourses != null) {
            for (CurriculumCourseSpec c : ctkCourses) {
                if (c.monThayTheTN) replacementCourses.add(c);
            }
        }
        boolean allReplacementsPassed = !replacementCourses.isEmpty();
        for (CurriculumCourseSpec rep : replacementCourses) {
            BigDecimal g = bestCourseGradeByCode == null ? null : bestCourseGradeByCode.get(rep.maMonHoc);
            if (g == null || g.compareTo(PASS_GRADE_4) < 0) {
                allReplacementsPassed = false;
                break;
            }
        }

        List<String> missingMandatory = new ArrayList<>();
        if (ctkCourses != null) {
            for (CurriculumCourseSpec c : ctkCourses) {
                if (!c.batBuoc) continue;
                BigDecimal g = bestCourseGradeByCode == null ? null : bestCourseGradeByCode.get(c.maMonHoc);
                boolean passedCourse = g != null && g.compareTo(PASS_GRADE_4) >= 0;
                if (c.isThesisCourse()) {
                    if (!hasPassedLockedThesis && !passedCourse && !allReplacementsPassed) {
                        missingMandatory.add(c.maMonHoc);
                    }
                } else if (!passedCourse) {
                    missingMandatory.add(c.maMonHoc);
                }
            }
        }
        boolean dk2 = missingMandatory.isEmpty() && cpa.compareTo(minCpa) >= 0;

        // DK3: TongNgayCTXH >= CHUONG_TRINH_KHUNG.SoNgayCTXH_ToiThieu
        boolean dk3 = ctxh.compareTo(minCtxh) >= 0;

        // DK4: 100% required certificates for (MaNganh, NienKhoaApDung) in {'Hợp lệ', 'Đã cấp phát'}
        Map<String, StudentCertificateRecord> bestCertByType = new LinkedHashMap<>();
        if (studentCerts != null) {
            for (StudentCertificateRecord sc : studentCerts) {
                if (sc == null || sc.maLoaiCC == null) continue;
                StudentCertificateRecord prev = bestCertByType.get(sc.maLoaiCC);
                if (prev == null || (!prev.isSatisfied() && sc.isSatisfied())) {
                    bestCertByType.put(sc.maLoaiCC, sc);
                }
            }
        }

        List<Map<String, Object>> certDetails = new ArrayList<>();
        List<String> missingCertDescriptions = new ArrayList<>();
        boolean dk4 = true;
        if (requiredCerts != null) {
            for (RequiredCertificateSpec req : requiredCerts) {
                StudentCertificateRecord found = bestCertByType.get(req.maLoaiCC);
                boolean satisfied = found != null && found.isSatisfied();
                String statusLabel = found != null ? found.trangThaiCC : "Chưa nộp";
                if (!satisfied) {
                    dk4 = false;
                    missingCertDescriptions.add(req.tenChungChi + " đang " + statusLabel);
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("maLoaiCC", req.maLoaiCC);
                item.put("ten", req.tenChungChi);
                item.put("tenChungChi", req.tenChungChi);
                item.put("loaiCapPhat", req.loaiCapPhat);
                item.put("dieuKienDat", req.dieuKienDat);
                item.put("trangThai", statusLabel);
                item.put("ketQua", found != null ? found.ketQuaDiemSo : "—");
                item.put("soHieu", found != null ? found.soHieuChungChi : "—");
                item.put("dat", satisfied);
                certDetails.add(item);
            }
        }

        // Snapshot dynamic thresholds JSON (NguongApDungJSON)
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("maCTK", maCTK);
        snapshot.put("maNganh", maNganh);
        snapshot.put("nienKhoa", nienKhoaApDung);
        snapshot.put("tongTC", tongTinChiChuan);
        snapshot.put("cpaMin", minCpa);
        snapshot.put("ctxhMin", minCtxh);
        snapshot.put("soChungChiBatBuoc", requiredCerts == null ? 0 : requiredCerts.size());
        String snapshotJson = JsonUtil.toJson(snapshot);

        // Compile failure reasons if any
        List<String> reasons = new ArrayList<>();
        if (!dk1) {
            reasons.add("Thiếu " + (tongTinChiChuan - tinChiTichLuy) + " tín chỉ (" + tinChiTichLuy + "/" + tongTinChiChuan + " TC)");
        }
        if (!dk2) {
            if (!missingMandatory.isEmpty()) {
                reasons.add("Chưa hoàn thành " + missingMandatory.size() + " môn bắt buộc/KL (" + String.join(", ", missingMandatory) + ")");
            }
            if (cpa.compareTo(minCpa) < 0) {
                reasons.add("CPA " + cpa + " < " + minCpa);
            }
        }
        if (!dk3) {
            reasons.add("CTXH " + ctxh + " < " + minCtxh + " ngày");
        }
        if (!dk4) {
            reasons.add("Chứng chỉ: " + String.join("; ", missingCertDescriptions));
        }

        boolean all4 = dk1 && dk2 && dk3 && dk4;
        String ketQua = all4 ? "Đủ điều kiện" : "Chưa đủ điều kiện";
        String xepLoai = all4 ? classifyGraduationRank(cpa) : null;
        String lyDo = all4 ? null : String.join(". ", reasons) + ".";

        return new Graduation4ConditionResult(
                dk1, dk2, dk3, dk4, missingMandatory.size(), missingMandatory,
                certDetails, snapshotJson, ketQua, xepLoai, lyDo
        );
    }

    public static String classifyGraduationRank(BigDecimal cpa) {
        if (cpa == null) return "Trung bình";
        if (cpa.compareTo(new BigDecimal("3.60")) >= 0) return "Xuất sắc";
        if (cpa.compareTo(new BigDecimal("3.20")) >= 0) return "Giỏi";
        if (cpa.compareTo(new BigDecimal("2.50")) >= 0) return "Khá";
        return "Trung bình";
    }

    // ==================== UC-42: Deterministic Composite-PK Int ID for DANG_KY_KHOA_LUAN ====================

    /**
     * Generates a stable positive 31-bit integer ID from composite PK (MaKhoaLuan, MaSV)
     * so Portal 1 (JS) & Portal 2 (C# int Id) can address /theses/registrations/{id}/* deterministically
     * across JVM restarts without altering the 37-table DDL schema.
     */
    public static int computeThesisRegIntId(int maKhoaLuan, String maSV) {
        String key = maKhoaLuan + "|" + (maSV == null ? "" : maSV.trim().toUpperCase(Locale.ROOT));
        CRC32 crc = new CRC32();
        crc.update(key.getBytes(StandardCharsets.UTF_8));
        int id = (int) (crc.getValue() & 0x7FFFFFFFL);
        return id == 0 ? 1 : id;
    }

    // ==================== EXEC-01: Dashboard BI Role-Based Widget Scope ====================

    public static final class BiWidgetScope {
        public final boolean showAcademicBlock;
        public final boolean showFinanceBlock;
        public final boolean showCtsvBlock;
        public final boolean executiveBgh;
        public final String scopeMask;

        public BiWidgetScope(boolean showAcademicBlock, boolean showFinanceBlock,
                             boolean showCtsvBlock, boolean executiveBgh) {
            this.showAcademicBlock = showAcademicBlock;
            this.showFinanceBlock = showFinanceBlock;
            this.showCtsvBlock = showCtsvBlock;
            this.executiveBgh = executiveBgh;
            this.scopeMask = (showAcademicBlock ? "A" : "-")
                    + (showFinanceBlock ? "F" : "-")
                    + (showCtsvBlock ? "C" : "-")
                    + (executiveBgh ? "E" : "-");
        }
    }

    /**
     * EXEC-01 / FRS Table 8.7: Determines visible BI widget blocks from user roles (supports multi-role union):
     * - ROLE_BANGIAMHIEU: all 3 blocks + executive BGH approvals/audit
     * - ROLE_DAOTAO_TRUONG / ROLE_DAOTAO_CV: Academic / Grades / Graduation block
     * - ROLE_KETOAN: Finance / Confirmed VietQR block
     * - ROLE_CTSV: DRL / CTXH / BHYT block
     */
    public static BiWidgetScope resolveDashboardWidgetScope(Set<String> roles) {
        if (roles == null || roles.isEmpty()) {
            return new BiWidgetScope(false, false, false, false);
        }
        boolean isBgh = roles.contains("ROLE_BANGIAMHIEU");
        if (isBgh) {
            return new BiWidgetScope(true, true, true, true);
        }
        boolean academic = roles.contains("ROLE_DAOTAO_TRUONG") || roles.contains("ROLE_DAOTAO_CV");
        boolean finance = roles.contains("ROLE_KETOAN");
        boolean ctsv = roles.contains("ROLE_CTSV");
        // Fallback for custom RBAC role granted DASHBOARD_BI_VIEW explicitly
        if (!academic && !finance && !ctsv) {
            academic = true;
        }
        return new BiWidgetScope(academic, finance, ctsv, false);
    }

    // ==================== Private POI Helpers ====================

    private static CellStyle createBoldStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        Font font = wb.createFont();
        font.setBold(true);
        style.setFont(font);
        return style;
    }

    private static String strVal(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static int intOrZero(Object o) {
        if (o instanceof Number) return ((Number) o).intValue();
        try {
            return o == null ? 0 : Integer.parseInt(String.valueOf(o).trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static void setOptionalIntCell(Cell cell, Object val) {
        if (val instanceof Number) {
            cell.setCellValue(((Number) val).intValue());
        } else if (val != null && !String.valueOf(val).isBlank()) {
            try {
                cell.setCellValue(Integer.parseInt(String.valueOf(val).trim()));
            } catch (NumberFormatException ex) {
                cell.setCellValue(String.valueOf(val));
            }
        } else {
            cell.setCellValue("");
        }
    }
}
