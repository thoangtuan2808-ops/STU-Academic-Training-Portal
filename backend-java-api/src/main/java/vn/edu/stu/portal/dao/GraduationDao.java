package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.common.DrlAndEvaluationUtil;
import vn.edu.stu.portal.config.TimeUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Bulk/Set-based JDBC DAO for Module 7 Part E: 4-Condition Dynamic Graduation Evaluation
 * (HO_SO_XET_TOT_NGHIEP detached from NAM_HOC_HOC_KY | UC-43 | API-104..105 | BR-21, NFR-05).
 */
public class GraduationDao {

    private static volatile GraduationDao instance;

    public static GraduationDao getInstance() {
        if (instance == null) {
            synchronized (GraduationDao.class) {
                if (instance == null) {
                    instance = new GraduationDao();
                }
            }
        }
        return instance;
    }

    public static final class StudentGraduationCandidate {
        public String maSV;
        public String hoTen;
        public String maLopHC;
        public String nienKhoaLop;
        public String maCTK;
        public String maNganh;
        public String nienKhoaApDung;
        public int tongTinChiChuan;
        public BigDecimal cpaToiThieuTN;
        public BigDecimal soNgayCTXHToiThieu;
        public int tinChiTichLuy;
        public BigDecimal cpaToanKhoa;
        public BigDecimal tongNgayCTXH;
        public boolean coDatTienTN;
        public String trangThaiHocVu;
    }

    public static final class UpsertGraduationRecord {
        public String maSV;
        public Integer maToTrinh;
        public int namXetTN;
        public String maDotXetTN;
        public String nguongApDungJson;
        public boolean dk1;
        public boolean dk2;
        public boolean dk3;
        public boolean dk4;
        public String ketQuaXet;
        public String lyDoChuaDat;
        public String xepLoaiTN;
    }

    // ==================== Bulk Loaders (6 queries total -> 0 N+1 -> < 60s for 5,000 SV) ====================

