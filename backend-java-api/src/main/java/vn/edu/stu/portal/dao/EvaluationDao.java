package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.common.DrlAndEvaluationUtil;
import vn.edu.stu.portal.common.GradeCalculationUtil;
import vn.edu.stu.portal.config.TimeUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Set-based / Bulk-loading JDBC DAO for Automated Academic Evaluations (UC-41 | API-099 | BR-20, NFR-05).
 * Designed with zero N+1 queries so batch evaluation of 5,000 students finishes well under 60 seconds.
 */
public class EvaluationDao {

    private static volatile EvaluationDao instance;

    public static EvaluationDao getInstance() {
        if (instance == null) {
            synchronized (EvaluationDao.class) {
                if (instance == null) {
                    instance = new EvaluationDao();
                }
            }
        }
        return instance;
    }

    public static final class SemesterInfo {
        public String maHocKy;
        public String namHoc;
        public String loaiKy;
        public LocalDate ngayBatDau;
        public LocalDate ngayKetThuc;
    }

    public static final class StudentEvalProfile {
        public String maSV;
        public String hoTen;
        public String maLopHC;
        public String nienKhoa;
        public String maNganh;
        public String maKhoa;
        public BigDecimal thoiGianDaoTaoToiDa;
        public String maCTK;
        public int tongTinChiChuan;
        public int tyLeTinChiTienTN;
        public int soTinChiNoToiDaTienTN;
        public BigDecimal cpaToiThieuTienTN;
        public int tinChiTichLuy;
        public BigDecimal cpaToanKhoa;
        public int soLanCanhBaoLuyKe;
        public boolean coCanhBaoKyTruoc;
        public boolean coDatTienTN;
        public String trangThaiHocVu;
    }

    public static final class StudentDrlSnapshot {
        public Integer diemCap3Ctsv;
        public boolean lockedLevel3;
        public int diemTruMuc2;
    }

    public static final class StudentCourseBest {
        public String maMonHoc;
        public int soTinChi;
        public BigDecimal bestHe4;
    }

