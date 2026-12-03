package vn.edu.stu.portal.common;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure domain calculation & security guard utility for Module 6 (UC-31..UC-37 | BR-12..16):
 * - Attendance conversion FLOOR(SoLanTre / 2) and TyLeVang > 20.0% exam-ban evaluation (BR-12).
 * - Weighted 10-scale score & BR-14 HALF_UP 1-decimal rounding (4.95->5.0, 4.84->4.8, 4.80->4.8, 4.90->4.9).
 * - Fixed 5-level grade conversion A/B/C/D/F (VAL-06, strictly no '+').
 * - Semester GPA (actual term attempts) vs Cumulative CPA & Earned Credits (MAX per MaMonHoc).
 * - Strictly anonymous 5-column Blind Grading DTO & BM-EXAM-02 Excel exporter (BR-13).
 * - BM-EXAM-01 Exam Room List Excel exporter (highlighting CoCamKetHocPhi vs CoCamThi).
 * - Segregation of Duties guard (BR-02/08/15 -> 403 ERR-RBAC-002).
 */
public final class GradeCalculationUtil {

    public static final BigDecimal BAN_ABSENCE_THRESHOLD_PCT = new BigDecimal("20.00");

    private GradeCalculationUtil() {
    }

    // ==================== BR-12: Attendance (02 Late = 01 Unexcused Absence) ====================

    public static final class AttendanceMetrics {
        private final int soLanTre;
        private final int soBuoiVangQuyDoi;
        private final int tietVangKPTrucTiep;
        private final int tongTietVangKP;
        private final int tongSoTietMon;
        private final BigDecimal tyLeVang;
        private final boolean vuotNguongCamThi;

        public AttendanceMetrics(int soLanTre, int soBuoiVangQuyDoi, int tietVangKPTrucTiep,
                                 int tongTietVangKP, int tongSoTietMon, BigDecimal tyLeVang, boolean vuotNguongCamThi) {
            this.soLanTre = soLanTre;
            this.soBuoiVangQuyDoi = soBuoiVangQuyDoi;
            this.tietVangKPTrucTiep = tietVangKPTrucTiep;
            this.tongTietVangKP = tongTietVangKP;
            this.tongSoTietMon = tongSoTietMon;
            this.tyLeVang = tyLeVang;
            this.vuotNguongCamThi = vuotNguongCamThi;
        }

        public int getSoLanTre() { return soLanTre; }
        public int getSoBuoiVangQuyDoi() { return soBuoiVangQuyDoi; }
        public int getTietVangKPTrucTiep() { return tietVangKPTrucTiep; }
        public int getTongTietVangKP() { return tongTietVangKP; }
        public int getTongSoTietMon() { return tongSoTietMon; }
        public BigDecimal getTyLeVang() { return tyLeVang; }
        public boolean isVuotNguongCamThi() { return vuotNguongCamThi; }
    }

    public static AttendanceMetrics calculateAttendance(int soLanTre, int tietVangKPTrucTiep,
                                                        int soTiet1BuoiChuan, int tongSoTietMon) {
        int late = Math.max(0, soLanTre);
        int directAbsent = Math.max(0, tietVangKPTrucTiep);
        int sessionPeriods = Math.max(1, soTiet1BuoiChuan);
        int totalPeriods = Math.max(1, tongSoTietMon);

        // BR-12: FLOOR(SoLanTre / 2) converted unexcused sessions (1 odd late does not count)
        int convertedSessions = late / 2;
        int totalAbsentPeriods = directAbsent + (convertedSessions * sessionPeriods);

        BigDecimal pct = BigDecimal.valueOf(totalAbsentPeriods)
                .multiply(new BigDecimal("100"))
                .divide(BigDecimal.valueOf(totalPeriods), 2, RoundingMode.HALF_UP);
        if (pct.compareTo(new BigDecimal("100.00")) > 0) {
            pct = new BigDecimal("100.00");
        }
        boolean banned = pct.compareTo(BAN_ABSENCE_THRESHOLD_PCT) > 0;
        return new AttendanceMetrics(late, convertedSessions, directAbsent, totalAbsentPeriods, totalPeriods, pct, banned);
    }

