package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.common.DrlAndEvaluationUtil;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * JDBC DAO for Module 7 Part D: Independent Thesis Batches (KHOA_LUAN_TOT_NGHIEP, DotSo 1..12)
 * and N:N Thesis Registrations, Defense Eligibility & 3-Component Grading (DANG_KY_KHOA_LUAN | UC-42 | API-100..103).
 */
public class ThesisDao {

    private static volatile ThesisDao instance;

    public static ThesisDao getInstance() {
        if (instance == null) {
            synchronized (ThesisDao.class) {
                if (instance == null) {
                    instance = new ThesisDao();
                }
            }
        }
        return instance;
    }

    // ==================== KHOA_LUAN_TOT_NGHIEP Batches (API-100) ====================

    public List<Map<String, Object>> listBatches(Connection conn, Integer namToChuc, String trangThaiDot)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT kl.MaKhoaLuan, kl.NamToChuc, kl.DotSo, kl.NgayMoMacDinh, kl.DotMoKhoaLuan, "
                        + "kl.NgayMoDKDeTai, kl.HanNopLV, kl.NgayBaoVeDuKien, kl.TrangThaiDot, "
                        + "(SELECT COUNT(*) FROM dbo.DANG_KY_KHOA_LUAN dk WHERE dk.MaKhoaLuan = kl.MaKhoaLuan) AS SoSinhVien "
                        + "FROM dbo.KHOA_LUAN_TOT_NGHIEP kl WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (namToChuc != null) {
            sql.append(" AND kl.NamToChuc = ? ");
            params.add(namToChuc);
        }
        if (trangThaiDot != null && !trangThaiDot.isBlank() && !"ALL".equalsIgnoreCase(trangThaiDot)) {
            sql.append(" AND kl.TrangThaiDot = ? ");
            params.add(trangThaiDot.trim());
        }
        sql.append(" ORDER BY kl.NamToChuc DESC, kl.DotSo DESC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int i = 1;
            for (Object p : params) {
                if (p instanceof Integer) ps.setInt(i++, (Integer) p);
                else ps.setNString(i++, String.valueOf(p));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapBatchRow(rs));
            }
        }
        return out;
    }

    public Map<String, Object> findBatchById(Connection conn, int maKhoaLuan) throws SQLException {
        String sql = "SELECT kl.MaKhoaLuan, kl.NamToChuc, kl.DotSo, kl.NgayMoMacDinh, kl.DotMoKhoaLuan, "
                + "kl.NgayMoDKDeTai, kl.HanNopLV, kl.NgayBaoVeDuKien, kl.TrangThaiDot, "
                + "(SELECT COUNT(*) FROM dbo.DANG_KY_KHOA_LUAN dk WHERE dk.MaKhoaLuan = kl.MaKhoaLuan) AS SoSinhVien "
                + "FROM dbo.KHOA_LUAN_TOT_NGHIEP kl WHERE kl.MaKhoaLuan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, maKhoaLuan);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapBatchRow(rs) : null;
            }
        }
    }

    public boolean existsBatchByYearAndDot(Connection conn, int namToChuc, int dotSo) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TOP (1) 1 FROM dbo.KHOA_LUAN_TOT_NGHIEP WHERE NamToChuc = ? AND DotSo = ?")) {
            ps.setInt(1, namToChuc);
            ps.setInt(2, dotSo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public int insertBatch(Connection conn, int namToChuc, int dotSo, String ngayMoMacDinh, String dotMoKhoaLuan,
                           LocalDate ngayMoDKDeTai, LocalDate hanNopLV, LocalDate ngayBaoVeDuKien,
                           String trangThaiDot) throws SQLException {
        String sql = "INSERT INTO dbo.KHOA_LUAN_TOT_NGHIEP "
                + "(NamToChuc, DotSo, NgayMoMacDinh, DotMoKhoaLuan, NgayMoDKDeTai, HanNopLV, NgayBaoVeDuKien, TrangThaiDot) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, namToChuc);
            ps.setInt(2, dotSo);
            ps.setString(3, ngayMoMacDinh);
            ps.setNString(4, dotMoKhoaLuan);
            ps.setDate(5, Date.valueOf(ngayMoDKDeTai));
            ps.setDate(6, Date.valueOf(hanNopLV));
            ps.setDate(7, Date.valueOf(ngayBaoVeDuKien));
            ps.setNString(8, trangThaiDot);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void updateBatch(Connection conn, int maKhoaLuan, String dotMoKhoaLuan,
                            LocalDate ngayMoDKDeTai, LocalDate hanNopLV, LocalDate ngayBaoVeDuKien,
                            String trangThaiDot) throws SQLException {
        String sql = "UPDATE dbo.KHOA_LUAN_TOT_NGHIEP "
                + "SET DotMoKhoaLuan = ?, NgayMoDKDeTai = ?, HanNopLV = ?, NgayBaoVeDuKien = ?, TrangThaiDot = ? "
                + "WHERE MaKhoaLuan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, dotMoKhoaLuan);
            ps.setDate(2, Date.valueOf(ngayMoDKDeTai));
            ps.setDate(3, Date.valueOf(hanNopLV));
            ps.setDate(4, Date.valueOf(ngayBaoVeDuKien));
            ps.setNString(5, trangThaiDot);
            ps.setInt(6, maKhoaLuan);
            ps.executeUpdate();
        }
    }

    public void updateBatchStatus(Connection conn, int maKhoaLuan, String trangThaiDot) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE dbo.KHOA_LUAN_TOT_NGHIEP SET TrangThaiDot = ? WHERE MaKhoaLuan = ?")) {
            ps.setNString(1, trangThaiDot);
            ps.setInt(2, maKhoaLuan);
            ps.executeUpdate();
        }
    }

    /**
     * Scheduler helper: transitions planned batches whose NgayMoDKDeTai <= today <= HanNopLV to 'Đang mở'.
     */
    public int openDuePlannedBatches(Connection conn, LocalDate today) throws SQLException {
        String sql = "UPDATE dbo.KHOA_LUAN_TOT_NGHIEP "
                + "SET TrangThaiDot = N'Đang mở' "
                + "WHERE TrangThaiDot = N'Kế hoạch' AND NgayMoDKDeTai <= ? AND HanNopLV >= ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(today));
            ps.setDate(2, Date.valueOf(today));
            return ps.executeUpdate();
        }
    }

    // ==================== DANG_KY_KHOA_LUAN Registrations & Grading (API-101..103) ====================

    private static final String SELECT_REG_BASE =
            "SELECT dk.MaKhoaLuan, kl.NamToChuc, kl.DotSo, kl.DotMoKhoaLuan, kl.TrangThaiDot, "
                    + "dk.MaSV, sv.HoTen AS HoTenSV, sv.MaLopHC, sv.TrangThaiHocVu, n.MaKhoa AS MaKhoaSV, "
                    + "dk.MaDK_KQHT, dk.MaGVHuongDan, gv1.HoTen AS TenGVHuongDan, "
                    + "dk.MaGVPhanBien, gv2.HoTen AS TenGVPhanBien, "
                    + "dk.TenDeTai, dk.ThongTinHoiDong, dk.NhanXetTienDo, dk.CoChoPhepBaoVe, "
                    + "dk.DiemGVHuongDan, dk.DiemGVPhanBien, dk.DiemHoiDongBV, "
                    + "dk.DiemTongKetKL, dk.DiemChu, dk.DiemHe4, dk.TrangThaiKhoaLuan "
                    + "FROM dbo.DANG_KY_KHOA_LUAN dk "
                    + "INNER JOIN dbo.KHOA_LUAN_TOT_NGHIEP kl ON kl.MaKhoaLuan = dk.MaKhoaLuan "
                    + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = dk.MaSV "
                    + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                    + "INNER JOIN dbo.NGANH n ON n.MaNganh = lhc.MaNganh "
                    + "INNER JOIN dbo.GIANG_VIEN gv1 ON gv1.MaGV = dk.MaGVHuongDan "
                    + "LEFT JOIN dbo.GIANG_VIEN gv2 ON gv2.MaGV = dk.MaGVPhanBien ";

    public List<Map<String, Object>> listRegistrations(Connection conn, Integer maKhoaLuan,
                                                       String maKhoaScope, String maSV, String maGVHuongDan)
            throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_REG_BASE).append(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (maKhoaLuan != null) {
            sql.append(" AND dk.MaKhoaLuan = ? ");
            params.add(maKhoaLuan);
        }
        if (maKhoaScope != null && !maKhoaScope.isBlank() && !"ALL".equalsIgnoreCase(maKhoaScope)) {
            sql.append(" AND n.MaKhoa = ? ");
            params.add(maKhoaScope.trim());
        }
        if (maSV != null && !maSV.isBlank()) {
            sql.append(" AND dk.MaSV = ? ");
            params.add(maSV.trim());
        }
        if (maGVHuongDan != null && !maGVHuongDan.isBlank()) {
            sql.append(" AND dk.MaGVHuongDan = ? ");
            params.add(maGVHuongDan.trim());
        }
        sql.append(" ORDER BY kl.NamToChuc DESC, kl.DotSo DESC, dk.MaSV ASC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int i = 1;
            for (Object p : params) {
                if (p instanceof Integer) ps.setInt(i++, (Integer) p);
                else ps.setString(i++, String.valueOf(p));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapRegRow(rs));
            }
        }
        return out;
    }

    public Map<String, Object> findRegistrationByCompositeKey(Connection conn, int maKhoaLuan, String maSV)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                SELECT_REG_BASE + " WHERE dk.MaKhoaLuan = ? AND dk.MaSV = ?")) {
            ps.setInt(1, maKhoaLuan);
            ps.setString(2, maSV);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRegRow(rs) : null;
            }
        }
    }

    /**
     * Resolves a DANG_KY_KHOA_LUAN row by:
     * 1. Composite path string "{maKhoaLuan}_{maSV}" or "{maKhoaLuan}:{maSV}",
     * 2. Explicit body (maKhoaLuan, maSV), OR
     * 3. Deterministic 31-bit CRC32 integer ID (for Portal 1 JS / Portal 2 C# int Id compatibility).
     */
    public Map<String, Object> resolveRegistration(Connection conn, String pathIdRaw,
                                                   Integer bodyMaKhoaLuan, String bodyMaSV) throws SQLException {
        if (bodyMaKhoaLuan != null && bodyMaSV != null && !bodyMaSV.isBlank()) {
            return findRegistrationByCompositeKey(conn, bodyMaKhoaLuan, bodyMaSV.trim().toUpperCase(Locale.ROOT));
        }
        if (pathIdRaw != null && !pathIdRaw.isBlank()) {
            String trimmed = pathIdRaw.trim();
            if (trimmed.contains("_") || trimmed.contains(":")) {
                String[] parts = trimmed.split("[_:]", 2);
                if (parts.length == 2 && parts[0].matches("^\\d+$")) {
                    return findRegistrationByCompositeKey(conn,
                            Integer.parseInt(parts[0]), parts[1].trim().toUpperCase(Locale.ROOT));
                }
            }
            if (trimmed.matches("^\\d+$")) {
                int targetId = Integer.parseInt(trimmed);
                try (PreparedStatement ps = conn.prepareStatement("SELECT MaKhoaLuan, MaSV FROM dbo.DANG_KY_KHOA_LUAN");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int kl = rs.getInt("MaKhoaLuan");
                        String sv = rs.getString("MaSV");
                        if (DrlAndEvaluationUtil.computeThesisRegIntId(kl, sv) == targetId) {
                            return findRegistrationByCompositeKey(conn, kl, sv);
                        }
                    }
                }
            }
        }
        return null;
    }

    public void insertRegistration(Connection conn, int maKhoaLuan, String maSV, Long maDkKqht,
                                   String maGVHD, String maGVPB, String tenDeTai, String thongTinHoiDong)
            throws SQLException {
        String sql = "INSERT INTO dbo.DANG_KY_KHOA_LUAN "
                + "(MaKhoaLuan, MaSV, MaDK_KQHT, MaGVHuongDan, MaGVPhanBien, TenDeTai, ThongTinHoiDong, TrangThaiKhoaLuan) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, N'Đã giao đề tài')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, maKhoaLuan);
            ps.setString(2, maSV);
            if (maDkKqht == null) ps.setNull(3, Types.BIGINT); else ps.setLong(3, maDkKqht);
            ps.setString(4, maGVHD);
            if (maGVPB == null || maGVPB.isBlank()) ps.setNull(5, Types.VARCHAR); else ps.setString(5, maGVPB);
            ps.setNString(6, tenDeTai);
            if (thongTinHoiDong == null || thongTinHoiDong.isBlank()) ps.setNull(7, Types.NVARCHAR);
            else ps.setNString(7, thongTinHoiDong);
            ps.executeUpdate();
        }
    }

    public void updateDefenseEligibility(Connection conn, int maKhoaLuan, String maSV,
                                         boolean coChoPhepBaoVe, String nhanXetTienDo) throws SQLException {
        if (coChoPhepBaoVe) {
            String sql = "UPDATE dbo.DANG_KY_KHOA_LUAN "
                    + "SET CoChoPhepBaoVe = 1, NhanXetTienDo = ?, TrangThaiKhoaLuan = N'Đủ điều kiện bảo vệ', "
                    + "    DiemTongKetKL = CASE WHEN DiemGVHuongDan IS NULL THEN NULL ELSE DiemTongKetKL END, "
                    + "    DiemChu = CASE WHEN DiemGVHuongDan IS NULL THEN NULL ELSE DiemChu END, "
                    + "    DiemHe4 = CASE WHEN DiemGVHuongDan IS NULL THEN NULL ELSE DiemHe4 END "
                    + "WHERE MaKhoaLuan = ? AND MaSV = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if (nhanXetTienDo == null || nhanXetTienDo.isBlank()) ps.setNull(1, Types.NVARCHAR);
                else ps.setNString(1, nhanXetTienDo);
                ps.setInt(2, maKhoaLuan);
                ps.setString(3, maSV);
                ps.executeUpdate();
            }
        } else {
            // UC-42: CoChoPhepBaoVe = 0 -> 'Không được bảo vệ', automatically assign 0.0 / F
            String sql = "UPDATE dbo.DANG_KY_KHOA_LUAN "
                    + "SET CoChoPhepBaoVe = 0, NhanXetTienDo = ?, TrangThaiKhoaLuan = N'Không được bảo vệ', "
                    + "    DiemGVHuongDan = NULL, DiemGVPhanBien = NULL, DiemHoiDongBV = NULL, "
                    + "    DiemTongKetKL = 0.0, DiemChu = 'F', DiemHe4 = 0.0 "
                    + "WHERE MaKhoaLuan = ? AND MaSV = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if (nhanXetTienDo == null || nhanXetTienDo.isBlank()) ps.setNull(1, Types.NVARCHAR);
                else ps.setNString(1, nhanXetTienDo);
                ps.setInt(2, maKhoaLuan);
                ps.setString(3, maSV);
                ps.executeUpdate();
            }
        }
    }

    public String loadThesisDefaultWeightSpec(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TOP (1) TyTrongQT_GK_CK FROM dbo.MON_HOC WHERE MaMonHoc LIKE '%499' OR TenMonHoc LIKE N'%Khóa luận%' "
                        + "ORDER BY CASE WHEN MaMonHoc = 'CS499' THEN 0 ELSE 1 END");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getString(1) : "30-30-40";
        }
    }

    public void updateThesisGrades(Connection conn, int maKhoaLuan, String maSV,
                                   BigDecimal diemGVHD, BigDecimal diemGVPB, BigDecimal diemHD,
                                   BigDecimal diemTK, String diemChu, BigDecimal diemHe4,
                                   boolean lockDefenseNow, Long optionalMaDkKqht) throws SQLException {
        String nextStatus = lockDefenseNow ? "Đã khóa điểm bảo vệ" : "Đủ điều kiện bảo vệ";
        String sql = "UPDATE dbo.DANG_KY_KHOA_LUAN "
                + "SET DiemGVHuongDan = ?, DiemGVPhanBien = ?, DiemHoiDongBV = ?, "
                + "    DiemTongKetKL = ?, DiemChu = ?, DiemHe4 = ?, TrangThaiKhoaLuan = ? "
                + "WHERE MaKhoaLuan = ? AND MaSV = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, diemGVHD);
            ps.setBigDecimal(2, diemGVPB);
            ps.setBigDecimal(3, diemHD);
            ps.setBigDecimal(4, diemTK);
            ps.setString(5, diemChu);
            ps.setBigDecimal(6, diemHe4);
            ps.setNString(7, nextStatus);
            ps.setInt(8, maKhoaLuan);
            ps.setString(9, maSV);
            ps.executeUpdate();
        }

        // Optional 1:0..1 synchronization if linked to DANG_KY_VA_KET_QUA_HOC_TAP
        if (lockDefenseNow && optionalMaDkKqht != null) {
            String syncSql = "UPDATE dbo.DANG_KY_VA_KET_QUA_HOC_TAP "
                    + "SET DiemQT = ?, DiemGK = ?, DiemCK = ?, DiemTK_He10 = ?, DiemChu = ?, DiemHe4 = ?, "
                    + "    CoKhoaDiemQTGK = 1, CoKhoaDiem = 1, NgayCongBo = COALESCE(NgayCongBo, ?) "
                    + "WHERE MaDK_KQHT = ?";
            try (PreparedStatement ps = conn.prepareStatement(syncSql)) {
                ps.setBigDecimal(1, diemGVHD);
                ps.setBigDecimal(2, diemGVPB);
                ps.setBigDecimal(3, diemHD);
                ps.setBigDecimal(4, diemTK);
                ps.setString(5, diemChu);
                ps.setBigDecimal(6, diemHe4);
                ps.setTimestamp(7, TimeUtil.nowTimestamp());
                ps.setLong(8, optionalMaDkKqht);
                ps.executeUpdate();
            }
        }
    }

    // ==================== Private Mappers ====================

    private static Map<String, Object> mapBatchRow(ResultSet rs) throws SQLException {
        String dotName = rs.getNString("DotMoKhoaLuan");
        String hanNop = TimeUtil.formatDate(rs.getDate("HanNopLV"));
        String trangThai = rs.getNString("TrangThaiDot");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maKhoaLuan", rs.getInt("MaKhoaLuan"));
        m.put("namToChuc", rs.getInt("NamToChuc"));
        m.put("dotSo", rs.getInt("DotSo"));
        m.put("ngayMoMacDinh", rs.getString("NgayMoMacDinh"));
        m.put("dotMoKhoaLuan", dotName);
        m.put("tenDot", dotName); // Portal 2 alias
        m.put("ngayMoDKDeTai", TimeUtil.formatDate(rs.getDate("NgayMoDKDeTai")));
        m.put("hanNopLV", hanNop);
        m.put("hanNopLuanVan", hanNop); // Portal 2 alias
        m.put("ngayBaoVeDuKien", TimeUtil.formatDate(rs.getDate("NgayBaoVeDuKien")));
        m.put("trangThaiDot", trangThai);
        m.put("trangThai", trangThai); // Portal 2 alias
        m.put("soSinhVien", rs.getInt("SoSinhVien"));
        return m;
    }

    private static Map<String, Object> mapRegRow(ResultSet rs) throws SQLException {
        int maKL = rs.getInt("MaKhoaLuan");
        String maSV = rs.getString("MaSV");
        int intId = DrlAndEvaluationUtil.computeThesisRegIntId(maKL, maSV);
        Object cpObj = rs.getObject("CoChoPhepBaoVe");
        Boolean coChoPhep = cpObj == null ? null : rs.getBoolean("CoChoPhepBaoVe");
        Object maDkObj = rs.getObject("MaDK_KQHT");
        Long maDk = maDkObj == null ? null : ((Number) maDkObj).longValue();

        String maGvhd = rs.getString("MaGVHuongDan");
        String tenGvhd = rs.getNString("TenGVHuongDan");
        String maGvpb = rs.getString("MaGVPhanBien");
        String tenGvpb = rs.getNString("TenGVPhanBien");
        String hoiDong = rs.getNString("ThongTinHoiDong");
        BigDecimal d1 = rs.getBigDecimal("DiemGVHuongDan");
        BigDecimal d2 = rs.getBigDecimal("DiemGVPhanBien");
        BigDecimal d3 = rs.getBigDecimal("DiemHoiDongBV");

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", intId);
        m.put("registrationKey", maKL + "_" + maSV);
        m.put("maKhoaLuan", maKL);
        m.put("namToChuc", rs.getInt("NamToChuc"));
        m.put("dotSo", rs.getInt("DotSo"));
        String dotMo = rs.getNString("DotMoKhoaLuan");
        m.put("dotMoKhoaLuan", dotMo);
        m.put("tenDot", dotMo);
        m.put("trangThaiDot", rs.getNString("TrangThaiDot"));
        m.put("maSV", maSV);
        m.put("hoTenSV", rs.getNString("HoTenSV"));
        m.put("maLopHC", rs.getString("MaLopHC"));
        m.put("maKhoaSV", rs.getString("MaKhoaSV"));
        m.put("trangThaiHocVu", rs.getNString("TrangThaiHocVu"));
        m.put("maDK_KQHT", maDk);
        m.put("maGVHuongDan", maGvhd);
        m.put("tenGVHuongDan", tenGvhd);
        m.put("gvHuongDan", tenGvhd != null ? (maGvhd + " – " + tenGvhd) : maGvhd); // Portal 2 alias
        m.put("maGVPhanBien", maGvpb);
        m.put("tenGVPhanBien", tenGvpb);
        m.put("gvPhanBien", maGvpb == null ? "" : (tenGvpb != null ? (maGvpb + " – " + tenGvpb) : maGvpb)); // Portal 2 alias
        m.put("tenDeTai", rs.getNString("TenDeTai"));
        m.put("thongTinHoiDong", hoiDong);
        m.put("hoiDong", hoiDong == null ? "" : hoiDong); // Portal 2 alias
        m.put("nhanXetTienDo", rs.getNString("NhanXetTienDo"));
        m.put("coChoPhepBaoVe", coChoPhep);
        m.put("diemGVHuongDan", d1);
        m.put("diemGVHD", d1);       // Portal 1/2 alias
        m.put("diemGVPhanBien", d2);
        m.put("diemGVPB", d2);       // Portal 1/2 alias
        m.put("diemHoiDongBV", d3);
        m.put("diemHoiDong", d3);    // Portal 2 alias
        m.put("diemHD", d3);         // Portal 1 alias
        m.put("diemTongKetKL", rs.getBigDecimal("DiemTongKetKL"));
        m.put("diemChu", rs.getString("DiemChu"));
        m.put("diemHe4", rs.getBigDecimal("DiemHe4"));
        m.put("trangThaiKhoaLuan", rs.getNString("TrangThaiKhoaLuan"));
        return m;
    }
}
