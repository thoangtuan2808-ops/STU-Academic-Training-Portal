package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.common.DrlAndEvaluationUtil;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC DAO for Module 7 Part A: CTSV Discipline (Floor 70, SHCD, Health Check, Residence VNeID),
 * Social Work Activities (CTXH / BR-19), and 3-Level DRL Evaluation (UC-38..UC-39 | API-090..API-095).
 */
public class CtsvDao {

    private static volatile CtsvDao instance;

    public static CtsvDao getInstance() {
        if (instance == null) {
            synchronized (CtsvDao.class) {
                if (instance == null) {
                    instance = new CtsvDao();
                }
            }
        }
        return instance;
    }

    // ==================== Semester & MocDKHP_DRL_JSON Config ====================

    public String resolveActiveSemesterCode(Connection conn, String requestedMaHK) throws SQLException {
        if (requestedMaHK != null && !requestedMaHK.isBlank()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT MaHocKy FROM dbo.NAM_HOC_HOC_KY WHERE MaHocKy = ?")) {
                ps.setString(1, requestedMaHK.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getString("MaHocKy") : null;
                }
            }
        }
        String sql = "SELECT TOP (1) MaHocKy FROM dbo.NAM_HOC_HOC_KY "
                + "ORDER BY CASE WHEN TrangThaiDotDK <> N'Chưa mở' THEN 0 ELSE 1 END, NgayBatDau DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getString("MaHocKy") : null;
        }
    }

    public String loadMocDkhpDrlJson(Connection conn, String maHocKy) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MocDKHP_DRL_JSON FROM dbo.NAM_HOC_HOC_KY WHERE MaHocKy = ?")) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getNString("MocDKHP_DRL_JSON") : null;
            }
        }
    }

    public void updateMocDkhpDrlJson(Connection conn, String maHocKy, String json) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.NAM_HOC_HOC_KY SET MocDKHP_DRL_JSON = ? WHERE MaHocKy = ?")) {
            ps.setNString(1, json);
            ps.setString(2, maHocKy);
            ps.executeUpdate();
        }
    }

    public List<Map<String, Object>> listSemestersWithDrlJson(Connection conn) throws SQLException {
        String sql = "SELECT MaHocKy, MocDKHP_DRL_JSON FROM dbo.NAM_HOC_HOC_KY "
                + "WHERE MocDKHP_DRL_JSON IS NOT NULL AND LTRIM(RTRIM(MocDKHP_DRL_JSON)) <> N''";
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("maHocKy", rs.getString("MaHocKy"));
                m.put("mocJson", rs.getNString("MocDKHP_DRL_JSON"));
                out.add(m);
            }
        }
        return out;
    }

    // ==================== Init Floor 70 (UNIQUE(MaSV, MaHocKy)) ====================

    public int batchInitFloor70(Connection conn, String maHocKy, String initialStatus) throws SQLException {
        String status = (initialStatus == null || initialStatus.isBlank()) ? "Khởi tạo sàn 70đ" : initialStatus;
        String sql = "INSERT INTO dbo.PHIEU_DIEM_REN_LUYEN "
                + "(MaSV, MaHocKy, MaCVHT, DiemSan, KqSHCD, KqKhamSK, TrangThaiCuTru, DiemTruMuc2, DiemCongMuc3, TrangThaiDRL) "
                + "SELECT sv.MaSV, ?, lhc.MaCVHT, 70, 1, 1, N'Chưa khai báo', 0, 0, ? "
                + "FROM dbo.SINH_VIEN sv "
                + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                + "WHERE sv.TrangThaiHocVu IN (N'Đang học', N'Cảnh báo học vụ') "
                + "  AND NOT EXISTS ("
                + "      SELECT 1 FROM dbo.PHIEU_DIEM_REN_LUYEN p "
                + "      WHERE p.MaSV = sv.MaSV AND p.MaHocKy = ?"
                + "  )";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            ps.setNString(2, status);
            ps.setString(3, maHocKy);
            return ps.executeUpdate();
        }
    }

    public int countDrlFormsInSemester(Connection conn, String maHocKy) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM dbo.PHIEU_DIEM_REN_LUYEN WHERE MaHocKy = ?")) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    // ==================== PHIEU_DIEM_REN_LUYEN Lookup & Upsert ====================

    private static final String SELECT_DRL_BASE =
            "SELECT p.MaPhieuDRL, p.MaSV, sv.HoTen, sv.MaLopHC, lhc.MaCVHT AS CurrentLopCVHT, "
                    + "p.MaHocKy, hk.NamHoc, hk.NgayBatDau AS SemesterNgayBatDau, hk.NgayKetThuc AS SemesterNgayKetThuc, "
                    + "p.MaCVHT, p.DiemSan, p.KqSHCD, p.KqKhamSK, "
                    + "p.LoaiCuTru, p.DiaChiCuTru, p.TrangThaiCuTru, p.AnhVNeID, "
                    + "p.DiemTruMuc2, p.DiemCongMuc3, p.ChiTietDiemJSON, "
                    + "p.DiemCap1_SV, p.DiemCap2_CVHT, p.DiemCap3_CTSV, p.XepLoaiDRL, p.GhiChuCVHT, p.TrangThaiDRL, "
                    + "p.MaSoBHXH, p.AnhTheBHYT, p.CoMienThuBHYT, p.TrangThaiBHYT, sv.TrangThaiHocVu, sv.TongNgayCTXH, sv.CPA_ToanKhoa "
                    + "FROM dbo.PHIEU_DIEM_REN_LUYEN p "
                    + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = p.MaSV "
                    + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                    + "INNER JOIN dbo.NAM_HOC_HOC_KY hk ON hk.MaHocKy = p.MaHocKy ";

    public Map<String, Object> findDrlById(Connection conn, long maPhieuDRL) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SELECT_DRL_BASE + " WHERE p.MaPhieuDRL = ?")) {
            ps.setLong(1, maPhieuDRL);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapDrlRow(rs) : null;
            }
        }
    }

    public Map<String, Object> findDrlByStudentAndSemester(Connection conn, String maSV, String maHocKy) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SELECT_DRL_BASE + " WHERE p.MaSV = ? AND p.MaHocKy = ?")) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapDrlRow(rs) : null;
            }
        }
    }

    public List<Map<String, Object>> listStudentDrlHistory(Connection conn, String maSV) throws SQLException {
        String sql = SELECT_DRL_BASE + " WHERE p.MaSV = ? ORDER BY hk.NgayBatDau DESC, p.MaHocKy DESC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(mapDrlRow(rs));
                }
            }
        }
        return out;
    }

    public List<Map<String, Object>> listDrlForms(Connection conn, String maHocKy, String maLopHC,
                                                  String maCVHT, String trangThaiDRL) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_DRL_BASE).append(" WHERE 1=1 ");
        List<String> params = new ArrayList<>();
        if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
            sql.append(" AND p.MaHocKy = ? ");
            params.add(maHocKy.trim());
        }
        if (maLopHC != null && !maLopHC.isBlank() && !"ALL".equalsIgnoreCase(maLopHC)) {
            sql.append(" AND sv.MaLopHC = ? ");
            params.add(maLopHC.trim());
        }
        if (maCVHT != null && !maCVHT.isBlank()) {
            sql.append(" AND (p.MaCVHT = ? OR lhc.MaCVHT = ?) ");
            params.add(maCVHT.trim());
            params.add(maCVHT.trim());
        }
        if (trangThaiDRL != null && !trangThaiDRL.isBlank() && !"ALL".equalsIgnoreCase(trangThaiDRL)) {
            sql.append(" AND p.TrangThaiDRL = ? ");
            params.add(trangThaiDRL.trim());
        }
        sql.append(" ORDER BY sv.MaLopHC ASC, p.MaSV ASC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int i = 1;
            for (String p : params) ps.setNString(i++, p);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapDrlRow(rs));
            }
        }
        return out;
    }

    public long ensureDrlFormExists(Connection conn, String maSV, String maHocKy) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT MaPhieuDRL FROM dbo.PHIEU_DIEM_REN_LUYEN WHERE MaSV = ? AND MaHocKy = ?")) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getLong("MaPhieuDRL");
            }
        }
        String maCVHT = null;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT lhc.MaCVHT FROM dbo.SINH_VIEN sv "
                        + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC WHERE sv.MaSV = ?")) {
            ps.setString(1, maSV);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) maCVHT = rs.getString("MaCVHT");
            }
        }
        String ins = "INSERT INTO dbo.PHIEU_DIEM_REN_LUYEN "
                + "(MaSV, MaHocKy, MaCVHT, DiemSan, KqSHCD, KqKhamSK, TrangThaiCuTru, DiemTruMuc2, DiemCongMuc3, TrangThaiDRL) "
                + "VALUES (?, ?, ?, 70, 1, 1, N'Chưa khai báo', 0, 0, N'Khởi tạo sàn 70đ')";
        try (PreparedStatement ps = conn.prepareStatement(ins, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, maSV);
            ps.setString(2, maHocKy);
            if (maCVHT == null) ps.setNull(3, Types.VARCHAR); else ps.setString(3, maCVHT);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : 0L;
            }
        }
    }

    public void updateDisciplineResult(Connection conn, long maPhieuDRL, boolean kqSHCD,
                                       boolean kqKhamSK, int diemTruMuc2) throws SQLException {
        String sql = "UPDATE dbo.PHIEU_DIEM_REN_LUYEN "
                + "SET KqSHCD = ?, KqKhamSK = ?, DiemTruMuc2 = ? WHERE MaPhieuDRL = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, kqSHCD);
            ps.setBoolean(2, kqKhamSK);
            ps.setInt(3, diemTruMuc2);
            ps.setLong(4, maPhieuDRL);
            ps.executeUpdate();
        }
    }

    public void updateResidenceDeclaration(Connection conn, long maPhieuDRL, String loaiCuTru,
                                           String diaChiCuTru, String anhVNeIdGuid, int diemTruMuc2) throws SQLException {
        String sql = "UPDATE dbo.PHIEU_DIEM_REN_LUYEN "
                + "SET LoaiCuTru = ?, DiaChiCuTru = ?, TrangThaiCuTru = N'Đạt', "
                + "    AnhVNeID = COALESCE(?, AnhVNeID), DiemTruMuc2 = ? "
                + "WHERE MaPhieuDRL = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, loaiCuTru);
            ps.setNString(2, diaChiCuTru);
            if (anhVNeIdGuid == null || anhVNeIdGuid.isBlank()) ps.setNull(3, Types.VARCHAR);
            else ps.setString(3, anhVNeIdGuid);
            ps.setInt(4, diemTruMuc2);
            ps.setLong(5, maPhieuDRL);
            ps.executeUpdate();
        }
    }

    // ==================== HOAT_DONG_CTSV & THAM_GIA_HOAT_DONG (API-092 / BR-19) ====================

    public List<Map<String, Object>> listActivities(Connection conn, String maHocKy, String trangThai) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT hd.MaHoatDong, hd.MaHocKy, hd.TenHoatDong, hd.NgayToChuc, "
                        + "hd.DiemCongMuc3, hd.SoNgayCTXH, hd.TrangThai, "
                        + "(SELECT COUNT(*) FROM dbo.THAM_GIA_HOAT_DONG tg WHERE tg.MaHoatDong = hd.MaHoatDong) AS SoSvThamGia "
                        + "FROM dbo.HOAT_DONG_CTSV hd WHERE 1=1 ");
        List<String> params = new ArrayList<>();
        if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
            sql.append(" AND hd.MaHocKy = ? ");
            params.add(maHocKy.trim());
        }
        if (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai)) {
            sql.append(" AND hd.TrangThai = ? ");
            params.add(trangThai.trim());
        }
        sql.append(" ORDER BY hd.NgayToChuc DESC, hd.MaHoatDong DESC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int i = 1;
            for (String p : params) ps.setNString(i++, p);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapActivityRow(rs));
            }
        }
        return out;
    }

    public List<Map<String, Object>> listStudentActivities(Connection conn, String maSV, String maHocKy) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT hd.MaHoatDong, hd.MaHocKy, hd.TenHoatDong, hd.NgayToChuc, "
                        + "hd.DiemCongMuc3, hd.SoNgayCTXH, tg.NgayGhiNhan "
                        + "FROM dbo.THAM_GIA_HOAT_DONG tg "
                        + "INNER JOIN dbo.HOAT_DONG_CTSV hd ON hd.MaHoatDong = tg.MaHoatDong "
                        + "WHERE tg.MaSV = ? ");
        if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
            sql.append(" AND hd.MaHocKy = ? ");
        }
        sql.append(" ORDER BY tg.NgayGhiNhan DESC, hd.NgayToChuc DESC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setString(1, maSV);
            if (maHocKy != null && !maHocKy.isBlank() && !"ALL".equalsIgnoreCase(maHocKy)) {
                ps.setString(2, maHocKy.trim());
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("maHoatDong", rs.getString("MaHoatDong"));
                    m.put("maHocKy", rs.getString("MaHocKy"));
                    m.put("tenHoatDong", rs.getNString("TenHoatDong"));
                    m.put("ngayToChuc", TimeUtil.formatDate(rs.getDate("NgayToChuc")));
                    m.put("diemCongMuc3", rs.getInt("DiemCongMuc3"));
                    m.put("diemCongM3", rs.getInt("DiemCongMuc3")); // Portal 1 alias
                    m.put("soNgayCTXH", rs.getBigDecimal("SoNgayCTXH"));
                    m.put("ngayCTXH", rs.getBigDecimal("SoNgayCTXH")); // Portal 1 alias
                    m.put("ngayGhiNhan", TimeUtil.formatIso(rs.getTimestamp("NgayGhiNhan")));
                    out.add(m);
                }
            }
        }
        return out;
    }

    public Map<String, Object> findActivityById(Connection conn, String maHoatDong) throws SQLException {
        String sql = "SELECT hd.MaHoatDong, hd.MaHocKy, hd.TenHoatDong, hd.NgayToChuc, "
                + "hd.DiemCongMuc3, hd.SoNgayCTXH, hd.TrangThai, "
                + "(SELECT COUNT(*) FROM dbo.THAM_GIA_HOAT_DONG tg WHERE tg.MaHoatDong = hd.MaHoatDong) AS SoSvThamGia "
                + "FROM dbo.HOAT_DONG_CTSV hd WHERE hd.MaHoatDong = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHoatDong);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapActivityRow(rs) : null;
            }
        }
    }

    public void insertActivity(Connection conn, String maHoatDong, String maHocKy, String tenHoatDong,
                               LocalDate ngayToChuc, int diemCongMuc3, BigDecimal soNgayCTXH) throws SQLException {
        String sql = "INSERT INTO dbo.HOAT_DONG_CTSV "
                + "(MaHoatDong, MaHocKy, TenHoatDong, NgayToChuc, DiemCongMuc3, SoNgayCTXH, TrangThai) "
                + "VALUES (?, ?, ?, ?, ?, ?, N'Đang áp dụng')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHoatDong);
            ps.setString(2, maHocKy);
            ps.setNString(3, tenHoatDong);
            if (ngayToChuc == null) ps.setNull(4, Types.DATE); else ps.setDate(4, Date.valueOf(ngayToChuc));
            ps.setInt(5, diemCongMuc3);
            ps.setBigDecimal(6, soNgayCTXH);
            ps.executeUpdate();
        }
    }

    public void updateActivity(Connection conn, String maHoatDong, String tenHoatDong,
                               LocalDate ngayToChuc, int diemCongMuc3, BigDecimal soNgayCTXH) throws SQLException {
        String sql = "UPDATE dbo.HOAT_DONG_CTSV "
                + "SET TenHoatDong = ?, NgayToChuc = ?, DiemCongMuc3 = ?, SoNgayCTXH = ? "
                + "WHERE MaHoatDong = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, tenHoatDong);
            if (ngayToChuc == null) ps.setNull(2, Types.DATE); else ps.setDate(2, Date.valueOf(ngayToChuc));
            ps.setInt(3, diemCongMuc3);
            ps.setBigDecimal(4, soNgayCTXH);
            ps.setString(5, maHoatDong);
            ps.executeUpdate();
        }
    }

    public void updateActivityStatus(Connection conn, String maHoatDong, String trangThai) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.HOAT_DONG_CTSV SET TrangThai = ? WHERE MaHoatDong = ?")) {
            ps.setNString(1, trangThai);
            ps.setString(2, maHoatDong);
            ps.executeUpdate();
        }
    }

    public boolean existsParticipation(Connection conn, String maHoatDong, String maSV) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TOP (1) 1 FROM dbo.THAM_GIA_HOAT_DONG WHERE MaHoatDong = ? AND MaSV = ?")) {
            ps.setString(1, maHoatDong);
            ps.setString(2, maSV);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void insertParticipationAndApplyBonuses(Connection conn, String maHoatDong, String maHocKy,
                                                   String maSV, int diemCongMuc3, BigDecimal soNgayCTXH)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO dbo.THAM_GIA_HOAT_DONG (MaHoatDong, MaSV, NgayGhiNhan) VALUES (?, ?, ?)")) {
            ps.setString(1, maHoatDong);
            ps.setString(2, maSV);
            ps.setTimestamp(3, TimeUtil.nowTimestamp());
            ps.executeUpdate();
        }

        // Ensure DRL record exists and add DiemCongMuc3 capped at 20 (BR-19)
        long maPhieu = ensureDrlFormExists(conn, maSV, maHocKy);
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.PHIEU_DIEM_REN_LUYEN "
                        + "SET DiemCongMuc3 = CASE WHEN DiemCongMuc3 + ? > 20 THEN 20 ELSE DiemCongMuc3 + ? END "
                        + "WHERE MaPhieuDRL = ?")) {
            ps.setInt(1, diemCongMuc3);
            ps.setInt(2, diemCongMuc3);
            ps.setLong(3, maPhieu);
            ps.executeUpdate();
        }

        // Accumulate full uncapped TongNgayCTXH on SINH_VIEN (BR-19)
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.SINH_VIEN SET TongNgayCTXH = TongNgayCTXH + ? "
                        + "WHERE MaSV = ? AND TrangThaiHocVu <> N'Đã tốt nghiệp'")) {
            ps.setBigDecimal(1, soNgayCTXH);
            ps.setString(2, maSV);
            ps.executeUpdate();
        }
    }

    // ==================== 3-Level DRL Transitions (API-093..095 / BR-18) ====================

    public void saveDrlLevel1(Connection conn, long maPhieuDRL, int diemCap1,
                              String chiTietDiemJson, String nextTrangThai, boolean clearCvhtNote) throws SQLException {
        String sql = clearCvhtNote
                ? "UPDATE dbo.PHIEU_DIEM_REN_LUYEN SET DiemCap1_SV = ?, ChiTietDiemJSON = ?, TrangThaiDRL = ?, GhiChuCVHT = NULL WHERE MaPhieuDRL = ?"
                : "UPDATE dbo.PHIEU_DIEM_REN_LUYEN SET DiemCap1_SV = ?, ChiTietDiemJSON = ?, TrangThaiDRL = ? WHERE MaPhieuDRL = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, diemCap1);
            ps.setNString(2, chiTietDiemJson);
            ps.setNString(3, nextTrangThai);
            ps.setLong(4, maPhieuDRL);
            ps.executeUpdate();
        }
    }

    public void saveDrlLevel2Return(Connection conn, long maPhieuDRL, String ghiChuCVHT) throws SQLException {
        String sql = "UPDATE dbo.PHIEU_DIEM_REN_LUYEN "
                + "SET TrangThaiDRL = N'Sinh viên đang chấm', GhiChuCVHT = ? WHERE MaPhieuDRL = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, ghiChuCVHT);
            ps.setLong(2, maPhieuDRL);
            ps.executeUpdate();
        }
    }

    public void saveDrlLevel2Approve(Connection conn, long maPhieuDRL, int diemCap2,
                                     String chiTietDiemJson, String ghiChuCVHT) throws SQLException {
        String sql = "UPDATE dbo.PHIEU_DIEM_REN_LUYEN "
                + "SET DiemCap2_CVHT = ?, ChiTietDiemJSON = ?, GhiChuCVHT = ?, TrangThaiDRL = N'Chờ CTSV chốt' "
                + "WHERE MaPhieuDRL = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, diemCap2);
            ps.setNString(2, chiTietDiemJson);
            if (ghiChuCVHT == null || ghiChuCVHT.isBlank()) ps.setNull(3, Types.NVARCHAR);
            else ps.setNString(3, ghiChuCVHT);
            ps.setLong(4, maPhieuDRL);
            ps.executeUpdate();
        }
    }

    public void saveDrlLevel3Lock(Connection conn, long maPhieuDRL, int diemCap3,
                                  String xepLoaiDRL, String chiTietDiemJson) throws SQLException {
        String sql = "UPDATE dbo.PHIEU_DIEM_REN_LUYEN "
                + "SET DiemCap3_CTSV = ?, XepLoaiDRL = ?, ChiTietDiemJSON = ?, TrangThaiDRL = N'Đã chốt cấp Trường' "
                + "WHERE MaPhieuDRL = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, diemCap3);
            ps.setNString(2, xepLoaiDRL);
            if (chiTietDiemJson == null) ps.setNull(3, Types.NVARCHAR); else ps.setNString(3, chiTietDiemJson);
            ps.setLong(4, maPhieuDRL);
            ps.executeUpdate();
        }
    }

    // ==================== Background Scheduler Set-Based Updates (BR-17) ====================

    /**
     * Applies -10pt residence penalty once hanCuTru has passed for students who have not declared residence.
     */
    public int applyOverdueResidencePenaltyForSemester(Connection conn, String maHocKy) throws SQLException {
        String sql = "UPDATE dbo.PHIEU_DIEM_REN_LUYEN "
                + "SET DiemTruMuc2 = (CASE WHEN KqSHCD = 0 THEN 10 ELSE 0 END) "
                + "                + (CASE WHEN KqKhamSK = 0 THEN 5 ELSE 0 END) + 10 "
                + "WHERE MaHocKy = ? "
                + "  AND (TrangThaiCuTru IS NULL OR TrangThaiCuTru <> N'Đạt') "
                + "  AND TrangThaiDRL NOT IN (N'Chờ CTSV chốt', N'Đã chốt cấp Trường') "
                + "  AND DiemTruMuc2 <> ((CASE WHEN KqSHCD = 0 THEN 10 ELSE 0 END) "
                + "                    + (CASE WHEN KqKhamSK = 0 THEN 5 ELSE 0 END) + 10)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            return ps.executeUpdate();
        }
    }

    /**
     * BR-17 Auto-Transition Job: moves overdue Level 1 forms (after hanCap1SV) to 'Chờ CVHT duyệt'
     * with automatic score CLAMP(DiemSan - DiemTruMuc2 + DiemCongMuc3, 0, 100).
     */
    public int autoTransitionExpiredLevel1ForSemester(Connection conn, String maHocKy) throws SQLException {
        String findSql = "SELECT MaPhieuDRL, DiemSan, DiemTruMuc2, DiemCongMuc3 "
                + "FROM dbo.PHIEU_DIEM_REN_LUYEN "
                + "WHERE MaHocKy = ? "
                + "  AND TrangThaiDRL IN (N'Khởi tạo sàn 70đ', N'SV đang chấm', N'Sinh viên đang chấm')";
        List<Object[]> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(findSql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new Object[]{
                            rs.getLong("MaPhieuDRL"),
                            rs.getInt("DiemSan"),
                            rs.getInt("DiemTruMuc2"),
                            rs.getInt("DiemCongMuc3")
                    });
                }
            }
        }
        if (rows.isEmpty()) return 0;

        String updSql = "UPDATE dbo.PHIEU_DIEM_REN_LUYEN "
                + "SET DiemCap1_SV = ?, TrangThaiDRL = N'Chờ CVHT duyệt', "
                + "    GhiChuCVHT = COALESCE(GhiChuCVHT, N'Tự động kết chuyển sau quá hạn Cấp 1 (BR-17).') "
                + "WHERE MaPhieuDRL = ?";
        int count = 0;
        try (PreparedStatement ps = conn.prepareStatement(updSql)) {
            for (Object[] r : rows) {
                long id = (Long) r[0];
                int autoScore = DrlAndEvaluationUtil.calculateAutoTransitionC1Score(
                        (Integer) r[1], (Integer) r[2], (Integer) r[3]);
                ps.setInt(1, autoScore);
                ps.setLong(2, id);
                ps.addBatch();
                if (++count % 500 == 0) ps.executeBatch();
            }
            if (count % 500 != 0) ps.executeBatch();
        }
        return count;
    }

    // ==================== Portal 2 Overview Aux Queries ====================

    public List<Map<String, Object>> listBhytQueue(Connection conn, String maHocKy) throws SQLException {
        String sql = "SELECT p.MaPhieuDRL, p.MaSV, sv.HoTen, sv.MaLopHC, p.MaHocKy, "
                + "p.MaSoBHXH, p.AnhTheBHYT, p.CoMienThuBHYT, p.TrangThaiBHYT "
                + "FROM dbo.PHIEU_DIEM_REN_LUYEN p "
                + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = p.MaSV "
                + "WHERE p.MaHocKy = ? AND p.TrangThaiBHYT <> N'Chưa kê khai' "
                + "ORDER BY CASE WHEN p.TrangThaiBHYT = N'Chờ CTSV duyệt' THEN 0 ELSE 1 END, p.MaPhieuDRL DESC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    long id = rs.getLong("MaPhieuDRL");
                    String tt = rs.getNString("TrangThaiBHYT");
                    m.put("maPhieuDRL", id);
                    m.put("maHoSoBHYT", id);
                    m.put("maSV", rs.getString("MaSV"));
                    m.put("hoTenSV", rs.getNString("HoTen"));
                    m.put("maLopHC", rs.getString("MaLopHC"));
                    m.put("maHocKy", rs.getString("MaHocKy"));
                    m.put("maSoBHXH", rs.getString("MaSoBHXH"));
                    m.put("anhTheBHYT", rs.getString("AnhTheBHYT"));
                    m.put("coMienThuBHYT", rs.getBoolean("CoMienThuBHYT"));
                    m.put("trangThai", tt);
                    m.put("trangThaiBHYT", tt);
                    out.add(m);
                }
            }
        }
        return out;
    }

    public List<Map<String, Object>> listPolicyExemptionsForOverview(Connection conn, String maHocKy) throws SQLException {
        List<Map<String, Object>> auditRows = FinanceDao.getInstance().listPolicyExemptionsFromAudit(conn, maHocKy);
        Map<String, Map<String, Object>> auditBySv = new LinkedHashMap<>();
        for (Map<String, Object> ar : auditRows) {
            String sv = ar.get("maSV") == null ? "" : String.valueOf(ar.get("maSV")).trim().toUpperCase();
            if (!sv.isEmpty()) {
                auditBySv.putIfAbsent(sv, ar);
            }
        }

        String sql = "SELECT cn.MaCongNo, cn.MaSV, sv.HoTen, sv.MaLopHC, cn.HocPhiTC, cn.TienMienGiam "
                + "FROM dbo.CONG_NO_HOC_KY cn "
                + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = cn.MaSV "
                + "WHERE cn.MaHocKy = ? AND cn.TienMienGiam > 0 ORDER BY cn.MaCongNo DESC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String maSV = rs.getString("MaSV");
                    BigDecimal hp = rs.getBigDecimal("HocPhiTC");
                    BigDecimal mg = rs.getBigDecimal("TienMienGiam");
                    BigDecimal pct = (hp != null && hp.compareTo(BigDecimal.ZERO) > 0)
                            ? mg.multiply(new BigDecimal("100")).divide(hp, 0, java.math.RoundingMode.HALF_UP)
                            : BigDecimal.ZERO;
                    Map<String, Object> audit = auditBySv.get(maSV == null ? "" : maSV.trim().toUpperCase());

                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("MaCongNo"));
                    m.put("maSV", maSV);
                    m.put("hoTenSV", rs.getNString("HoTen"));
                    m.put("maLopHC", rs.getString("MaLopHC"));
                    m.put("dienChinhSach", audit != null && audit.get("dienChinhSach") != null && !String.valueOf(audit.get("dienChinhSach")).isBlank()
                            ? audit.get("dienChinhSach") : "Diện chính sách");
                    m.put("phanTramMienGiam", pct);
                    m.put("soTienGiam", mg);
                    m.put("lyDo", audit != null && audit.get("lyDo") != null ? audit.get("lyDo") : "");
                    m.put("nguoiDuyetCTSV", audit != null && audit.get("nguoiDuyetCTSV") != null ? audit.get("nguoiDuyetCTSV") : "Phòng CTSV");
                    m.put("ngayDuyet", audit != null && audit.get("ngayDuyet") != null ? audit.get("ngayDuyet") : "");
                    out.add(m);
                }
            }
        }
        return out;
    }

    // ==================== Private Row Mappers ====================

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mapDrlRow(ResultSet rs) throws SQLException {
        long maPhieu = rs.getLong("MaPhieuDRL");
        int diemSan = rs.getInt("DiemSan");
        boolean kqShcd = rs.getBoolean("KqSHCD");
        boolean kqSk = rs.getBoolean("KqKhamSK");
        String ttCuTru = rs.getNString("TrangThaiCuTru");
        boolean daCuTru = "Đạt".equals(ttCuTru);
        int diemTruM2 = rs.getInt("DiemTruMuc2");
        int diemCongM3 = rs.getInt("DiemCongMuc3");
        String chiTietRaw = rs.getNString("ChiTietDiemJSON");
        Map<String, Object> chiTiet = parseJsonMap(chiTietRaw);

        // Extract latest level criteria (c3 -> c2 -> c1 -> defaults) for flat convenience fields
        Map<String, Object> activeBreakdown = firstMap(chiTiet, "c3", "c2", "c1");
        boolean hasCriteriaBreakdown = !activeBreakdown.isEmpty();
        int m1 = intFromMap(activeBreakdown, "m1", 15);
        int m2 = intFromMap(activeBreakdown, "m2", Math.max(0, 25 - diemTruM2));
        int m3 = intFromMap(activeBreakdown, "m3", diemCongM3);
        int m4 = intFromMap(activeBreakdown, "m4", 20);
        int m5 = intFromMap(activeBreakdown, "m5", 0);

        Object c1Obj = rs.getObject("DiemCap1_SV");
        Object c2Obj = rs.getObject("DiemCap2_CVHT");
        Object c3Obj = rs.getObject("DiemCap3_CTSV");
        Integer diemC1 = c1Obj == null ? null : ((Number) c1Obj).intValue();
        Integer diemC2 = c2Obj == null ? null : ((Number) c2Obj).intValue();
        Integer diemC3 = c3Obj == null ? null : ((Number) c3Obj).intValue();
        String xepLoai = rs.getNString("XepLoaiDRL");
        String trangThaiDRL = rs.getNString("TrangThaiDRL");
        String anhVneid = rs.getString("AnhVNeID");
        String maHK = rs.getString("MaHocKy");
        String namHoc = rs.getString("NamHoc");
        String tenHocKy = "Học kỳ " + maHK.replace("_", " – ") + " (" + namHoc + ")";
        int tongDiem = diemC3 != null ? diemC3
                : (diemC2 != null ? diemC2
                : (diemC1 != null ? diemC1
                : DrlAndEvaluationUtil.calculateAutoTransitionC1Score(diemSan, diemTruM2, diemCongM3)));
        String ngayChot = null;
        if ("Đã chốt cấp Trường".equals(trangThaiDRL)) {
            Object jsonNgayChot = chiTiet.get("ngayChot");
            ngayChot = (jsonNgayChot != null && !String.valueOf(jsonNgayChot).isBlank())
                    ? String.valueOf(jsonNgayChot).trim()
                    : TimeUtil.formatDate(rs.getDate("SemesterNgayKetThuc"));
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maPhieuDRL", maPhieu);
        m.put("maSV", rs.getString("MaSV"));
        m.put("hoTen", rs.getNString("HoTen"));
        m.put("hoTenSV", rs.getNString("HoTen")); // Portal 2 alias
        m.put("maLopHC", rs.getString("MaLopHC"));
        m.put("maHocKy", maHK);
        m.put("namHoc", namHoc);
        m.put("tenHocKy", tenHocKy);
        String maCvht = rs.getString("MaCVHT");
        m.put("maCVHT", maCvht != null ? maCvht : rs.getString("CurrentLopCVHT"));
        m.put("diemSan", diemSan);
        m.put("kqSHCD", kqShcd);
        m.put("kqKhamSK", kqSk);
        m.put("loaiCuTru", rs.getNString("LoaiCuTru"));
        m.put("diaChiCuTru", rs.getNString("DiaChiCuTru"));
        m.put("trangThaiCuTru", ttCuTru);
        m.put("daKhaiBaoCuTru", daCuTru);
        m.put("anhVNeID", anhVneid);
        m.put("anhVNeIDUrl", anhVneid == null ? null : ("/api/v1/files/" + anhVneid));
        m.put("diemTruMuc2", diemTruM2);
        m.put("diemCongMuc3", diemCongM3);
        Map<String, Object> c1Map = chiTiet.get("c1") instanceof Map<?, ?>
                ? (Map<String, Object>) chiTiet.get("c1")
                : null;
        if (c1Map == null) {
            c1Map = new LinkedHashMap<>();
            c1Map.put("m1", m1);
            c1Map.put("m2", m2);
            c1Map.put("m3", m3);
            c1Map.put("m4", m4);
            c1Map.put("m5", m5);
            c1Map.put("tong", diemC1 != null ? diemC1 : Math.max(0, Math.min(100, m1 + m2 + m3 + m4 + m5)));
        } else if (!c1Map.containsKey("tong")) {
            c1Map.put("tong", diemC1 != null ? diemC1 : Math.max(0, Math.min(100,
                    intFromMap(c1Map, "m1", m1) + intFromMap(c1Map, "m2", m2) + intFromMap(c1Map, "m3", m3)
                            + intFromMap(c1Map, "m4", m4) + intFromMap(c1Map, "m5", m5))));
        }
        Map<String, Object> c2Map = chiTiet.get("c2") instanceof Map<?, ?>
                ? (Map<String, Object>) chiTiet.get("c2")
                : null;
        if (c2Map != null && !c2Map.containsKey("tong")) {
            c2Map.put("tong", diemC2 != null ? diemC2 : Math.max(0, Math.min(100,
                    intFromMap(c2Map, "m1", m1) + intFromMap(c2Map, "m2", m2) + intFromMap(c2Map, "m3", m3)
                            + intFromMap(c2Map, "m4", m4) + intFromMap(c2Map, "m5", m5))));
        }
        String minhChungM5 = chiTiet.get("minhChungM5") != null ? String.valueOf(chiTiet.get("minhChungM5"))
                : (chiTiet.get("minhChungM5Guid") != null ? String.valueOf(chiTiet.get("minhChungM5Guid"))
                : (c1Map.get("minhChungM5") != null ? String.valueOf(c1Map.get("minhChungM5")) : ""));
        BigDecimal gpaKy = rs.getBigDecimal("CPA_ToanKhoa");
        if (gpaKy == null) gpaKy = BigDecimal.ZERO;

        m.put("chiTietDiem", chiTiet);
        m.put("c1", c1Map);
        m.put("c2", c2Map);
        m.put("c3", chiTiet.get("c3"));
        m.put("minhChungM5", minhChungM5);
        m.put("gpaKy", gpaKy);
        m.put("muc1_HocTap", m1);
        m.put("muc2_NoiQuy", m2);
        m.put("muc3_HoatDong", m3);
        m.put("muc4_CongDan", m4);
        m.put("muc5_CanBoThanhTich", m5);
        m.put("hasCriteriaBreakdown", hasCriteriaBreakdown);
        m.put("muc1", hasCriteriaBreakdown ? m1 : null);
        m.put("muc2", hasCriteriaBreakdown ? m2 : null);
        m.put("muc3", hasCriteriaBreakdown ? m3 : null);
        m.put("muc4", hasCriteriaBreakdown ? m4 : null);
        m.put("muc5", hasCriteriaBreakdown ? m5 : null);
        m.put("diemCap1_SV", diemC1);
        m.put("diemC1", diemC1 != null ? diemC1 : 0);
        m.put("diemCap2_CVHT", diemC2);
        m.put("diemC2", diemC2);
        m.put("diemCap3_CTSV", diemC3);
        m.put("diemC3", diemC3);
        m.put("tongDiem", tongDiem);
        m.put("xepLoaiDRL", xepLoai);
        m.put("xepLoai", xepLoai == null ? "—" : xepLoai);
        m.put("ghiChuCVHT", rs.getNString("GhiChuCVHT"));
        m.put("trangThaiDRL", trangThaiDRL);
        m.put("ngayChot", ngayChot);
        m.put("trangThaiHocVu", rs.getNString("TrangThaiHocVu"));
        m.put("tongNgayCTXH", rs.getBigDecimal("TongNgayCTXH"));
        m.put("maSoBHXH", rs.getString("MaSoBHXH"));
        m.put("anhTheBHYT", rs.getString("AnhTheBHYT"));
        m.put("coMienThuBHYT", rs.getBoolean("CoMienThuBHYT"));
        m.put("trangThaiBHYT", rs.getNString("TrangThaiBHYT"));
        return m;
    }

    private static Map<String, Object> mapActivityRow(ResultSet rs) throws SQLException {
        int m3 = rs.getInt("DiemCongMuc3");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maHoatDong", rs.getString("MaHoatDong"));
        m.put("maHocKy", rs.getString("MaHocKy"));
        m.put("tenHoatDong", rs.getNString("TenHoatDong"));
        m.put("ngayToChuc", TimeUtil.formatDate(rs.getDate("NgayToChuc")));
        m.put("diemCongMuc3", m3);
        m.put("diemCongM3", m3); // Portal 2 alias
        m.put("soNgayCTXH", rs.getBigDecimal("SoNgayCTXH"));
        m.put("soSvThamGia", rs.getInt("SoSvThamGia"));
        m.put("trangThai", rs.getNString("TrangThai"));
        return m;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseJsonMap(String raw) {
        if (raw == null || raw.isBlank()) return new LinkedHashMap<>();
        try {
            Map<String, Object> parsed = JsonUtil.mapper().readValue(raw, Map.class);
            return parsed != null ? new LinkedHashMap<>(parsed) : new LinkedHashMap<>();
        } catch (Exception ignored) {
            return new LinkedHashMap<>();
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> firstMap(Map<String, Object> root, String... keys) {
        if (root == null) return Collections.emptyMap();
        for (String k : keys) {
            Object v = root.get(k);
            if (v instanceof Map<?, ?>) {
                return (Map<String, Object>) v;
            }
        }
        return Collections.emptyMap();
    }

    private static int intFromMap(Map<String, Object> map, String key, int def) {
        if (map == null || !map.containsKey(key) || map.get(key) == null) return def;
        Object v = map.get(key);
        if (v instanceof Number) return ((Number) v).intValue();
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException ex) {
            return def;
        }
    }
}