    // ==================== BR-14 / VAL-05 / VAL-06: Weighted Score, HALF_UP Rounding & 5-Level Scale ====================

    public static final class GradeWeights {
        private final int qt;
        private final int gk;
        private final int ck;

        public GradeWeights(int qt, int gk, int ck) {
            if (!ValidationUtil.isValidWeightSum(qt, gk, ck)) {
                throw AppException.of(ErrorCodes.ERR_PLAN_004);
            }
            this.qt = qt;
            this.gk = gk;
            this.ck = ck;
        }

        public int getQt() { return qt; }
        public int getGk() { return gk; }
        public int getCk() { return ck; }
    }

    public static GradeWeights parseWeights(String tyTrongQtGkCk) {
        if (tyTrongQtGkCk == null || tyTrongQtGkCk.isBlank()) {
            return new GradeWeights(20, 30, 50);
        }
        String[] parts = tyTrongQtGkCk.trim().split("[-/|:]");
        if (parts.length != 3) {
            throw AppException.of(ErrorCodes.ERR_PLAN_004, "Chuỗi tỷ trọng điểm không hợp lệ: " + tyTrongQtGkCk);
        }
        try {
            return new GradeWeights(
                    Integer.parseInt(parts[0].trim()),
                    Integer.parseInt(parts[1].trim()),
                    Integer.parseInt(parts[2].trim())
            );
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_PLAN_004, "Tỷ trọng điểm phải là 3 số nguyên có tổng bằng 100%.");
        }
    }

    public static final class FinalGradeResult {
        private final BigDecimal diemTKHe10;
        private final String diemChu;
        private final BigDecimal diemHe4;
        private final boolean passed;

        public FinalGradeResult(BigDecimal diemTKHe10, String diemChu, BigDecimal diemHe4, boolean passed) {
            this.diemTKHe10 = diemTKHe10;
            this.diemChu = diemChu;
            this.diemHe4 = diemHe4;
            this.passed = passed;
        }

        public BigDecimal getDiemTKHe10() { return diemTKHe10; }
        public String getDiemChu() { return diemChu; }
        public BigDecimal getDiemHe4() { return diemHe4; }
        public boolean isPassed() { return passed; }
    }

    /**
     * Computes exact weighted score using BigDecimal and applies BR-14 HALF_UP 1-decimal rounding
     * + fixed 5-level conversion (A/B/C/D/F). Forced 0.0 / F when camThi or vangThi is true.
     */
    public static FinalGradeResult computeFinalGrade(BigDecimal diemQT, BigDecimal diemGK, BigDecimal diemCK,
                                                     GradeWeights weights, boolean camThi, boolean vangThi) {
        if (camThi || vangThi) {
            return new FinalGradeResult(new BigDecimal("0.0"), "F", new BigDecimal("0.0"), false);
        }
        BigDecimal q = diemQT == null ? BigDecimal.ZERO : diemQT;
        BigDecimal g = diemGK == null ? BigDecimal.ZERO : diemGK;
        BigDecimal c = diemCK == null ? BigDecimal.ZERO : diemCK;

        BigDecimal numerator = q.multiply(BigDecimal.valueOf(weights.getQt()))
                .add(g.multiply(BigDecimal.valueOf(weights.getGk())))
                .add(c.multiply(BigDecimal.valueOf(weights.getCk())));
        BigDecimal raw = numerator.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
        BigDecimal rounded = roundHalfUp1(raw);
        ValidationUtil.GradeConversion conv = convertFiveLevelGrade(rounded, false, false);
        return new FinalGradeResult(rounded, conv.getDiemChu(), conv.getDiemHe4(), conv.isPassed());
    }

    /**
     * BR-14 / VAL-05: 4.95 -> 5.0, 4.84 -> 4.8, 4.80 -> 4.8, 4.90 -> 4.9.
     */
    public static BigDecimal roundHalfUp1(BigDecimal raw) {
        return ValidationUtil.roundGradeHalfUp1(raw);
    }

    /**
     * VAL-06: Fixed 5 levels A (4.0), B (3.0), C (2.0), D (1.0), F (0.0); never '+'.
     */
    public static ValidationUtil.GradeConversion convertFiveLevelGrade(BigDecimal score10, boolean camThi, boolean vangThi) {
        return ValidationUtil.convertGradeScale(score10, camThi, vangThi);
    }

    // ==================== BR-14: Semester GPA vs Cumulative CPA (MAX per MaMonHoc) ====================

    public static final class CourseAttempt {
        private final String maMonHoc;
        private final int soTinChi;
        private final BigDecimal diemHe4;

        public CourseAttempt(String maMonHoc, int soTinChi, BigDecimal diemHe4) {
            this.maMonHoc = maMonHoc;
            this.soTinChi = soTinChi;
            this.diemHe4 = diemHe4;
        }

        public String getMaMonHoc() { return maMonHoc; }
        public int getSoTinChi() { return soTinChi; }
        public BigDecimal getDiemHe4() { return diemHe4; }
    }

    public static final class CpaSummary {
        private final int tinChiTichLuy;
        private final int tongTinChiTinhCPA;
        private final BigDecimal cpaToanKhoa;

        public CpaSummary(int tinChiTichLuy, int tongTinChiTinhCPA, BigDecimal cpaToanKhoa) {
            this.tinChiTichLuy = tinChiTichLuy;
            this.tongTinChiTinhCPA = tongTinChiTinhCPA;
            this.cpaToanKhoa = cpaToanKhoa;
        }

        public int getTinChiTichLuy() { return tinChiTichLuy; }
        public int getTongTinChiTinhCPA() { return tongTinChiTinhCPA; }
        public BigDecimal getCpaToanKhoa() { return cpaToanKhoa; }
    }

    /**
     * Computes actual semester GPA across all locked attempts within a single semester.
     */
    public static BigDecimal computeSemesterGpa(Collection<CourseAttempt> semesterAttempts) {
        if (semesterAttempts == null || semesterAttempts.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        int totalCredits = 0;
        BigDecimal weighted = BigDecimal.ZERO;
        for (CourseAttempt a : semesterAttempts) {
            if (a == null || a.getDiemHe4() == null || a.getSoTinChi() <= 0) continue;
            totalCredits += a.getSoTinChi();
            weighted = weighted.add(a.getDiemHe4().multiply(BigDecimal.valueOf(a.getSoTinChi())));
        }
        if (totalCredits == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return ValidationUtil.roundCpaHalfUp2(weighted.divide(BigDecimal.valueOf(totalCredits), 6, RoundingMode.HALF_UP));
    }

    /**
     * Computes cumulative CPA & earned credits taking strictly the MAX(DiemHe4) per MaMonHoc
     * (retaken/improved courses are never double-counted in TinChiTichLuy).
     */
    public static CpaSummary computeCumulativeCpaAndCredits(Collection<CourseAttempt> allLockedAttempts) {
        if (allLockedAttempts == null || allLockedAttempts.isEmpty()) {
            return new CpaSummary(0, 0, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        }
        Map<String, CourseAttempt> bestByCourse = new LinkedHashMap<>();
        for (CourseAttempt a : allLockedAttempts) {
            if (a == null || a.getMaMonHoc() == null || a.getDiemHe4() == null || a.getSoTinChi() <= 0) continue;
            CourseAttempt prev = bestByCourse.get(a.getMaMonHoc());
            if (prev == null || a.getDiemHe4().compareTo(prev.getDiemHe4()) > 0) {
                bestByCourse.put(a.getMaMonHoc(), a);
            }
        }
        int earnedCredits = 0;
        int totalAttemptedCredits = 0;
        BigDecimal weighted = BigDecimal.ZERO;
        for (CourseAttempt best : bestByCourse.values()) {
            totalAttemptedCredits += best.getSoTinChi();
            weighted = weighted.add(best.getDiemHe4().multiply(BigDecimal.valueOf(best.getSoTinChi())));
            if (best.getDiemHe4().compareTo(BigDecimal.ONE) >= 0) {
                earnedCredits += best.getSoTinChi();
            }
        }
        BigDecimal cpa = totalAttemptedCredits > 0
                ? ValidationUtil.roundCpaHalfUp2(weighted.divide(BigDecimal.valueOf(totalAttemptedCredits), 6, RoundingMode.HALF_UP))
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return new CpaSummary(earnedCredits, totalAttemptedCredits, cpa);
    }

    // ==================== BR-13: Strictly Anonymous 5-Column Blind Grading DTO & BM-EXAM-02 ====================

    /**
     * Strictly typed anonymous DTO for API-084 (BR-13 / AC-13).
     * Structurally contains ONLY the 5 permitted blind-grading columns (stt, maTuiBaiThi, soPhachAnDanh,
     * diemThiPhach/vangThi, ghiChuBaiThi). Student identifiers (MaSV, HoTen, MaLopHC, SoBaoDanh) do not exist here.
     */
    public static final class BlindGradeRowDto {
        private final int stt;
        private final String maTuiBaiThi;
        private final String soPhachAnDanh;
        private final BigDecimal diemThiPhach;
        private final boolean vangThi;
        private final String ghiChuBaiThi;

        public BlindGradeRowDto(int stt, String maTuiBaiThi, String soPhachAnDanh,
                                BigDecimal diemThiPhach, boolean vangThi, String ghiChuBaiThi) {
            this.stt = stt;
            this.maTuiBaiThi = maTuiBaiThi;
            this.soPhachAnDanh = soPhachAnDanh;
            this.diemThiPhach = diemThiPhach;
            this.vangThi = vangThi;
            this.ghiChuBaiThi = ghiChuBaiThi == null ? "" : ghiChuBaiThi;
        }

        public int getStt() { return stt; }
        public String getMaTuiBaiThi() { return maTuiBaiThi; }
        public String getSoPhachAnDanh() { return soPhachAnDanh; }
        public BigDecimal getDiemThiPhach() { return diemThiPhach; }
        public boolean isVangThi() { return vangThi; }
        public String getGhiChuBaiThi() { return ghiChuBaiThi; }
    }

    /**
     * Exports BM-EXAM-02 (.xlsx) with EXACTLY 5 anonymous columns (BR-13):
     * [STT | MaTuiBaiThi | SoPhachAnDanh | DiemThiPhach / VangThi | GhiChuBaiThi].
     * Strictly zero MaSV, HoTen, MaLopHC, or SoBaoDanh columns.
     */
    public static byte[] buildBmExam02Xlsx(String maTuiBaiThi, List<BlindGradeRowDto> rows) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("BM-EXAM-02");
            CellStyle headerStyle = createBoldStyle(wb);

            String[] headers = {"STT", "MaTuiBaiThi", "SoPhachAnDanh", "DiemThiPhach / VangThi", "GhiChuBaiThi"};
            Row headerRow = sheet.createRow(0);
            for (int c = 0; c < headers.length; c++) {
                Cell cell = headerRow.createCell(c);
                cell.setCellValue(headers[c]);
                cell.setCellStyle(headerStyle);
            }

            int rIdx = 1;
            if (rows != null) {
                for (BlindGradeRowDto item : rows) {
                    Row r = sheet.createRow(rIdx++);
                    r.createCell(0).setCellValue(item.getStt());
                    r.createCell(1).setCellValue(item.getMaTuiBaiThi() != null ? item.getMaTuiBaiThi() : maTuiBaiThi);
                    r.createCell(2).setCellValue(item.getSoPhachAnDanh());
                    if (item.isVangThi()) {
                        r.createCell(3).setCellValue("Vắng thi");
                    } else if (item.getDiemThiPhach() != null) {
                        r.createCell(3).setCellValue(item.getDiemThiPhach().doubleValue());
                    } else {
                        r.createCell(3).setCellValue("");
                    }
                    r.createCell(4).setCellValue(item.getGhiChuBaiThi());
                }
            }

            int[] widths = {2400, 6000, 6000, 6500, 9000};
            for (int i = 0; i < widths.length; i++) {
                sheet.setColumnWidth(i, widths[i]);
            }
            wb.write(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new AppException(500, "ERR-SYS-500", "Lỗi xuất tệp Excel chấm phách ẩn danh BM-EXAM-02.");
        }
    }

    /**
     * Exports BM-EXAM-01 (.xlsx) Exam Room Attendance List highlighting CoCamKetHocPhi (BR-23) & CoCamThi (BR-12).
     */
    public static byte[] buildBmExam01Xlsx(Map<String, Object> bagInfo, List<Map<String, Object>> students) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("BM-EXAM-01");
            CellStyle headerStyle = createBoldStyle(wb);

            String[] headers = {
                    "STT", "Số báo danh", "MSSV", "Họ và tên", "Lớp HC", "Mã túi",
                    "Phòng thi", "Ngày thi", "Ca thi", "CBCT 1", "CBCT 2",
                    "Tỷ lệ vắng (%)", "Điều kiện dự thi", "Ghi chú tài chính"
            };
            Row headerRow = sheet.createRow(0);
            for (int c = 0; c < headers.length; c++) {
                Cell cell = headerRow.createCell(c);
                cell.setCellValue(headers[c]);
                cell.setCellStyle(headerStyle);
            }

            String maTui = strVal(bagInfo.get("maTuiBaiThi"));
            String phong = strVal(bagInfo.get("maPhongThi"));
            String ngayThi = strVal(bagInfo.get("ngayThi"));
            String caThi = strVal(bagInfo.get("caThi"));
            String cb1 = strVal(bagInfo.get("canBoCoiThi1"));
            String cb2 = strVal(bagInfo.get("canBoCoiThi2"));

            int rIdx = 1;
            if (students != null) {
                for (Map<String, Object> st : students) {
                    boolean camThi = Boolean.TRUE.equals(st.get("coCamThi"));
                    boolean camKet = Boolean.TRUE.equals(st.get("coCamKetHocPhi"));
                    Row r = sheet.createRow(rIdx);
                    r.createCell(0).setCellValue(rIdx);
                    r.createCell(1).setCellValue(camThi ? "—" : strVal(st.get("soBaoDanh")));
                    r.createCell(2).setCellValue(strVal(st.get("maSV")));
                    r.createCell(3).setCellValue(strVal(st.get("hoTen")));
                    r.createCell(4).setCellValue(strVal(st.get("maLopHC")));
                    r.createCell(5).setCellValue(maTui);
                    r.createCell(6).setCellValue(phong);
                    r.createCell(7).setCellValue(ngayThi);
                    r.createCell(8).setCellValue(caThi);
                    r.createCell(9).setCellValue(cb1);
                    r.createCell(10).setCellValue(cb2);
                    r.createCell(11).setCellValue(strVal(st.get("tyLeVang")));
                    r.createCell(12).setCellValue(camThi ? "CẤM THI (Vắng > 20%)"
                            : (camKet ? "Đủ điều kiện (Kèm bản cam kết HP)" : "Đủ điều kiện dự thi"));
                    Cell finNoteCell = r.createCell(13);
                    if (camThi) {
                        finNoteCell.setCellValue("Không được vào phòng thi");
                    } else if (camKet) {
                        finNoteCell.setCellValue("CẦN LÀM BẢN CAM KẾT HỌC PHÍ");
                        finNoteCell.setCellStyle(headerStyle);
                    } else {
                        finNoteCell.setCellValue("Đã hoàn tất học phí");
                    }
                    rIdx++;
                }
            }

            for (int i = 0; i < headers.length; i++) {
                sheet.setColumnWidth(i, (i == 3 || i == 12 || i == 13) ? 8500 : 4200);
            }
            wb.write(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new AppException(500, "ERR-SYS-500", "Lỗi xuất danh sách phòng thi BM-EXAM-01.xlsx.");
        }
    }

    // ==================== BR-02 / BR-08 / BR-15: Segregation of Duties Guard ====================

    /**
     * Strictly enforces Segregation of Duties (SoD): creator cannot approve their own proposal.
     * Throws 403 ERR-RBAC-002 on violation (AC-03, AC-08, AC-15).
     */
    public static void assertNotSelfApproval(String approverAccount, String creatorAccount) {
        if (approverAccount != null && creatorAccount != null
                && !approverAccount.isBlank() && !creatorAccount.isBlank()
                && approverAccount.trim().equalsIgnoreCase(creatorAccount.trim())) {
            throw AppException.of(ErrorCodes.ERR_RBAC_002);
        }
    }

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
}
