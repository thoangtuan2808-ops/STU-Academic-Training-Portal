package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC DAO for all 8 Master Data tables & Curriculum versions (UC-13..UC-18 | API-034..046):
 * KHOA, NGANH, LOP_HANH_CHINH, PHONG_HOC, NAM_HOC_HOC_KY, MON_HOC,
 * CHUONG_TRINH_KHUNG, CT_CHUONG_TRINH_KHUNG, DANH_MUC_CHUNG_CHI.
 * Zero physical DELETE statements (BR-22).
 */
public class MasterDataDao {

    private static volatile MasterDataDao instance;

    public static MasterDataDao getInstance() {
        if (instance == null) {
            synchronized (MasterDataDao.class) {
                if (instance == null) {
                    instance = new MasterDataDao();
                }
            }
        }
        return instance;
    }

    // ==================== 1. KHOA (API-034) ====================

    public List<Map<String, Object>> listFaculties(String trangThai, String keyword) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT MaKhoa, MaSoKhoa, TenKhoa, DienThoai, EmailKhoa, TrangThai FROM dbo.KHOA WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai)) {
            sql.append(" AND TrangThai = ? ");
            params.add(trangThai.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (MaKhoa LIKE ? OR TenKhoa LIKE ? OR MaSoKhoa LIKE ?) ");
            String p = "%" + keyword.trim() + "%";
            params.add(p); params.add(p); params.add(p);
        }
        sql.append(" ORDER BY MaKhoa ASC");
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapFaculty(rs));
            }
        }
        return out;
    }

    public Map<String, Object> findFacultyById(Connection conn, String maKhoa) throws SQLException {
        String sql = "SELECT MaKhoa, MaSoKhoa, TenKhoa, DienThoai, EmailKhoa, TrangThai FROM dbo.KHOA WHERE MaKhoa = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maKhoa);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapFaculty(rs) : null;
            }
        }
    }

    public boolean maSoKhoaExists(Connection conn, String maSoKhoa, String excludeMaKhoa) throws SQLException {
        String sql = excludeMaKhoa == null
                ? "SELECT TOP (1) 1 FROM dbo.KHOA WHERE MaSoKhoa = ?"
                : "SELECT TOP (1) 1 FROM dbo.KHOA WHERE MaSoKhoa = ? AND MaKhoa <> ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSoKhoa);
            if (excludeMaKhoa != null) ps.setString(2, excludeMaKhoa);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    public void insertFaculty(Connection conn, String maKhoa, String maSoKhoa, String tenKhoa,
                              String dienThoai, String emailKhoa) throws SQLException {
        String sql = "INSERT INTO dbo.KHOA (MaKhoa, MaSoKhoa, TenKhoa, DienThoai, EmailKhoa, TrangThai) "
                + "VALUES (?, ?, ?, ?, ?, N'Đang áp dụng')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maKhoa);
            ps.setString(2, maSoKhoa);
            ps.setNString(3, tenKhoa);
            setNullableString(ps, 4, dienThoai);
            setNullableString(ps, 5, emailKhoa);
            ps.executeUpdate();
        }
    }

    public void updateFaculty(Connection conn, String maKhoa, String maSoKhoa, String tenKhoa,
                              String dienThoai, String emailKhoa, String trangThai) throws SQLException {
        String sql = "UPDATE dbo.KHOA SET MaSoKhoa = ?, TenKhoa = ?, DienThoai = ?, EmailKhoa = ?, TrangThai = ? WHERE MaKhoa = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSoKhoa);
            ps.setNString(2, tenKhoa);
            setNullableString(ps, 3, dienThoai);
            setNullableString(ps, 4, emailKhoa);
            ps.setNString(5, trangThai);
            ps.setString(6, maKhoa);
            ps.executeUpdate();
        }
    }

    // ==================== 2. NGANH (API-035) ====================

    public List<Map<String, Object>> listMajors(String maKhoa, String trangThai, String keyword) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT n.MaNganh, n.MaKhoa, k.TenKhoa, n.TenNganh, n.BacHeDaoTao, n.KyHieuBacHe, "
                        + "n.ThoiGianDaoTaoToiDa, n.TrangThai "
                        + "FROM dbo.NGANH n INNER JOIN dbo.KHOA k ON k.MaKhoa = n.MaKhoa WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (maKhoa != null && !maKhoa.isBlank() && !"ALL".equalsIgnoreCase(maKhoa)) {
            sql.append(" AND n.MaKhoa = ? ");
            params.add(maKhoa.trim());
        }
        if (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai)) {
            sql.append(" AND n.TrangThai = ? ");
            params.add(trangThai.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (n.MaNganh LIKE ? OR n.TenNganh LIKE ?) ");
            String p = "%" + keyword.trim() + "%";
            params.add(p); params.add(p);
        }
        sql.append(" ORDER BY n.MaNganh ASC");
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapMajor(rs));
            }
        }
        return out;
    }

    public Map<String, Object> findMajorById(Connection conn, String maNganh) throws SQLException {
        String sql = "SELECT n.MaNganh, n.MaKhoa, k.TenKhoa, n.TenNganh, n.BacHeDaoTao, n.KyHieuBacHe, "
                + "n.ThoiGianDaoTaoToiDa, n.TrangThai "
                + "FROM dbo.NGANH n INNER JOIN dbo.KHOA k ON k.MaKhoa = n.MaKhoa WHERE n.MaNganh = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maNganh);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapMajor(rs) : null;
            }
        }
    }

    public void insertMajor(Connection conn, String maNganh, String maKhoa, String tenNganh,
                            String bacHeDaoTao, String kyHieuBacHe, BigDecimal thoiGianToiDa) throws SQLException {
        String sql = "INSERT INTO dbo.NGANH (MaNganh, MaKhoa, TenNganh, BacHeDaoTao, KyHieuBacHe, ThoiGianDaoTaoToiDa, TrangThai) "
                + "VALUES (?, ?, ?, ?, ?, ?, N'Đang áp dụng')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maNganh);
            ps.setString(2, maKhoa);
            ps.setNString(3, tenNganh);
            ps.setNString(4, bacHeDaoTao);
            ps.setString(5, kyHieuBacHe);
            ps.setBigDecimal(6, thoiGianToiDa);
            ps.executeUpdate();
        }
    }

    public void updateMajor(Connection conn, String maNganh, String maKhoa, String tenNganh,
                            String bacHeDaoTao, String kyHieuBacHe, BigDecimal thoiGianToiDa,
                            String trangThai) throws SQLException {
        String sql = "UPDATE dbo.NGANH SET MaKhoa = ?, TenNganh = ?, BacHeDaoTao = ?, KyHieuBacHe = ?, "
                + "ThoiGianDaoTaoToiDa = ?, TrangThai = ? WHERE MaNganh = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maKhoa);
            ps.setNString(2, tenNganh);
            ps.setNString(3, bacHeDaoTao);
            ps.setString(4, kyHieuBacHe);
            ps.setBigDecimal(5, thoiGianToiDa);
            ps.setNString(6, trangThai);
            ps.setString(7, maNganh);
            ps.executeUpdate();
        }
    }

    // ==================== 3. LOP_HANH_CHINH & CVHT TRANSFER (API-036, API-037) ====================

    public List<Map<String, Object>> listAdminClasses(String maKhoa, String maNganh, String nienKhoa,
                                                      String trangThai, String keyword) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT lhc.MaLopHC, lhc.TenLopHC, lhc.MaNganh, n.TenNganh, n.MaKhoa, lhc.NienKhoa, "
                        + "lhc.MaCVHT, COALESCE(gv.HoTen, '') AS TenCVHT, lhc.NgayHieuLucCVHT, lhc.TrangThai "
                        + "FROM dbo.LOP_HANH_CHINH lhc "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                        + "LEFT JOIN dbo.GIANG_VIEN gv ON gv.MaGV = lhc.MaCVHT WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (maKhoa != null && !maKhoa.isBlank() && !"ALL".equalsIgnoreCase(maKhoa)) {
            sql.append(" AND n.MaKhoa = ? ");
            params.add(maKhoa.trim());
        }
        if (maNganh != null && !maNganh.isBlank() && !"ALL".equalsIgnoreCase(maNganh)) {
            sql.append(" AND lhc.MaNganh = ? ");
            params.add(maNganh.trim());
        }
        if (nienKhoa != null && !nienKhoa.isBlank() && !"ALL".equalsIgnoreCase(nienKhoa)) {
            sql.append(" AND lhc.NienKhoa = ? ");
            params.add(nienKhoa.trim());
        }
        if (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai)) {
            sql.append(" AND lhc.TrangThai = ? ");
            params.add(trangThai.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (lhc.MaLopHC LIKE ? OR lhc.TenLopHC LIKE ? OR gv.HoTen LIKE ?) ");
            String p = "%" + keyword.trim() + "%";
            params.add(p); params.add(p); params.add(p);
        }
        sql.append(" ORDER BY lhc.NienKhoa DESC, lhc.MaLopHC ASC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapAdminClass(rs));
            }
        }
        return out;
    }

    public Map<String, Object> findAdminClassById(Connection conn, String maLopHC) throws SQLException {
        String sql = "SELECT lhc.MaLopHC, lhc.TenLopHC, lhc.MaNganh, n.TenNganh, n.MaKhoa, lhc.NienKhoa, "
                + "lhc.MaCVHT, COALESCE(gv.HoTen, '') AS TenCVHT, lhc.NgayHieuLucCVHT, lhc.TrangThai "
                + "FROM dbo.LOP_HANH_CHINH lhc "
                + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                + "LEFT JOIN dbo.GIANG_VIEN gv ON gv.MaGV = lhc.MaCVHT WHERE lhc.MaLopHC = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLopHC);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapAdminClass(rs) : null;
            }
        }
    }

    public void insertAdminClass(Connection conn, String maLopHC, String maNganh, String maCVHT,
                                 String tenLopHC, String nienKhoa, LocalDate ngayHieuLuc) throws SQLException {
        String sql = "INSERT INTO dbo.LOP_HANH_CHINH (MaLopHC, MaNganh, MaCVHT, TenLopHC, NienKhoa, NgayHieuLucCVHT, TrangThai) "
                + "VALUES (?, ?, ?, ?, ?, ?, N'Đang hoạt động')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLopHC);
            ps.setString(2, maNganh);
            setNullableString(ps, 3, maCVHT);
            ps.setNString(4, tenLopHC);
            ps.setString(5, nienKhoa);
            if (ngayHieuLuc == null) ps.setNull(6, Types.DATE);
            else ps.setDate(6, Date.valueOf(ngayHieuLuc));
            ps.executeUpdate();
        }
    }

    public void updateAdminClass(Connection conn, String maLopHC, String maNganh, String tenLopHC,
                                 String nienKhoa, String trangThai) throws SQLException {
        String sql = "UPDATE dbo.LOP_HANH_CHINH SET MaNganh = ?, TenLopHC = ?, NienKhoa = ?, TrangThai = ? WHERE MaLopHC = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maNganh);
            ps.setNString(2, tenLopHC);
            ps.setString(3, nienKhoa);
            ps.setNString(4, trangThai);
            ps.setString(5, maLopHC);
            ps.executeUpdate();
        }
    }

    public void updateAdminClassAdvisor(Connection conn, String maLopHC, String maCVHTMoi, LocalDate ngayHieuLuc)
            throws SQLException {
        String sql = "UPDATE dbo.LOP_HANH_CHINH SET MaCVHT = ?, NgayHieuLucCVHT = ? WHERE MaLopHC = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maCVHTMoi);
            ps.setDate(2, Date.valueOf(ngayHieuLuc));
            ps.setString(3, maLopHC);
            ps.executeUpdate();
        }
    }

    /**
     * Ensures the lecturer holds active ROLE_CVHT in TAI_KHOAN_VAI_TRO (UC-14 / API-037).
     * @return true if ROLE_CVHT was newly inserted or re-activated
     */
    public boolean ensureAccountHasActiveRole(Connection conn, String maTaiKhoan, String maRole) throws SQLException {
        String checkSql = "SELECT TrangThai FROM dbo.TAI_KHOAN_VAI_TRO WHERE MaTaiKhoan = ? AND MaRole = ?";
        String existingStatus = null;
        try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
            ps.setString(1, maTaiKhoan);
            ps.setString(2, maRole);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    existingStatus = rs.getNString("TrangThai");
                }
            }
        }
        if ("Đang áp dụng".equals(existingStatus)) {
            return false;
        }
        if (existingStatus != null) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE dbo.TAI_KHOAN_VAI_TRO SET TrangThai = N'Đang áp dụng', NgayGanVaiTro = ? WHERE MaTaiKhoan = ? AND MaRole = ?")) {
                ps.setTimestamp(1, TimeUtil.nowTimestamp());
                ps.setString(2, maTaiKhoan);
                ps.setString(3, maRole);
                ps.executeUpdate();
            }
            return true;
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO dbo.TAI_KHOAN_VAI_TRO (MaTaiKhoan, MaRole, NgayGanVaiTro, TrangThai) VALUES (?, ?, ?, N'Đang áp dụng')")) {
            ps.setString(1, maTaiKhoan);
            ps.setString(2, maRole);
            ps.setTimestamp(3, TimeUtil.nowTimestamp());
            ps.executeUpdate();
        }
        return true;
    }

    /**
     * Auto-transfers all pending Level-2 DRL forms ('Chờ CVHT duyệt') of students in maLopHC to the new advisor (AC-18).
     */
    public int transferPendingDrlFormsToNewAdvisor(Connection conn, String maLopHC, String maCVHTMoi) throws SQLException {
        String sql = "UPDATE drl SET drl.MaCVHT = ? "
                + "FROM dbo.PHIEU_DIEM_REN_LUYEN drl "
                + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = drl.MaSV "
                + "WHERE sv.MaLopHC = ? AND drl.TrangThaiDRL = N'Chờ CVHT duyệt'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maCVHTMoi);
            ps.setString(2, maLopHC);
            return ps.executeUpdate();
        }
    }

    // ==================== 4. PHONG_HOC (API-038) ====================

    public List<Map<String, Object>> listRooms(String loaiPhong, String trangThai, String keyword) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT MaPhong, TenPhong, SucChuaToiDa, LoaiPhong, TrangThai FROM dbo.PHONG_HOC WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (loaiPhong != null && !loaiPhong.isBlank() && !"ALL".equalsIgnoreCase(loaiPhong)) {
            sql.append(" AND LoaiPhong = ? ");
            params.add(loaiPhong.trim());
        }
        if (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai)) {
            sql.append(" AND TrangThai = ? ");
            params.add(trangThai.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (MaPhong LIKE ? OR TenPhong LIKE ?) ");
            String p = "%" + keyword.trim() + "%";
            params.add(p); params.add(p);
        }
        sql.append(" ORDER BY MaPhong ASC");
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapRoom(rs));
            }
        }
        return out;
    }

    public Map<String, Object> findRoomById(Connection conn, String maPhong) throws SQLException {
        String sql = "SELECT MaPhong, TenPhong, SucChuaToiDa, LoaiPhong, TrangThai FROM dbo.PHONG_HOC WHERE MaPhong = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maPhong);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRoom(rs) : null;
            }
        }
    }

    public int findMaxOpenSectionCapacityForRoom(Connection conn, String maPhong) throws SQLException {
        String sql = "SELECT ISNULL(MAX(SiSoToiDa), 0) FROM dbo.LOP_HOC_PHAN "
                + "WHERE MaPhong = ? AND TrangThaiLHP NOT IN (N'Đã hủy', N'Đã khóa điểm')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maPhong);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public void insertRoom(Connection conn, String maPhong, String tenPhong, int sucChua, String loaiPhong)
            throws SQLException {
        String sql = "INSERT INTO dbo.PHONG_HOC (MaPhong, TenPhong, SucChuaToiDa, LoaiPhong, TrangThai) "
                + "VALUES (?, ?, ?, ?, N'Đang sử dụng')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maPhong);
            ps.setNString(2, tenPhong);
            ps.setInt(3, sucChua);
            ps.setNString(4, loaiPhong);
            ps.executeUpdate();
        }
    }

    public void updateRoom(Connection conn, String maPhong, String tenPhong, int sucChua,
                           String loaiPhong, String trangThai) throws SQLException {
        String sql = "UPDATE dbo.PHONG_HOC SET TenPhong = ?, SucChuaToiDa = ?, LoaiPhong = ?, TrangThai = ? WHERE MaPhong = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, tenPhong);
            ps.setInt(2, sucChua);
            ps.setNString(3, loaiPhong);
            ps.setNString(4, trangThai);
            ps.setString(5, maPhong);
            ps.executeUpdate();
        }
    }

    // ==================== 5. MON_HOC & SYLLABUS (API-040, API-041) ====================

    public List<Map<String, Object>> listCourses(String maKhoa, String trangThai, String keyword) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT m.MaMonHoc, m.MaKhoa, k.TenKhoa, m.TenMonHoc, m.SoTinChi, m.SoTietLT, m.SoTietTH, "
                        + "m.HeSoHocPhi, m.TyTrongQT_GK_CK, m.FileDeCuongPDF, m.TrangThai "
                        + "FROM dbo.MON_HOC m INNER JOIN dbo.KHOA k ON k.MaKhoa = m.MaKhoa WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (maKhoa != null && !maKhoa.isBlank() && !"ALL".equalsIgnoreCase(maKhoa)) {
            sql.append(" AND m.MaKhoa = ? ");
            params.add(maKhoa.trim());
        }
        if (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai)) {
            sql.append(" AND m.TrangThai = ? ");
            params.add(trangThai.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (m.MaMonHoc LIKE ? OR m.TenMonHoc LIKE ?) ");
            String p = "%" + keyword.trim() + "%";
            params.add(p); params.add(p);
        }
        sql.append(" ORDER BY m.MaMonHoc ASC");
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapCourse(rs));
            }
        }
        return out;
    }

    public Map<String, Object> findCourseById(Connection conn, String maMonHoc) throws SQLException {
        String sql = "SELECT m.MaMonHoc, m.MaKhoa, k.TenKhoa, m.TenMonHoc, m.SoTinChi, m.SoTietLT, m.SoTietTH, "
                + "m.HeSoHocPhi, m.TyTrongQT_GK_CK, m.FileDeCuongPDF, m.TrangThai "
                + "FROM dbo.MON_HOC m INNER JOIN dbo.KHOA k ON k.MaKhoa = m.MaKhoa WHERE m.MaMonHoc = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maMonHoc);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapCourse(rs) : null;
            }
        }
    }

    public boolean hasActiveSectionsWithGradesForCourse(Connection conn, String maMonHoc) throws SQLException {
        String sql = "SELECT TOP (1) 1 "
                + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                + "WHERE lhp.MaMonHoc = ? "
                + "  AND lhp.TrangThaiLHP IN (N'Đang học', N'Chờ điểm thi') "
                + "  AND (dk.DiemQT IS NOT NULL OR dk.DiemGK IS NOT NULL OR dk.DiemCK IS NOT NULL)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maMonHoc);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void insertCourse(Connection conn, String maMonHoc, String maKhoa, String tenMonHoc,
                             int soTinChi, int soTietLT, int soTietTH, BigDecimal heSoHocPhi,
                             String tyTrong, String fileDeCuong) throws SQLException {
        String sql = "INSERT INTO dbo.MON_HOC "
                + "(MaMonHoc, MaKhoa, TenMonHoc, SoTinChi, SoTietLT, SoTietTH, HeSoHocPhi, TyTrongQT_GK_CK, FileDeCuongPDF, TrangThai) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, N'Đang áp dụng')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maMonHoc);
            ps.setString(2, maKhoa);
            ps.setNString(3, tenMonHoc);
            ps.setInt(4, soTinChi);
            ps.setInt(5, soTietLT);
            ps.setInt(6, soTietTH);
            ps.setBigDecimal(7, heSoHocPhi);
            ps.setString(8, tyTrong);
            setNullableString(ps, 9, fileDeCuong);
            ps.executeUpdate();
        }
    }

    public void updateCourse(Connection conn, String maMonHoc, String maKhoa, String tenMonHoc,
                             int soTinChi, int soTietLT, int soTietTH, BigDecimal heSoHocPhi,
                             String tyTrong, String fileDeCuong, String trangThai) throws SQLException {
        String sql = "UPDATE dbo.MON_HOC SET MaKhoa = ?, TenMonHoc = ?, SoTinChi = ?, SoTietLT = ?, SoTietTH = ?, "
                + "HeSoHocPhi = ?, TyTrongQT_GK_CK = ?, FileDeCuongPDF = ?, TrangThai = ? WHERE MaMonHoc = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maKhoa);
            ps.setNString(2, tenMonHoc);
            ps.setInt(3, soTinChi);
            ps.setInt(4, soTietLT);
            ps.setInt(5, soTietTH);
            ps.setBigDecimal(6, heSoHocPhi);
            ps.setString(7, tyTrong);
            setNullableString(ps, 8, fileDeCuong);
            ps.setNString(9, trangThai);
            ps.setString(10, maMonHoc);
            ps.executeUpdate();
        }
    }

    public void updateCourseSyllabusAndWeights(Connection conn, String maMonHoc, String tyTrong, String fileDeCuong)
            throws SQLException {
        String sql = "UPDATE dbo.MON_HOC SET TyTrongQT_GK_CK = ?, FileDeCuongPDF = ? WHERE MaMonHoc = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tyTrong);
            setNullableString(ps, 2, fileDeCuong);
            ps.setString(3, maMonHoc);
            ps.executeUpdate();
        }
    }

    // ==================== 6. CHUONG_TRINH_KHUNG & CT_CTK (API-042, API-043, API-044) ====================

    public List<Map<String, Object>> listCurricula(String maNganh, String nienKhoa) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT c.MaCTK, c.MaNganh, n.TenNganh, c.NienKhoaApDung, c.PhienBan, c.TongTinChiChuan, "
                        + "c.TyLeTinChiTienTN, c.SoTinChiNoToiDaTienTN, c.CPA_ToiThieuTienTN, c.CPA_ToiThieuTN, "
                        + "c.SoNgayCTXH_ToiThieu, c.TrangThai, "
                        + "(SELECT COUNT(*) FROM dbo.SINH_VIEN sv WHERE sv.MaCTK = c.MaCTK) AS SoSinhVienDangHoc "
                        + "FROM dbo.CHUONG_TRINH_KHUNG c "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = c.MaNganh WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (maNganh != null && !maNganh.isBlank() && !"ALL".equalsIgnoreCase(maNganh)) {
            sql.append(" AND c.MaNganh = ? ");
            params.add(maNganh.trim());
        }
        if (nienKhoa != null && !nienKhoa.isBlank() && !"ALL".equalsIgnoreCase(nienKhoa)) {
            sql.append(" AND c.NienKhoaApDung = ? ");
            params.add(nienKhoa.trim());
        }
        sql.append(" ORDER BY c.NienKhoaApDung DESC, c.MaCTK ASC");

        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> ctk = mapCurriculum(rs);
                    ctk.put("courses", listCurriculumCourses(conn, rs.getString("MaCTK")));
                    list.add(ctk);
                }
            }
        }
        return list;
    }

    public Map<String, Object> findCurriculumById(Connection conn, String maCTK) throws SQLException {
        String sql = "SELECT c.MaCTK, c.MaNganh, n.TenNganh, c.NienKhoaApDung, c.PhienBan, c.TongTinChiChuan, "
                + "c.TyLeTinChiTienTN, c.SoTinChiNoToiDaTienTN, c.CPA_ToiThieuTienTN, c.CPA_ToiThieuTN, "
                + "c.SoNgayCTXH_ToiThieu, c.TrangThai, "
                + "(SELECT COUNT(*) FROM dbo.SINH_VIEN sv WHERE sv.MaCTK = c.MaCTK) AS SoSinhVienDangHoc "
                + "FROM dbo.CHUONG_TRINH_KHUNG c "
                + "INNER JOIN dbo.NGANH n ON n.MaNganh = c.MaNganh WHERE c.MaCTK = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maCTK);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Map<String, Object> ctk = mapCurriculum(rs);
                ctk.put("courses", listCurriculumCourses(conn, maCTK));
                return ctk;
            }
        }
    }

    public int countStudentsUsingCurriculum(Connection conn, String maCTK) throws SQLException {
        String sql = "SELECT COUNT(*) FROM dbo.SINH_VIEN WHERE MaCTK = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maCTK);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public boolean curriculumVersionTupleExists(Connection conn, String maNganh, String nienKhoa,
                                                String phienBan, String excludeMaCTK) throws SQLException {
        String sql = excludeMaCTK == null
                ? "SELECT TOP (1) 1 FROM dbo.CHUONG_TRINH_KHUNG WHERE MaNganh = ? AND NienKhoaApDung = ? AND PhienBan = ?"
                : "SELECT TOP (1) 1 FROM dbo.CHUONG_TRINH_KHUNG WHERE MaNganh = ? AND NienKhoaApDung = ? AND PhienBan = ? AND MaCTK <> ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maNganh);
            ps.setString(2, nienKhoa);
            ps.setString(3, phienBan);
            if (excludeMaCTK != null) ps.setString(4, excludeMaCTK);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    public void insertCurriculum(Connection conn, String maCTK, String maNganh, String nienKhoa, String phienBan,
                                 int tongTinChiChuan, int tyLeTienTN, int soTCNoTienTN,
                                 BigDecimal cpaTienTN, BigDecimal cpaTN, BigDecimal soNgayCtxh,
                                 String trangThai) throws SQLException {
        String sql = "INSERT INTO dbo.CHUONG_TRINH_KHUNG "
                + "(MaCTK, MaNganh, NienKhoaApDung, PhienBan, TongTinChiChuan, TyLeTinChiTienTN, "
                + "SoTinChiNoToiDaTienTN, CPA_ToiThieuTienTN, CPA_ToiThieuTN, SoNgayCTXH_ToiThieu, TrangThai) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maCTK);
            ps.setString(2, maNganh);
            ps.setString(3, nienKhoa);
            ps.setString(4, phienBan);
            ps.setInt(5, tongTinChiChuan);
            ps.setInt(6, tyLeTienTN);
            ps.setInt(7, soTCNoTienTN);
            ps.setBigDecimal(8, cpaTienTN);
            ps.setBigDecimal(9, cpaTN);
            ps.setBigDecimal(10, soNgayCtxh);
            ps.setNString(11, trangThai);
            ps.executeUpdate();
        }
    }

    public void updateCurriculum(Connection conn, String maCTK, int tongTinChiChuan, int tyLeTienTN,
                                 int soTCNoTienTN, BigDecimal cpaTienTN, BigDecimal cpaTN,
                                 BigDecimal soNgayCtxh, String trangThai) throws SQLException {
        String sql = "UPDATE dbo.CHUONG_TRINH_KHUNG SET TongTinChiChuan = ?, TyLeTinChiTienTN = ?, "
                + "SoTinChiNoToiDaTienTN = ?, CPA_ToiThieuTienTN = ?, CPA_ToiThieuTN = ?, "
                + "SoNgayCTXH_ToiThieu = ?, TrangThai = ? WHERE MaCTK = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, tongTinChiChuan);
            ps.setInt(2, tyLeTienTN);
            ps.setInt(3, soTCNoTienTN);
            ps.setBigDecimal(4, cpaTienTN);
            ps.setBigDecimal(5, cpaTN);
            ps.setBigDecimal(6, soNgayCtxh);
            ps.setNString(7, trangThai);
            ps.setString(8, maCTK);
            ps.executeUpdate();
        }
    }

    public void upsertCurriculumCourse(Connection conn, String maCTK, String maMonHoc, int hocKyDuKien,
                                       String loaiHocPhan, boolean coTienQuyetKL, boolean coMonThayTheTN)
            throws SQLException {
        String upd = "UPDATE dbo.CT_CHUONG_TRINH_KHUNG "
                + "SET HocKyDuKien = ?, LoaiHocPhan = ?, CoTienQuyetKL = ?, CoMonThayTheTN = ? "
                + "WHERE MaCTK = ? AND MaMonHoc = ?";
        try (PreparedStatement ps = conn.prepareStatement(upd)) {
            ps.setInt(1, hocKyDuKien);
            ps.setNString(2, loaiHocPhan);
            ps.setBoolean(3, coTienQuyetKL);
            ps.setBoolean(4, coMonThayTheTN);
            ps.setString(5, maCTK);
            ps.setString(6, maMonHoc);
            if (ps.executeUpdate() > 0) {
                return;
            }
        }
        String ins = "INSERT INTO dbo.CT_CHUONG_TRINH_KHUNG "
                + "(MaCTK, MaMonHoc, HocKyDuKien, LoaiHocPhan, CoTienQuyetKL, CoMonThayTheTN) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(ins)) {
            ps.setString(1, maCTK);
            ps.setString(2, maMonHoc);
            ps.setInt(3, hocKyDuKien);
            ps.setNString(4, loaiHocPhan);
            ps.setBoolean(5, coTienQuyetKL);
            ps.setBoolean(6, coMonThayTheTN);
            ps.executeUpdate();
        }
    }

    public List<Map<String, Object>> listCurriculumCourses(Connection conn, String maCTK) throws SQLException {
        String sql = "SELECT ct.MaCTK, ct.MaMonHoc, m.TenMonHoc, m.SoTinChi, m.SoTietLT, m.SoTietTH, m.HeSoHocPhi, "
                + "m.TyTrongQT_GK_CK, m.FileDeCuongPDF, ct.HocKyDuKien, ct.LoaiHocPhan, ct.CoTienQuyetKL, ct.CoMonThayTheTN "
                + "FROM dbo.CT_CHUONG_TRINH_KHUNG ct "
                + "INNER JOIN dbo.MON_HOC m ON m.MaMonHoc = ct.MaMonHoc "
                + "WHERE ct.MaCTK = ? ORDER BY ct.HocKyDuKien ASC, ct.MaMonHoc ASC";
        List<Map<String, Object>> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maCTK);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    String pdf = rs.getString("FileDeCuongPDF");
                    m.put("maCTK", rs.getString("MaCTK"));
                    m.put("maMonHoc", rs.getString("MaMonHoc"));
                    m.put("tenMonHoc", rs.getNString("TenMonHoc"));
                    m.put("soTinChi", rs.getInt("SoTinChi"));
                    m.put("soTietLT", rs.getInt("SoTietLT"));
                    m.put("soTietTH", rs.getInt("SoTietTH"));
                    m.put("heSoHocPhi", rs.getBigDecimal("HeSoHocPhi"));
                    m.put("tyTrongQT_GK_CK", rs.getString("TyTrongQT_GK_CK"));
                    m.put("fileDeCuongPDF", pdf);
                    m.put("fileDeCuongUrl", pdf == null ? null : "/api/v1/files/" + pdf);
                    m.put("hocKyDuKien", rs.getInt("HocKyDuKien"));
                    m.put("loaiHocPhan", rs.getNString("LoaiHocPhan"));
                    m.put("coTienQuyetKL", rs.getBoolean("CoTienQuyetKL"));
                    m.put("coMonThayTheTN", rs.getBoolean("CoMonThayTheTN"));
                    list.add(m);
                }
            }
        }
        return list;
    }

    public int cloneCurriculumCourses(Connection conn, String sourceMaCTK, String newMaCTK) throws SQLException {
        String sql = "INSERT INTO dbo.CT_CHUONG_TRINH_KHUNG (MaCTK, MaMonHoc, HocKyDuKien, LoaiHocPhan, CoTienQuyetKL, CoMonThayTheTN) "
                + "SELECT ?, MaMonHoc, HocKyDuKien, LoaiHocPhan, CoTienQuyetKL, CoMonThayTheTN "
                + "FROM dbo.CT_CHUONG_TRINH_KHUNG WHERE MaCTK = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newMaCTK);
            ps.setString(2, sourceMaCTK);
            return ps.executeUpdate();
        }
    }

    public Map<String, Object> loadStudentCurriculumProgress(String maSV) throws SQLException {
        try (Connection conn = DataSourceProvider.getConnection()) {
            Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
            if (sv == null) return null;

            String maCTK = String.valueOf(sv.get("maCTK"));
            Map<String, Object> ctk = findCurriculumById(conn, maCTK);
            if (ctk == null) return null;

            // Best locked grades per MaMonHoc
            Map<String, Map<String, Object>> bestGrades = new LinkedHashMap<>();
            String gradeSql = "SELECT lhp.MaMonHoc, dk.DiemTK_He10, dk.DiemChu, dk.DiemHe4 "
                    + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                    + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                    + "WHERE dk.MaSV = ? AND dk.CoKhoaDiem = 1 AND dk.TrangThaiDK = N'Đã đăng ký'";
            try (PreparedStatement ps = conn.prepareStatement(gradeSql)) {
                ps.setString(1, maSV);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String mon = rs.getString("MaMonHoc");
                        BigDecimal tk = rs.getBigDecimal("DiemTK_He10");
                        String chu = rs.getString("DiemChu");
                        BigDecimal he4 = rs.getBigDecimal("DiemHe4");
                        Map<String, Object> prev = bestGrades.get(mon);
                        BigDecimal prevTk = prev == null ? null : (BigDecimal) prev.get("diemTK");
                        if (prev == null || (tk != null && (prevTk == null || tk.compareTo(prevTk) > 0))) {
                            Map<String, Object> g = new LinkedHashMap<>();
                            g.put("diemTK", tk);
                            g.put("diemChu", chu);
                            g.put("diemHe4", he4);
                            bestGrades.put(mon, g);
                        }
                    }
                }
            }

            // Currently registered (unlocked) courses
            java.util.Set<String> inProgressCourses = new java.util.HashSet<>();
            String curSql = "SELECT DISTINCT lhp.MaMonHoc "
                    + "FROM dbo.DANG_KY_VA_KET_QUA_HOC_TAP dk "
                    + "INNER JOIN dbo.LOP_HOC_PHAN lhp ON lhp.MaLHP = dk.MaLHP "
                    + "WHERE dk.MaSV = ? AND dk.TrangThaiDK = N'Đã đăng ký' AND dk.CoKhoaDiem = 0 "
                    + "  AND lhp.TrangThaiLHP <> N'Đã hủy'";
            try (PreparedStatement ps = conn.prepareStatement(curSql)) {
                ps.setString(1, maSV);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) inProgressCourses.add(rs.getString("MaMonHoc"));
                }
            }

            // Thesis status for KLTN courses (e.g. CS499)
            Map<String, Object> bestThesis = null;
            boolean hasAnyThesis = false;
            String thesisSql = "SELECT DiemTongKetKL, DiemChu, DiemHe4, TrangThaiKhoaLuan FROM dbo.DANG_KY_KHOA_LUAN WHERE MaSV = ?";
            try (PreparedStatement ps = conn.prepareStatement(thesisSql)) {
                ps.setString(1, maSV);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        hasAnyThesis = true;
                        if ("Đã khóa điểm bảo vệ".equals(rs.getNString("TrangThaiKhoaLuan"))) {
                            BigDecimal tk = rs.getBigDecimal("DiemTongKetKL");
                            BigDecimal he4 = rs.getBigDecimal("DiemHe4");
                            if (he4 != null && he4.compareTo(BigDecimal.ONE) >= 0) {
                                Map<String, Object> t = new LinkedHashMap<>();
                                t.put("diemTK", tk);
                                t.put("diemChu", rs.getString("DiemChu"));
                                t.put("diemHe4", he4);
                                bestThesis = t;
                            }
                        }
                    }
                }
            }

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> courses = (List<Map<String, Object>>) ctk.get("courses");
            for (Map<String, Object> c : courses) {
                // Portal 1 friendly aliases alongside FRS keys
                c.put("tyTrong", c.get("tyTrongQT_GK_CK"));
                c.put("fileDeCuong", c.get("fileDeCuongPDF"));
                String mon = String.valueOf(c.get("maMonHoc"));
                Map<String, Object> g = bestGrades.get(mon);
                if ("CS499".equalsIgnoreCase(mon) && bestThesis != null) {
                    c.put("trangThaiSV", "Đã đạt");
                    c.put("diemTK", bestThesis.get("diemTK"));
                    c.put("diemChu", bestThesis.get("diemChu"));
                    c.put("diemHe4", bestThesis.get("diemHe4"));
                } else if ("CS499".equalsIgnoreCase(mon) && hasAnyThesis && g == null) {
                    c.put("trangThaiSV", "Đang thực hiện");
                    c.put("diemTK", null);
                    c.put("diemChu", null);
                    c.put("diemHe4", null);
                } else if (g != null) {
                    BigDecimal he4 = (BigDecimal) g.get("diemHe4");
                    boolean passed = he4 != null && he4.compareTo(BigDecimal.ONE) >= 0;
                    c.put("trangThaiSV", passed ? "Đã đạt" : "Chưa đạt (Nợ môn F)");
                    c.put("diemTK", g.get("diemTK"));
                    c.put("diemChu", g.get("diemChu"));
                    c.put("diemHe4", he4);
                } else if (inProgressCourses.contains(mon)) {
                    c.put("trangThaiSV", "Đang đăng ký");
                    c.put("diemTK", null);
                    c.put("diemChu", null);
                    c.put("diemHe4", null);
                } else {
                    c.put("trangThaiSV", "Chưa học");
                    c.put("diemTK", null);
                    c.put("diemChu", null);
                    c.put("diemHe4", null);
                }
            }

            ctk.put("tinChiTichLuy", sv.get("tinChiTichLuy"));
            ctk.put("cpaToanKhoa", sv.get("cpaToanKhoa"));
            ctk.put("tongNgayCTXH", sv.get("tongNgayCTXH"));
            return ctk;
        }
    }

    // ==================== 7. NAM_HOC_HOC_KY & HOLIDAYS (API-039, API-045) ====================

    public List<Map<String, Object>> listSemesters() throws SQLException {
        String sql = "SELECT MaHocKy, NamHoc, NgayBatDau, NgayKetThuc, LoaiKy, MocDKHP_DRL_JSON, "
                + "NgayChotSoDK, NgayHanChotHocPhi, DonGiaTinChi, PhiBHYT, PhiBHTN_TuNguyen, "
                + "DonGiaCoiThi, DinhMucThuLaoJSON, LichNghiLeJSON, TrangThaiDotDK "
                + "FROM dbo.NAM_HOC_HOC_KY ORDER BY NgayBatDau DESC, MaHocKy DESC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(mapSemester(rs));
        }
        return out;
    }

    public Map<String, Object> findSemesterById(Connection conn, String maHocKy) throws SQLException {
        String sql = "SELECT MaHocKy, NamHoc, NgayBatDau, NgayKetThuc, LoaiKy, MocDKHP_DRL_JSON, "
                + "NgayChotSoDK, NgayHanChotHocPhi, DonGiaTinChi, PhiBHYT, PhiBHTN_TuNguyen, "
                + "DonGiaCoiThi, DinhMucThuLaoJSON, LichNghiLeJSON, TrangThaiDotDK "
                + "FROM dbo.NAM_HOC_HOC_KY WHERE MaHocKy = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapSemester(rs) : null;
            }
        }
    }

    public Map<String, Object> findSemesterById(String maHocKy) throws SQLException {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return findSemesterById(conn, maHocKy);
        }
    }

    public void insertSemester(Connection conn, String maHocKy, String namHoc, LocalDate ngayBatDau,
                               LocalDate ngayKetThuc, String loaiKy, LocalDateTime ngayChotSoDK,
                               LocalDate ngayHanChotHocPhi) throws SQLException {
        String sql = "INSERT INTO dbo.NAM_HOC_HOC_KY "
                + "(MaHocKy, NamHoc, NgayBatDau, NgayKetThuc, LoaiKy, NgayChotSoDK, NgayHanChotHocPhi, LichNghiLeJSON, TrangThaiDotDK) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, N'[]', N'Chưa mở')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maHocKy);
            ps.setString(2, namHoc);
            ps.setDate(3, Date.valueOf(ngayBatDau));
            ps.setDate(4, Date.valueOf(ngayKetThuc));
            ps.setNString(5, loaiKy);
            if (ngayChotSoDK == null) ps.setNull(6, Types.TIMESTAMP);
            else ps.setTimestamp(6, TimeUtil.toTimestamp(ngayChotSoDK));
            if (ngayHanChotHocPhi == null) ps.setNull(7, Types.DATE);
            else ps.setDate(7, Date.valueOf(ngayHanChotHocPhi));
            ps.executeUpdate();
        }
    }

    public void updateSemester(Connection conn, String maHocKy, String namHoc, LocalDate ngayBatDau,
                               LocalDate ngayKetThuc, String loaiKy, LocalDateTime ngayChotSoDK,
                               LocalDate ngayHanChotHocPhi) throws SQLException {
        String sql = "UPDATE dbo.NAM_HOC_HOC_KY SET NamHoc = ?, NgayBatDau = ?, NgayKetThuc = ?, LoaiKy = ?, "
                + "NgayChotSoDK = ?, NgayHanChotHocPhi = ? WHERE MaHocKy = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, namHoc);
            ps.setDate(2, Date.valueOf(ngayBatDau));
            ps.setDate(3, Date.valueOf(ngayKetThuc));
            ps.setNString(4, loaiKy);
            if (ngayChotSoDK == null) ps.setNull(5, Types.TIMESTAMP);
            else ps.setTimestamp(5, TimeUtil.toTimestamp(ngayChotSoDK));
            if (ngayHanChotHocPhi == null) ps.setNull(6, Types.DATE);
            else ps.setDate(6, Date.valueOf(ngayHanChotHocPhi));
            ps.setString(7, maHocKy);
            ps.executeUpdate();
        }
    }

    public void updateSemesterHolidaysJson(Connection conn, String maHocKy, String lichNghiLeJson) throws SQLException {
        String sql = "UPDATE dbo.NAM_HOC_HOC_KY SET LichNghiLeJSON = ? WHERE MaHocKy = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, lichNghiLeJson);
            ps.setString(2, maHocKy);
            ps.executeUpdate();
        }
    }

    // ==================== 8. DANH_MUC_CHUNG_CHI (API-046) ====================

    public List<Map<String, Object>> listCertificateTypes(String maNganh, String nienKhoa,
                                                          String loaiCapPhat, String trangThai) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT cc.MaLoaiCC, cc.MaNganh, n.TenNganh, cc.NienKhoaApDung, cc.TenChungChi, "
                        + "cc.LoaiCapPhat, cc.DieuKienDat, cc.CoBatBuoc, cc.TrangThai "
                        + "FROM dbo.DANH_MUC_CHUNG_CHI cc "
                        + "INNER JOIN dbo.NGANH n ON n.MaNganh = cc.MaNganh WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (maNganh != null && !maNganh.isBlank() && !"ALL".equalsIgnoreCase(maNganh)) {
            sql.append(" AND cc.MaNganh = ? ");
            params.add(maNganh.trim());
        }
        if (nienKhoa != null && !nienKhoa.isBlank() && !"ALL".equalsIgnoreCase(nienKhoa)) {
            sql.append(" AND cc.NienKhoaApDung = ? ");
            params.add(nienKhoa.trim());
        }
        if (loaiCapPhat != null && !loaiCapPhat.isBlank() && !"ALL".equalsIgnoreCase(loaiCapPhat)) {
            sql.append(" AND cc.LoaiCapPhat = ? ");
            params.add(loaiCapPhat.trim());
        }
        if (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai)) {
            sql.append(" AND cc.TrangThai = ? ");
            params.add(trangThai.trim());
        }
        sql.append(" ORDER BY cc.MaNganh ASC, cc.NienKhoaApDung DESC, cc.MaLoaiCC ASC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapCertificateType(rs));
            }
        }
        return out;
    }

    public Map<String, Object> findCertificateTypeById(Connection conn, String maLoaiCC) throws SQLException {
        String sql = "SELECT cc.MaLoaiCC, cc.MaNganh, n.TenNganh, cc.NienKhoaApDung, cc.TenChungChi, "
                + "cc.LoaiCapPhat, cc.DieuKienDat, cc.CoBatBuoc, cc.TrangThai "
                + "FROM dbo.DANH_MUC_CHUNG_CHI cc "
                + "INNER JOIN dbo.NGANH n ON n.MaNganh = cc.MaNganh WHERE cc.MaLoaiCC = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLoaiCC);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapCertificateType(rs) : null;
            }
        }
    }

    public boolean certificateTupleExists(Connection conn, String maNganh, String nienKhoa,
                                          String tenChungChi, String excludeMaLoaiCC) throws SQLException {
        String sql = excludeMaLoaiCC == null
                ? "SELECT TOP (1) 1 FROM dbo.DANH_MUC_CHUNG_CHI WHERE MaNganh = ? AND NienKhoaApDung = ? AND TenChungChi = ?"
                : "SELECT TOP (1) 1 FROM dbo.DANH_MUC_CHUNG_CHI WHERE MaNganh = ? AND NienKhoaApDung = ? AND TenChungChi = ? AND MaLoaiCC <> ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maNganh);
            ps.setString(2, nienKhoa);
            ps.setNString(3, tenChungChi);
            if (excludeMaLoaiCC != null) ps.setString(4, excludeMaLoaiCC);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    public void insertCertificateType(Connection conn, String maLoaiCC, String maNganh, String nienKhoa,
                                      String tenChungChi, String loaiCapPhat, String dieuKienDat,
                                      boolean coBatBuoc) throws SQLException {
        String sql = "INSERT INTO dbo.DANH_MUC_CHUNG_CHI "
                + "(MaLoaiCC, MaNganh, NienKhoaApDung, TenChungChi, LoaiCapPhat, DieuKienDat, CoBatBuoc, TrangThai) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, N'Đang áp dụng')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLoaiCC);
            ps.setString(2, maNganh);
            ps.setString(3, nienKhoa);
            ps.setNString(4, tenChungChi);
            ps.setNString(5, loaiCapPhat);
            ps.setNString(6, dieuKienDat);
            ps.setBoolean(7, coBatBuoc);
            ps.executeUpdate();
        }
    }

    public void updateCertificateType(Connection conn, String maLoaiCC, String maNganh, String nienKhoa,
                                      String tenChungChi, String loaiCapPhat, String dieuKienDat,
                                      boolean coBatBuoc, String trangThai) throws SQLException {
        String sql = "UPDATE dbo.DANH_MUC_CHUNG_CHI SET MaNganh = ?, NienKhoaApDung = ?, TenChungChi = ?, "
                + "LoaiCapPhat = ?, DieuKienDat = ?, CoBatBuoc = ?, TrangThai = ? WHERE MaLoaiCC = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maNganh);
            ps.setString(2, nienKhoa);
            ps.setNString(3, tenChungChi);
            ps.setNString(4, loaiCapPhat);
            ps.setNString(5, dieuKienDat);
            ps.setBoolean(6, coBatBuoc);
            ps.setNString(7, trangThai);
            ps.setString(8, maLoaiCC);
            ps.executeUpdate();
        }
    }

    // ==================== Row Mappers ====================

    private static Map<String, Object> mapFaculty(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maKhoa", rs.getString("MaKhoa"));
        m.put("maSoKhoa", rs.getString("MaSoKhoa"));
        m.put("tenKhoa", rs.getNString("TenKhoa"));
        m.put("dienThoai", rs.getString("DienThoai"));
        m.put("emailKhoa", rs.getString("EmailKhoa"));
        m.put("trangThai", rs.getNString("TrangThai"));
        return m;
    }

    private static Map<String, Object> mapMajor(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        BigDecimal tg = rs.getBigDecimal("ThoiGianDaoTaoToiDa");
        m.put("maNganh", rs.getString("MaNganh"));
        m.put("maKhoa", rs.getString("MaKhoa"));
        m.put("tenKhoa", rs.getNString("TenKhoa"));
        m.put("tenNganh", rs.getNString("TenNganh"));
        m.put("bacHeDaoTao", rs.getNString("BacHeDaoTao"));
        m.put("kyHieuBacHe", rs.getString("KyHieuBacHe"));
        m.put("thoiGianDaoTaoToiDa", tg);
        m.put("thoiGianToiDa", tg); // Portal 2 alias
        m.put("trangThai", rs.getNString("TrangThai"));
        return m;
    }

    private static Map<String, Object> mapAdminClass(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maLopHC", rs.getString("MaLopHC"));
        m.put("tenLopHC", rs.getNString("TenLopHC"));
        m.put("maNganh", rs.getString("MaNganh"));
        m.put("tenNganh", rs.getNString("TenNganh"));
        m.put("maKhoa", rs.getString("MaKhoa"));
        m.put("nienKhoa", rs.getString("NienKhoa"));
        m.put("maCVHT", rs.getString("MaCVHT"));
        m.put("tenCVHT", rs.getNString("TenCVHT"));
        m.put("ngayHieuLucCVHT", TimeUtil.formatDate(rs.getDate("NgayHieuLucCVHT")));
        m.put("trangThai", rs.getNString("TrangThai"));
        return m;
    }

    private static Map<String, Object> mapRoom(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maPhong", rs.getString("MaPhong"));
        m.put("tenPhong", rs.getNString("TenPhong"));
        m.put("sucChuaToiDa", rs.getInt("SucChuaToiDa"));
        m.put("loaiPhong", rs.getNString("LoaiPhong"));
        m.put("trangThai", rs.getNString("TrangThai"));
        return m;
    }

    private static Map<String, Object> mapCourse(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        String tyTrong = rs.getString("TyTrongQT_GK_CK");
        int[] weights = parseWeightsSafe(tyTrong);
        String pdf = rs.getString("FileDeCuongPDF");

        m.put("maMonHoc", rs.getString("MaMonHoc"));
        m.put("maKhoa", rs.getString("MaKhoa"));
        m.put("tenKhoa", rs.getNString("TenKhoa"));
        m.put("tenMonHoc", rs.getNString("TenMonHoc"));
        m.put("soTinChi", rs.getInt("SoTinChi"));
        m.put("soTietLT", rs.getInt("SoTietLT"));
        m.put("soTietTH", rs.getInt("SoTietTH"));
        m.put("heSoHocPhi", rs.getBigDecimal("HeSoHocPhi"));
        m.put("tyTrongQT_GK_CK", tyTrong);
        m.put("tyTrongQT", weights[0]);
        m.put("tyTrongGK", weights[1]);
        m.put("tyTrongCK", weights[2]);
        m.put("fileDeCuongPDF", pdf);
        m.put("fileDeCuong", pdf == null ? "" : pdf); // Portal 2 alias
        m.put("fileDeCuongUrl", pdf == null ? null : "/api/v1/files/" + pdf);
        m.put("trangThai", rs.getNString("TrangThai"));
        return m;
    }

    private static Map<String, Object> mapCurriculum(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        int svCount = rs.getInt("SoSinhVienDangHoc");
        BigDecimal cpaTienTN = rs.getBigDecimal("CPA_ToiThieuTienTN");
        BigDecimal cpaTN = rs.getBigDecimal("CPA_ToiThieuTN");
        BigDecimal ctxh = rs.getBigDecimal("SoNgayCTXH_ToiThieu");

        m.put("maCTK", rs.getString("MaCTK"));
        m.put("maNganh", rs.getString("MaNganh"));
        m.put("tenNganh", rs.getNString("TenNganh"));
        m.put("nienKhoaApDung", rs.getString("NienKhoaApDung"));
        m.put("phienBan", rs.getString("PhienBan"));
        m.put("tongTinChiChuan", rs.getInt("TongTinChiChuan"));
        m.put("tyLeTinChiTienTN", rs.getInt("TyLeTinChiTienTN"));
        m.put("soTinChiNoToiDaTienTN", rs.getInt("SoTinChiNoToiDaTienTN"));
        m.put("cpaToiThieuTienTN", cpaTienTN);
        m.put("CPA_ToiThieuTienTN", cpaTienTN); // Portal 2 alias
        m.put("cpaToiThieuTN", cpaTN);
        m.put("CPA_ToiThieuTN", cpaTN); // Portal 2 alias
        m.put("soNgayCTXHToiThieu", ctxh);
        m.put("SoNgayCTXH_ToiThieu", ctxh); // Portal 2 alias
        m.put("soSinhVienDangHoc", svCount);
        m.put("isLockedByActiveStudents", svCount > 0);
        m.put("trangThai", rs.getNString("TrangThai"));
        return m;
    }

    public static Map<String, Object> mapSemester(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        String maHK = rs.getString("MaHocKy");
        String mocJson = rs.getNString("MocDKHP_DRL_JSON");
        String holidayJson = rs.getNString("LichNghiLeJSON");
        String trangThaiDotDK = rs.getNString("TrangThaiDotDK");
        Timestamp chotTs = rs.getTimestamp("NgayChotSoDK");

        Map<String, Object> mocMap = parseJsonMapSafe(mocJson);
        List<Map<String, Object>> holidays = parseHolidaysSafe(holidayJson, maHK);

        m.put("maHocKy", maHK);
        m.put("namHoc", rs.getString("NamHoc"));
        m.put("tenHocKy", "Học kỳ " + maHK.replace("_", " – ") + " (" + rs.getString("NamHoc") + ")");
        m.put("ngayBatDau", TimeUtil.formatDate(rs.getDate("NgayBatDau")));
        m.put("ngayKetThuc", TimeUtil.formatDate(rs.getDate("NgayKetThuc")));
        m.put("loaiKy", rs.getNString("LoaiKy"));
        m.put("ngayChotSoDK", TimeUtil.formatIso(chotTs));
        m.put("ngayHanChotHocPhi", TimeUtil.formatDate(rs.getDate("NgayHanChotHocPhi")));
        m.put("dotChinhStart", mocMap.get("dotChinhStart"));
        m.put("dotChinhEnd", mocMap.get("dotChinhEnd"));
        m.put("dotDieuChinhStart", mocMap.get("dotDieuChinhStart"));
        m.put("dotDieuChinhEnd", mocMap.get("dotDieuChinhEnd"));
        m.put("mocDKHP_DRL", mocMap);
        m.put("donGiaTinChi", rs.getBigDecimal("DonGiaTinChi"));
        m.put("phiBHYT", rs.getBigDecimal("PhiBHYT"));
        m.put("phiBHTN_TuNguyen", rs.getBigDecimal("PhiBHTN_TuNguyen"));
        m.put("donGiaCoiThi", rs.getBigDecimal("DonGiaCoiThi"));
        m.put("dinhMucThuLaoJSON", rs.getNString("DinhMucThuLaoJSON"));
        m.put("holidays", holidays);
        m.put("lichNghiLeJSON", holidayJson == null ? "[]" : holidayJson);
        m.put("trangThaiDotDK", trangThaiDotDK);
        m.put("daChotSoCongNo", "Đã khóa sổ đăng ký".equals(trangThaiDotDK));
        return m;
    }

    private static Map<String, Object> mapCertificateType(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        boolean batBuoc = rs.getBoolean("CoBatBuoc");
        m.put("maLoaiCC", rs.getString("MaLoaiCC"));
        m.put("maNganh", rs.getString("MaNganh"));
        m.put("tenNganh", rs.getNString("TenNganh"));
        m.put("nienKhoaApDung", rs.getString("NienKhoaApDung"));
        m.put("tenChungChi", rs.getNString("TenChungChi"));
        m.put("loaiCapPhat", rs.getNString("LoaiCapPhat"));
        m.put("dieuKienDat", rs.getNString("DieuKienDat"));
        m.put("coBatBuoc", batBuoc);
        m.put("batBuoc", batBuoc); // Portal 2 alias
        m.put("trangThai", rs.getNString("TrangThai"));
        return m;
    }

    public static int[] parseWeightsSafe(String tyTrong) {
        if (tyTrong != null) {
            String[] p = tyTrong.trim().split("-");
            if (p.length == 3) {
                try {
                    return new int[]{Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()), Integer.parseInt(p[2].trim())};
                } catch (NumberFormatException ignored) {
                    // fall back
                }
            }
        }
        return new int[]{20, 30, 50};
    }

    public static Map<String, Object> parseJsonMapSafe(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try {
            return new LinkedHashMap<>(JsonUtil.fromJsonToMap(json));
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> parseHolidaysSafe(String json, String maHocKy) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            List<?> raw = JsonUtil.mapper().readValue(json, List.class);
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object item : raw) {
                if (item instanceof Map<?, ?>) {
                    Map<String, Object> copy = new LinkedHashMap<>();
                    for (Map.Entry<?, ?> e : ((Map<?, ?>) item).entrySet()) {
                        copy.put(String.valueOf(e.getKey()), e.getValue());
                    }
                    copy.putIfAbsent("maHocKy", maHocKy);
                    out.add(copy);
                }
            }
            return out;
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private static int bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        int i = 1;
        for (Object p : params) {
            if (p instanceof String) ps.setNString(i++, (String) p);
            else ps.setObject(i++, p);
        }
        return i;
    }

    private static void setNullableString(PreparedStatement ps, int idx, String val) throws SQLException {
        if (val == null || val.isBlank()) ps.setNull(idx, Types.VARCHAR);
        else ps.setString(idx, val.trim());
    }
}