    public SemesterInfo findSemesterInfo(Connection conn, String maHocKy) throws SQLException {
        String sql = "SELECT MaHocKy, NamHoc, LoaiKy, NgayBatDau, NgayKetThuc "
                + "FROM dbo.NAM_HOC_HOC_KY WHERE MaHocKy = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                SemesterInfo info = new SemesterInfo();
                info.maHocKy = rs.getString("MaHocKy");
                info.namHoc = rs.getString("NamHoc");
                info.loaiKy = rs.getNString("LoaiKy");
                info.ngayBatDau = rs.getDate("NgayBatDau") != null ? rs.getDate("NgayBatDau").toLocalDate() : null;
                info.ngayKetThuc = rs.getDate("NgayKetThuc") != null ? rs.getDate("NgayKetThuc").toLocalDate() : null;
                return info;
            }
        }
    }

    /**
     * Bulk query #1: loads all candidate students + Major + dynamic CTK thresholds in a single SQL pass.
     */
    public List<StudentEvalProfile> loadCandidateStudents(Connection conn, boolean includeAcademicLeave)
            throws SQLException {
        String statusClause = includeAcademicLeave
                ? "sv.TrangThaiHocVu IN (N'Đang học', N'Cảnh báo học vụ', N'Bảo lưu')"
                : "sv.TrangThaiHocVu IN (N'Đang học', N'Cảnh báo học vụ')";
        String sql = "SELECT sv.MaSV, sv.HoTen, sv.MaLopHC, lhc.NienKhoa, lhc.MaNganh, n.MaKhoa, "
                + "n.ThoiGianDaoTaoToiDa, sv.MaCTK, ctk.TongTinChiChuan, ctk.TyLeTinChiTienTN, "
                + "ctk.SoTinChiNoToiDaTienTN, ctk.CPA_ToiThieuTienTN, "
                + "sv.TinChiTichLuy, sv.CPA_ToanKhoa, sv.SoLanCanhBaoLuyKe, sv.CoCanhBaoKyTruoc, "
                + "sv.CoDatTienTN, sv.TrangThaiHocVu "
                + "FROM dbo.SINH_VIEN sv "
                + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                + "INNER JOIN dbo.CHUONG_TRINH_KHUNG ctk ON ctk.MaCTK = sv.MaCTK "
                + "WHERE " + statusClause + " "
                + "ORDER BY sv.MaSV ASC";

        List<StudentEvalProfile> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                StudentEvalProfile p = new StudentEvalProfile();
                p.maSV = rs.getString("MaSV");
                p.hoTen = rs.getNString("HoTen");
                p.maLopHC = rs.getString("MaLopHC");
                p.nienKhoa = rs.getString("NienKhoa");
                p.maNganh = rs.getString("MaNganh");
                p.maKhoa = rs.getString("MaKhoa");
                p.thoiGianDaoTaoToiDa = rs.getBigDecimal("ThoiGianDaoTaoToiDa");
                p.maCTK = rs.getString("MaCTK");
                p.tongTinChiChuan = rs.getInt("TongTinChiChuan");
                p.tyLeTinChiTienTN = rs.getInt("TyLeTinChiTienTN");
                p.soTinChiNoToiDaTienTN = rs.getInt("SoTinChiNoToiDaTienTN");
                p.cpaToiThieuTienTN = rs.getBigDecimal("CPA_ToiThieuTienTN");
                p.tinChiTichLuy = rs.getInt("TinChiTichLuy");
                p.cpaToanKhoa = rs.getBigDecimal("CPA_ToanKhoa");
                p.soLanCanhBaoLuyKe = rs.getInt("SoLanCanhBaoLuyKe");
                p.coCanhBaoKyTruoc = rs.getBoolean("CoCanhBaoKyTruoc");
                p.coDatTienTN = rs.getBoolean("CoDatTienTN");
                p.trangThaiHocVu = rs.getNString("TrangThaiHocVu");
                list.add(p);
            }
        }
        return list;
    }

    /**
     * Bulk query #2: loads all locked course attempts in a specific semester grouped by MaSV.
     */
    public Map<String, List<GradeCalculationUtil.CourseAttempt>> loadSemesterLockedAttempts(
            Connection conn, String maHocKy) throws SQLException {
        String sql = "SELECT dk.MaSV, lhp.MaMonHoc, mh.SoTinChi, dk.DiemHe4 "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "WHERE lhp.MaHocKy = ? AND dk.TrangThaiDK = N'Đã đăng ký' "
                + "  AND dk.CoKhoaDiem = 1 AND dk.DiemHe4 IS NOT NULL";
        Map<String, List<GradeCalculationUtil.CourseAttempt>> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.computeIfAbsent(rs.getString("MaSV"), k -> new ArrayList<>())
                            .add(new GradeCalculationUtil.CourseAttempt(
                                    rs.getString("MaMonHoc"), rs.getInt("SoTinChi"), rs.getBigDecimal("DiemHe4")));
                }
            }
        }
        return map;
    }

    /**
     * Bulk query #2b: loads locked course rows for Scholarship evaluation (with CoPhanLoai & CoCamThi).
     */
    public Map<String, List<DrlAndEvaluationUtil.ScholarshipCourseRow>> loadSemesterScholarshipCourses(
            Connection conn, String maHocKy) throws SQLException {
        String sql = "SELECT dk.MaSV, mh.SoTinChi, dk.DiemHe4, dk.CoPhanLoai, dk.CoCamThi "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "WHERE lhp.MaHocKy = ? AND dk.TrangThaiDK = N'Đã đăng ký' AND dk.CoKhoaDiem = 1";
        Map<String, List<DrlAndEvaluationUtil.ScholarshipCourseRow>> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    boolean hocMoi = "Học mới".equals(rs.getNString("CoPhanLoai"));
                    map.computeIfAbsent(rs.getString("MaSV"), k -> new ArrayList<>())
                            .add(new DrlAndEvaluationUtil.ScholarshipCourseRow(
                                    rs.getInt("SoTinChi"),
                                    rs.getBigDecimal("DiemHe4"),
                                    hocMoi,
                                    rs.getBoolean("CoCamThi")
                            ));
                }
            }
        }
        return map;
    }

    /**
     * Bulk query #3: loads Level-3 DRL snapshots for all students in a semester.
     */
    public Map<String, StudentDrlSnapshot> loadSemesterDrlSnapshots(Connection conn, String maHocKy)
            throws SQLException {
        String sql = "SELECT MaSV, DiemCap3_CTSV, TrangThaiDRL, DiemTruMuc2 "
                + "FROM dbo.PHIEU_DIEM_REN_LUYEN WHERE MaHocKy = ?";
        Map<String, StudentDrlSnapshot> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StudentDrlSnapshot snap = new StudentDrlSnapshot();
                    Object c3 = rs.getObject("DiemCap3_CTSV");
                    snap.diemCap3Ctsv = c3 == null ? null : ((Number) c3).intValue();
                    snap.lockedLevel3 = "Đã chốt cấp Trường".equals(rs.getNString("TrangThaiDRL"));
                    snap.diemTruMuc2 = rs.getInt("DiemTruMuc2");
                    map.put(rs.getString("MaSV"), snap);
                }
            }
        }
        return map;
    }

    /**
     * Bulk query #4 (PRE_GRADUATION): loads thesis prerequisite course codes (CoTienQuyetKL = 1) per MaCTK.
     */
    public Map<String, List<String>> loadThesisPrereqsByCtk(Connection conn) throws SQLException {
        String sql = "SELECT MaCTK, MaMonHoc FROM dbo.CT_CHUONG_TRINH_KHUNG WHERE CoTienQuyetKL = 1";
        Map<String, List<String>> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.computeIfAbsent(rs.getString("MaCTK"), k -> new ArrayList<>())
                        .add(rs.getString("MaMonHoc"));
            }
        }
        return map;
    }

    /**
     * Bulk query #5 (PRE_GRADUATION): loads best locked DiemHe4 per (MaSV, MaMonHoc) across all semesters
     * so we can compute exact owed credits (bestHe4 < 1.0) and verify prerequisite passage in O(N) memory.
     */
    public Map<String, List<StudentCourseBest>> loadBestCourseGradesAllStudents(Connection conn) throws SQLException {
        String sql = "SELECT dk.MaSV, lhp.MaMonHoc, mh.SoTinChi, MAX(dk.DiemHe4) AS BestHe4 "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = lhp.MaMonHoc "
                + "WHERE dk.TrangThaiDK = N'Đã đăng ký' AND dk.CoKhoaDiem = 1 AND dk.DiemHe4 IS NOT NULL "
                + "GROUP BY dk.MaSV, lhp.MaMonHoc, mh.SoTinChi";
        Map<String, List<StudentCourseBest>> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                StudentCourseBest b = new StudentCourseBest();
                b.maMonHoc = rs.getString("MaMonHoc");
                b.soTinChi = rs.getInt("SoTinChi");
                b.bestHe4 = rs.getBigDecimal("BestHe4");
                map.computeIfAbsent(rs.getString("MaSV"), k -> new ArrayList<>()).add(b);
            }
        }
        return map;
    }

    /**
     * Loads summary cards of latest evaluation proposals for Portal 2 Graduation/Eval overview.
     */
    public List<Map<String, Object>> listRecentEvaluationSummaries(Connection conn) throws SQLException {
        String sql = "SELECT LoaiToTrinh, MAX(NgayLap) AS LanChayCuoi, COUNT(*) AS SoToTrinh "
                + "FROM dbo.TO_TRINH_PHE_DUYET "
                + "WHERE LoaiToTrinh IN (N'CANH_BAO_HOC_VU', N'BUOC_THOI_HOC', N'HOC_BONG', N'TIEN_TOT_NGHIEP') "
                + "GROUP BY LoaiToTrinh";
        Map<String, String> lastRunByType = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lastRunByType.put(rs.getNString("LoaiToTrinh"), TimeUtil.formatIso(rs.getTimestamp("LanChayCuoi")));
            }
        }

        int warnedNow = countScalar(conn, "SELECT COUNT(*) FROM dbo.SINH_VIEN WHERE TrangThaiHocVu = N'Cảnh báo học vụ'");
        int preGradNow = countScalar(conn, "SELECT COUNT(*) FROM dbo.SINH_VIEN WHERE CoDatTienTN = 1 AND TrangThaiHocVu <> N'Đã tốt nghiệp'");
        int dismissedNow = countScalar(conn, "SELECT COUNT(*) FROM dbo.SINH_VIEN WHERE TrangThaiHocVu = N'Thôi học'");

        List<Map<String, Object>> out = new ArrayList<>();
        out.add(buildSummaryCard("ACADEMIC_WARNING", "Cảnh báo học vụ", "Học kỳ Chính", warnedNow,
                "1 cấp: TP.ĐT duyệt áp dụng ngay", lastRunByType.getOrDefault("CANH_BAO_HOC_VU", "—")));
        out.add(buildSummaryCard("DISMISSAL", "Buộc thôi học", "Học kỳ Chính", dismissedNow,
                "2 cấp: TP.ĐT thẩm định -> BGH ký QĐ", lastRunByType.getOrDefault("BUOC_THOI_HOC", "—")));
        out.add(buildSummaryCard("SCHOLARSHIP", "Học bổng KKHT", "Học kỳ Chính", 0,
                "2 cấp: TP.ĐT thẩm định -> BGH ký QĐ", lastRunByType.getOrDefault("HOC_BONG", "—")));
        out.add(buildSummaryCard("PRE_GRADUATION", "Tiền tốt nghiệp (Độc lập HK)", "Động theo CTK từng khóa", preGradNow,
                "1 cấp: TP.ĐT duyệt bật CoDatTienTN = 1", lastRunByType.getOrDefault("TIEN_TOT_NGHIEP", "—")));
        return out;
    }

    private static int countScalar(Connection conn, String sql) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static Map<String, Object> buildSummaryCard(String maLoai, String loaiXet, String phamVi,
                                                        int soLuong, String capDuyet, String lanChayCuoi) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maLoai", maLoai);
        m.put("loaiXet", loaiXet);
        m.put("phamVi", phamVi);
        m.put("soLuongDat", soLuong);
        m.put("capDuyet", capDuyet);
        m.put("lanChayCuoi", lanChayCuoi);
        m.put("previewStudents", List.of());
        return m;
    }
}