    public List<StudentGraduationCandidate> loadCandidates(Connection conn, String singleMaSV) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT sv.MaSV, sv.HoTen, sv.MaLopHC, lhc.NienKhoa AS NienKhoaLop, "
                        + "sv.MaCTK, ctk.MaNganh, ctk.NienKhoaApDung, ctk.TongTinChiChuan, "
                        + "ctk.CPA_ToiThieuTN, ctk.SoNgayCTXH_ToiThieu, "
                        + "sv.TinChiTichLuy, sv.CPA_ToanKhoa, sv.TongNgayCTXH, sv.CoDatTienTN, sv.TrangThaiHocVu "
                        + "FROM dbo.SINH_VIEN sv "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                        + "INNER JOIN dbo.CHUONG_TRINH_KHUNG ctk ON ctk.MaCTK = sv.MaCTK ");
        if (singleMaSV != null && !singleMaSV.isBlank()) {
            sql.append(" WHERE sv.MaSV = ? ");
        } else {
            sql.append(" WHERE sv.TrangThaiHocVu IN (N'Đang học', N'Cảnh báo học vụ', N'Đủ điều kiện tốt nghiệp') ");
        }
        sql.append(" ORDER BY sv.MaSV ASC");

        List<StudentGraduationCandidate> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (singleMaSV != null && !singleMaSV.isBlank()) {
                ps.setString(1, singleMaSV.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StudentGraduationCandidate c = new StudentGraduationCandidate();
                    c.maSV = rs.getString("MaSV");
                    c.hoTen = rs.getNString("HoTen");
                    c.maLopHC = rs.getString("MaLopHC");
                    c.nienKhoaLop = rs.getString("NienKhoaLop");
                    c.maCTK = rs.getString("MaCTK");
                    c.maNganh = rs.getString("MaNganh");
                    c.nienKhoaApDung = rs.getString("NienKhoaApDung");
                    c.tongTinChiChuan = rs.getInt("TongTinChiChuan");
                    c.cpaToiThieuTN = rs.getBigDecimal("CPA_ToiThieuTN");
                    c.soNgayCTXHToiThieu = rs.getBigDecimal("SoNgayCTXH_ToiThieu");
                    c.tinChiTichLuy = rs.getInt("TinChiTichLuy");
                    c.cpaToanKhoa = rs.getBigDecimal("CPA_ToanKhoa");
                    c.tongNgayCTXH = rs.getBigDecimal("TongNgayCTXH");
                    c.coDatTienTN = rs.getBoolean("CoDatTienTN");
                    c.trangThaiHocVu = rs.getNString("TrangThaiHocVu");
                    list.add(c);
                }
            }
        }
        return list;
    }

    public Map<String, List<DrlAndEvaluationUtil.CurriculumCourseSpec>> loadCurriculumCoursesByCtk(
            Connection conn, String singleMaCTK) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT ct.MaCTK, ct.MaMonHoc, mh.TenMonHoc, mh.SoTinChi, "
                        + "ct.LoaiHocPhan, ct.CoTienQuyetKL, ct.CoMonThayTheTN "
                        + "FROM dbo.CT_CHUONG_TRINH_KHUNG ct "
                        + "INNER JOIN dbo.MON_HOC mh ON mh.MaMonHoc = ct.MaMonHoc ");
        if (singleMaCTK != null && !singleMaCTK.isBlank()) {
            sql.append(" WHERE ct.MaCTK = ? ");
        }
        Map<String, List<DrlAndEvaluationUtil.CurriculumCourseSpec>> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (singleMaCTK != null && !singleMaCTK.isBlank()) {
                ps.setString(1, singleMaCTK.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String maCTK = rs.getString("MaCTK");
                    boolean batBuoc = "Bắt buộc".equals(rs.getNString("LoaiHocPhan"));
                    map.computeIfAbsent(maCTK, k -> new ArrayList<>())
                            .add(new DrlAndEvaluationUtil.CurriculumCourseSpec(
                                    rs.getString("MaMonHoc"),
                                    rs.getNString("TenMonHoc"),
                                    rs.getInt("SoTinChi"),
                                    batBuoc,
                                    rs.getBoolean("CoTienQuyetKL"),
                                    rs.getBoolean("CoMonThayTheTN")
                            ));
                }
            }
        }
        return map;
    }

    public Map<String, Map<String, BigDecimal>> loadBestCourseGradesByStudent(
            Connection conn, String singleMaSV) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT dk.MaSV, lhp.MaMonHoc, MAX(dk.DiemHe4) AS BestHe4 "
                        + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                        + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                        + "WHERE dk.TrangThaiDK = N'Đã đăng ký' AND dk.CoKhoaDiem = 1 AND dk.DiemHe4 IS NOT NULL ");
        if (singleMaSV != null && !singleMaSV.isBlank()) {
            sql.append(" AND dk.MaSV = ? ");
        }
        sql.append(" GROUP BY dk.MaSV, lhp.MaMonHoc");

        Map<String, Map<String, BigDecimal>> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (singleMaSV != null && !singleMaSV.isBlank()) {
                ps.setString(1, singleMaSV.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.computeIfAbsent(rs.getString("MaSV"), k -> new HashMap<>())
                            .put(rs.getString("MaMonHoc"), rs.getBigDecimal("BestHe4"));
                }
            }
        }
        return map;
    }

    public Set<String> loadStudentsWithPassedLockedThesis(Connection conn, String singleMaSV) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT DISTINCT MaSV FROM dbo.DANG_KY_KHOA_LUAN "
                        + "WHERE TrangThaiKhoaLuan = N'Đã khóa điểm bảo vệ' AND DiemHe4 IS NOT NULL AND DiemHe4 >= 1.0 ");
        if (singleMaSV != null && !singleMaSV.isBlank()) {
            sql.append(" AND MaSV = ? ");
        }
        Set<String> set = new HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (singleMaSV != null && !singleMaSV.isBlank()) {
                ps.setString(1, singleMaSV.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) set.add(rs.getString("MaSV"));
            }
        }
        return set;
    }

    /**
     * Keyed by "MaNganh|NienKhoaApDung".
     */
    public Map<String, List<DrlAndEvaluationUtil.RequiredCertificateSpec>> loadRequiredCertsByMajorCohort(
            Connection conn) throws SQLException {
        String sql = "SELECT MaLoaiCC, MaNganh, NienKhoaApDung, TenChungChi, LoaiCapPhat, DieuKienDat "
                + "FROM dbo.DANH_MUC_CHUNG_CHI "
                + "WHERE CoBatBuoc = 1 AND TrangThai = N'Đang áp dụng' "
                + "ORDER BY MaNganh ASC, NienKhoaApDung ASC, MaLoaiCC ASC";
        Map<String, List<DrlAndEvaluationUtil.RequiredCertificateSpec>> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String key = majorCohortKey(rs.getString("MaNganh"), rs.getString("NienKhoaApDung"));
                map.computeIfAbsent(key, k -> new ArrayList<>())
                        .add(new DrlAndEvaluationUtil.RequiredCertificateSpec(
                                rs.getString("MaLoaiCC"),
                                rs.getNString("TenChungChi"),
                                rs.getNString("LoaiCapPhat"),
                                rs.getNString("DieuKienDat")
                        ));
            }
        }
        return map;
    }

    public Map<String, List<DrlAndEvaluationUtil.StudentCertificateRecord>> loadStudentCertificates(
            Connection conn, String singleMaSV) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT MaSV, MaLoaiCC, SoHieuChungChi, KetQua_DiemSo, TrangThaiCC "
                        + "FROM dbo.CHUNG_CHI_SINH_VIEN ");
        if (singleMaSV != null && !singleMaSV.isBlank()) {
            sql.append(" WHERE MaSV = ? ");
        }
        Map<String, List<DrlAndEvaluationUtil.StudentCertificateRecord>> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (singleMaSV != null && !singleMaSV.isBlank()) {
                ps.setString(1, singleMaSV.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.computeIfAbsent(rs.getString("MaSV"), k -> new ArrayList<>())
                            .add(new DrlAndEvaluationUtil.StudentCertificateRecord(
                                    rs.getString("MaLoaiCC"),
                                    rs.getString("SoHieuChungChi"),
                                    rs.getNString("KetQua_DiemSo"),
                                    rs.getNString("TrangThaiCC")
                            ));
                }
            }
        }
        return map;
    }

    // ==================== HO_SO_XET_TOT_NGHIEP Batch Upsert & Queries ====================

    public Map<String, String> loadExistingBatchRecordStatuses(Connection conn, String maDotXetTN) throws SQLException {
        Map<String, String> existing = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MaSV, KetQuaXet FROM dbo.HO_SO_XET_TOT_NGHIEP WHERE MaDotXetTN = ?")) {
            ps.setString(1, maDotXetTN);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    existing.put(rs.getString("MaSV"), rs.getNString("KetQuaXet"));
                }
            }
        }
        return existing;
    }

    public void batchUpsertGraduationRecords(Connection conn, String maDotXetTN,
                                             List<UpsertGraduationRecord> records) throws SQLException {
        if (records == null || records.isEmpty()) return;
        Map<String, String> existing = loadExistingBatchRecordStatuses(conn, maDotXetTN);
        Timestamp now = TimeUtil.nowTimestamp();

        String insertSql = "INSERT INTO dbo.HO_SO_XET_TOT_NGHIEP "
                + "(MaSV, MaToTrinh, NamXetTN, MaDotXetTN, NgayChayXet, NguongApDungJSON, "
                + " DatDK1_TinChi, DatDK2_MonBatBuoc_CPA, DatDK3_CTXH, DatDK4_ChungChi, "
                + " KetQuaXet, LyDoChuaDat, XepLoaiTN) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String updateSql = "UPDATE dbo.HO_SO_XET_TOT_NGHIEP "
                + "SET MaToTrinh = ?, NamXetTN = ?, NgayChayXet = ?, NguongApDungJSON = ?, "
                + "    DatDK1_TinChi = ?, DatDK2_MonBatBuoc_CPA = ?, DatDK3_CTXH = ?, DatDK4_ChungChi = ?, "
                + "    KetQuaXet = ?, LyDoChuaDat = ?, XepLoaiTN = ? "
                + "WHERE MaSV = ? AND MaDotXetTN = ? AND KetQuaXet <> N'Đã tốt nghiệp'";

        try (PreparedStatement psIns = conn.prepareStatement(insertSql);
             PreparedStatement psUpd = conn.prepareStatement(updateSql)) {
            int insCount = 0;
            int updCount = 0;

            for (UpsertGraduationRecord r : records) {
                String oldStatus = existing.get(r.maSV);
                if ("Đã tốt nghiệp".equals(oldStatus)) {
                    continue; // Never overwrite permanently graduated record (BR-21)
                }
                if (oldStatus == null) {
                    psIns.setString(1, r.maSV);
                    if (r.maToTrinh == null) psIns.setNull(2, Types.INTEGER); else psIns.setInt(2, r.maToTrinh);
                    psIns.setInt(3, r.namXetTN);
                    psIns.setString(4, r.maDotXetTN);
                    psIns.setTimestamp(5, now);
                    psIns.setNString(6, r.nguongApDungJson);
                    psIns.setBoolean(7, r.dk1);
                    psIns.setBoolean(8, r.dk2);
                    psIns.setBoolean(9, r.dk3);
                    psIns.setBoolean(10, r.dk4);
                    psIns.setNString(11, r.ketQuaXet);
                    if (r.lyDoChuaDat == null) psIns.setNull(12, Types.NVARCHAR);
                    else psIns.setNString(12, truncate(r.lyDoChuaDat, 300));
                    if (r.xepLoaiTN == null) psIns.setNull(13, Types.NVARCHAR); else psIns.setNString(13, r.xepLoaiTN);
                    psIns.addBatch();
                    if (++insCount % 500 == 0) psIns.executeBatch();
                } else {
                    if (r.maToTrinh == null) psUpd.setNull(1, Types.INTEGER); else psUpd.setInt(1, r.maToTrinh);
                    psUpd.setInt(2, r.namXetTN);
                    psUpd.setTimestamp(3, now);
                    psUpd.setNString(4, r.nguongApDungJson);
                    psUpd.setBoolean(5, r.dk1);
                    psUpd.setBoolean(6, r.dk2);
                    psUpd.setBoolean(7, r.dk3);
                    psUpd.setBoolean(8, r.dk4);
                    psUpd.setNString(9, r.ketQuaXet);
                    if (r.lyDoChuaDat == null) psUpd.setNull(10, Types.NVARCHAR);
                    else psUpd.setNString(10, truncate(r.lyDoChuaDat, 300));
                    if (r.xepLoaiTN == null) psUpd.setNull(11, Types.NVARCHAR); else psUpd.setNString(11, r.xepLoaiTN);
                    psUpd.setString(12, r.maSV);
                    psUpd.setString(13, r.maDotXetTN);
                    psUpd.addBatch();
                    if (++updCount % 500 == 0) psUpd.executeBatch();
                }
            }
            if (insCount % 500 != 0) psIns.executeBatch();
            if (updCount % 500 != 0) psUpd.executeBatch();
        }
    }

    public Integer findActiveProposalForBatch(Connection conn, String maDotXetTN) throws SQLException {
        String sql = "SELECT TOP (1) MaToTrinh FROM dbo.TO_TRINH_PHE_DUYET "
                + "WHERE MaThamChieu = ? AND LoaiToTrinh IN (N'TOT_NGHIEP', N'Quyết định Tốt nghiệp') "
                + "  AND TrangThai IN (N'Chờ Trưởng P.ĐT duyệt', N'Chờ BGH phê duyệt', N'Chờ Ban Giám hiệu phê duyệt') "
                + "ORDER BY MaToTrinh DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maDotXetTN);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("MaToTrinh") : null;
            }
        }
    }

    public int linkEligibleBatchRecordsToProposal(Connection conn, String maDotXetTN, int maToTrinh) throws SQLException {
        String sql = "UPDATE dbo.HO_SO_XET_TOT_NGHIEP SET MaToTrinh = ? "
                + "WHERE MaDotXetTN = ? AND KetQuaXet IN (N'Đủ điều kiện', N'Đủ ĐK – Trình TP.ĐT') "
                + "  AND DatDK1_TinChi = 1 AND DatDK2_MonBatBuoc_CPA = 1 AND DatDK3_CTXH = 1 AND DatDK4_ChungChi = 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, maToTrinh);
            ps.setString(2, maDotXetTN);
            return ps.executeUpdate();
        }
    }

    public List<Map<String, Object>> listGraduationRecordsByBatch(Connection conn, Integer namXetTN, String maDotXetTN)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT hs.MaHoSoTN, hs.MaSV, sv.HoTen, sv.MaCTK, ctk.NienKhoaApDung, ctk.TongTinChiChuan, "
                        + "ctk.CPA_ToiThieuTN, ctk.SoNgayCTXH_ToiThieu, sv.TinChiTichLuy, sv.CPA_ToanKhoa, sv.TongNgayCTXH, "
                        + "hs.MaToTrinh, hs.NamXetTN, hs.MaDotXetTN, hs.NgayChayXet, hs.NguongApDungJSON, "
                        + "hs.DatDK1_TinChi, hs.DatDK2_MonBatBuoc_CPA, hs.DatDK3_CTXH, hs.DatDK4_ChungChi, "
                        + "hs.KetQuaXet, hs.LyDoChuaDat, hs.XepLoaiTN, hs.SoHieuVanBang, tt.TrangThai AS TrangThaiToTrinh "
                        + "FROM dbo.HO_SO_XET_TOT_NGHIEP hs "
                        + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = hs.MaSV "
                        + "INNER JOIN dbo.CHUONG_TRINH_KHUNG ctk ON ctk.MaCTK = sv.MaCTK "
                        + "LEFT JOIN dbo.TO_TRINH_PHE_DUYET tt ON tt.MaToTrinh = hs.MaToTrinh "
                        + "WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (namXetTN != null) {
            sql.append(" AND hs.NamXetTN = ? ");
            params.add(namXetTN);
        }
        if (maDotXetTN != null && !maDotXetTN.isBlank() && !"ALL".equalsIgnoreCase(maDotXetTN)) {
            sql.append(" AND hs.MaDotXetTN = ? ");
            params.add(maDotXetTN.trim());
        }
        sql.append(" ORDER BY CASE WHEN hs.KetQuaXet IN (N'Đã tốt nghiệp', N'Đủ điều kiện', N'Đủ ĐK – Trình TP.ĐT') THEN 0 ELSE 1 END, hs.MaSV ASC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int i = 1;
            for (Object p : params) {
                if (p instanceof Integer) ps.setInt(i++, (Integer) p);
                else ps.setString(i++, String.valueOf(p));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    boolean dk1 = rs.getBoolean("DatDK1_TinChi");
                    boolean dk2 = rs.getBoolean("DatDK2_MonBatBuoc_CPA");
                    boolean dk3 = rs.getBoolean("DatDK3_CTXH");
                    boolean dk4 = rs.getBoolean("DatDK4_ChungChi");
                    String ketQua = rs.getNString("KetQuaXet");
                    String xepLoai = rs.getNString("XepLoaiTN");
                    String lyDo = rs.getNString("LyDoChuaDat");
                    String ttTrinh = rs.getNString("TrangThaiToTrinh");

                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("maHoSoTN", rs.getInt("MaHoSoTN"));
                    m.put("maToTrinh", rs.getObject("MaToTrinh"));
                    m.put("namXetTN", rs.getInt("NamXetTN"));
                    m.put("maDotXetTN", rs.getString("MaDotXetTN"));
                    m.put("ngayChayXet", TimeUtil.formatIso(rs.getTimestamp("NgayChayXet")));
                    m.put("maSV", rs.getString("MaSV"));
                    m.put("hoTenSV", rs.getNString("HoTen"));
                    m.put("maCTK", rs.getString("MaCTK"));
                    m.put("nienKhoa", rs.getString("NienKhoaApDung"));
                    m.put("datDK1_TinChi", dk1);
                    m.put("dK1_TinChi", dk1);
                    m.put("dK1_Text", rs.getInt("TinChiTichLuy") + "/" + rs.getInt("TongTinChiChuan") + " TC");
                    m.put("datDK2_MonBatBuoc_CPA", dk2);
                    m.put("dK2_MonVaCPA", dk2);
                    m.put("dK2_Text", "CPA " + rs.getBigDecimal("CPA_ToanKhoa") + " / >= " + rs.getBigDecimal("CPA_ToiThieuTN"));
                    m.put("datDK3_CTXH", dk3);
                    m.put("dK3_CTXH", dk3);
                    m.put("dK3_Text", rs.getBigDecimal("TongNgayCTXH") + "/" + rs.getBigDecimal("SoNgayCTXH_ToiThieu") + " ngày");
                    m.put("datDK4_ChungChi", dk4);
                    m.put("dK4_ChungChi", dk4);
                    m.put("dK4_Text", dk4 ? "Đủ 100% CC bắt buộc" : "Thiếu/Chờ duyệt CC");
                    m.put("duDieuKien", dk1 && dk2 && dk3 && dk4);
                    m.put("ketQuaXet", ketQua);
                    m.put("ketLuan", ketQua);
                    m.put("xepLoaiTN", xepLoai == null ? "—" : xepLoai);
                    m.put("soHieuVanBang", rs.getString("SoHieuVanBang"));
                    m.put("lyDoChuaDat", lyDo == null ? "" : lyDo);
                    m.put("nguongApDungJSON", rs.getNString("NguongApDungJSON"));
                    m.put("trangThaiHoSo", ttTrinh != null ? ttTrinh : ketQua);
                    out.add(m);
                }
            }
        }
        return out;
    }

    public static String majorCohortKey(String maNganh, String nienKhoa) {
        return (maNganh == null ? "" : maNganh.trim().toUpperCase())
                + "|" + (nienKhoa == null ? "" : nienKhoa.trim().toUpperCase());
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
