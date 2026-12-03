package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.config.TimeUtil;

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
import java.util.Map;

/**
 * JDBC DAO for Module 7 Part B: International Certificate Submission/Verification &
 * Internal Certificate 2-Tier Issuance (CHUNG_CHI_SINH_VIEN, DANH_MUC_CHUNG_CHI | UC-40 | API-096..098).
 */
public class CertificateDao {

    private static volatile CertificateDao instance;

    public static CertificateDao getInstance() {
        if (instance == null) {
            synchronized (CertificateDao.class) {
                if (instance == null) {
                    instance = new CertificateDao();
                }
            }
        }
        return instance;
    }

    private static final String SELECT_CERT_BASE =
            "SELECT cc.MaCC_SV, cc.MaSV, sv.HoTen, sv.MaLopHC, sv.TrangThaiHocVu, "
                    + "cc.MaLoaiCC, dm.TenChungChi, dm.MaNganh, dm.NienKhoaApDung, dm.LoaiCapPhat, dm.DieuKienDat, "
                    + "cc.NguoiDuyet, cc.SoHieuChungChi, cc.NgayCap, cc.KetQua_DiemSo, cc.FileScan, "
                    + "cc.LyDoTuChoi, cc.TrangThaiCC "
                    + "FROM dbo.CHUNG_CHI_SINH_VIEN cc "
                    + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = cc.MaSV "
                    + "INNER JOIN dbo.DANH_MUC_CHUNG_CHI dm ON dm.MaLoaiCC = cc.MaLoaiCC ";

    public Map<String, Object> findCertTypeById(Connection conn, String maLoaiCC) throws SQLException {
        String sql = "SELECT MaLoaiCC, MaNganh, NienKhoaApDung, TenChungChi, LoaiCapPhat, DieuKienDat, CoBatBuoc, TrangThai "
                + "FROM dbo.DANH_MUC_CHUNG_CHI WHERE MaLoaiCC = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maLoaiCC);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("maLoaiCC", rs.getString("MaLoaiCC"));
                m.put("maNganh", rs.getString("MaNganh"));
                m.put("nienKhoaApDung", rs.getString("NienKhoaApDung"));
                m.put("tenChungChi", rs.getNString("TenChungChi"));
                m.put("loaiCapPhat", rs.getNString("LoaiCapPhat"));
                m.put("dieuKienDat", rs.getNString("DieuKienDat"));
                m.put("coBatBuoc", rs.getBoolean("CoBatBuoc"));
                m.put("batBuoc", rs.getBoolean("CoBatBuoc"));
                m.put("trangThai", rs.getNString("TrangThai"));
                return m;
            }
        }
    }

    public List<Map<String, Object>> listCertTypesByMajorAndCohort(Connection conn, String maNganh, String nienKhoa)
            throws SQLException {
        String sql = "SELECT MaLoaiCC, MaNganh, NienKhoaApDung, TenChungChi, LoaiCapPhat, DieuKienDat, CoBatBuoc, TrangThai "
                + "FROM dbo.DANH_MUC_CHUNG_CHI "
                + "WHERE TrangThai = N'Đang áp dụng' AND MaNganh = ? AND NienKhoaApDung = ? "
                + "ORDER BY LoaiCapPhat ASC, MaLoaiCC ASC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maNganh);
            ps.setString(2, nienKhoa);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("maLoaiCC", rs.getString("MaLoaiCC"));
                    m.put("maNganh", rs.getString("MaNganh"));
                    m.put("nienKhoaApDung", rs.getString("NienKhoaApDung"));
                    m.put("tenChungChi", rs.getNString("TenChungChi"));
                    m.put("loaiCapPhat", rs.getNString("LoaiCapPhat"));
                    m.put("dieuKienDat", rs.getNString("DieuKienDat"));
                    m.put("coBatBuoc", rs.getBoolean("CoBatBuoc"));
                    m.put("batBuoc", rs.getBoolean("CoBatBuoc"));
                    m.put("trangThai", rs.getNString("TrangThai"));
                    out.add(m);
                }
            }
        }
        return out;
    }

    public List<Map<String, Object>> listInternalCertTypes(Connection conn) throws SQLException {
        String sql = "SELECT MaLoaiCC, MaNganh, NienKhoaApDung, TenChungChi, LoaiCapPhat, DieuKienDat, CoBatBuoc, TrangThai "
                + "FROM dbo.DANH_MUC_CHUNG_CHI "
                + "WHERE LoaiCapPhat = N'Nội bộ' AND TrangThai = N'Đang áp dụng' "
                + "ORDER BY NienKhoaApDung DESC, MaLoaiCC ASC";
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("maLoaiCC", rs.getString("MaLoaiCC"));
                m.put("maNganh", rs.getString("MaNganh"));
                m.put("nienKhoaApDung", rs.getString("NienKhoaApDung"));
                m.put("tenChungChi", rs.getNString("TenChungChi"));
                m.put("loaiCapPhat", rs.getNString("LoaiCapPhat"));
                m.put("dieuKienDat", rs.getNString("DieuKienDat"));
                m.put("batBuoc", rs.getBoolean("CoBatBuoc"));
                m.put("trangThai", rs.getNString("TrangThai"));
                out.add(m);
            }
        }
        return out;
    }

    public Map<String, Object> findCertificateById(Connection conn, int maCC_SV) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SELECT_CERT_BASE + " WHERE cc.MaCC_SV = ?")) {
            ps.setInt(1, maCC_SV);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapCertRow(rs) : null;
            }
        }
    }

    public List<Map<String, Object>> listCertificates(Connection conn, String maSV, String loaiCapPhat,
                                                      String trangThaiCC, String maLoaiCC, String keyword)
            throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_CERT_BASE).append(" WHERE 1=1 ");
        List<String> params = new ArrayList<>();
        if (maSV != null && !maSV.isBlank()) {
            sql.append(" AND cc.MaSV = ? ");
            params.add(maSV.trim());
        }
        if (loaiCapPhat != null && !loaiCapPhat.isBlank() && !"ALL".equalsIgnoreCase(loaiCapPhat)) {
            sql.append(" AND dm.LoaiCapPhat = ? ");
            params.add(loaiCapPhat.trim());
        }
        if (trangThaiCC != null && !trangThaiCC.isBlank() && !"ALL".equalsIgnoreCase(trangThaiCC)) {
            sql.append(" AND cc.TrangThaiCC = ? ");
            params.add(trangThaiCC.trim());
        }
        if (maLoaiCC != null && !maLoaiCC.isBlank() && !"ALL".equalsIgnoreCase(maLoaiCC)) {
            sql.append(" AND cc.MaLoaiCC = ? ");
            params.add(maLoaiCC.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (cc.MaSV LIKE ? OR sv.HoTen LIKE ? OR cc.SoHieuChungChi LIKE ? OR dm.TenChungChi LIKE ?) ");
            String pat = "%" + keyword.trim() + "%";
            for (int i = 0; i < 4; i++) params.add(pat);
        }
        sql.append(" ORDER BY CASE WHEN cc.TrangThaiCC = N'Chờ duyệt' THEN 0 ELSE 1 END, cc.MaCC_SV DESC");

        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int i = 1;
            for (String p : params) ps.setNString(i++, p);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapCertRow(rs));
            }
        }
        return out;
    }

    public int insertCertificate(Connection conn, String maSV, String maLoaiCC, String nguoiDuyet,
                                 String soHieuChungChi, LocalDate ngayCap, String ketQuaDiemSo,
                                 String fileScanGuid, String trangThaiCC) throws SQLException {
        String sql = "INSERT INTO dbo.CHUNG_CHI_SINH_VIEN "
                + "(MaSV, MaLoaiCC, NguoiDuyet, SoHieuChungChi, NgayCap, KetQua_DiemSo, FileScan, TrangThaiCC) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, maSV);
            ps.setString(2, maLoaiCC);
            if (nguoiDuyet == null || nguoiDuyet.isBlank()) ps.setNull(3, Types.VARCHAR); else ps.setString(3, nguoiDuyet);
            ps.setString(4, soHieuChungChi);
            ps.setDate(5, Date.valueOf(ngayCap));
            ps.setNString(6, ketQuaDiemSo);
            if (fileScanGuid == null || fileScanGuid.isBlank()) ps.setNull(7, Types.VARCHAR); else ps.setString(7, fileScanGuid);
            ps.setNString(8, trangThaiCC);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void updateVerificationDecision(Connection conn, int maCC_SV, String nguoiDuyet,
                                           String trangThaiCC, String lyDoTuChoi) throws SQLException {
        String sql = "UPDATE dbo.CHUNG_CHI_SINH_VIEN "
                + "SET NguoiDuyet = ?, TrangThaiCC = ?, LyDoTuChoi = ? "
                + "WHERE MaCC_SV = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nguoiDuyet);
            ps.setNString(2, trangThaiCC);
            if (lyDoTuChoi == null || lyDoTuChoi.isBlank()) ps.setNull(3, Types.NVARCHAR); else ps.setNString(3, lyDoTuChoi);
            ps.setInt(4, maCC_SV);
            ps.executeUpdate();
        }
    }

    private static Map<String, Object> mapCertRow(ResultSet rs) throws SQLException {
        String fileScan = rs.getString("FileScan");
        String soHieu = rs.getString("SoHieuChungChi");
        String ketQua = rs.getNString("KetQua_DiemSo");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maCC_SV", rs.getInt("MaCC_SV"));
        m.put("maSV", rs.getString("MaSV"));
        m.put("hoTenSV", rs.getNString("HoTen"));
        m.put("maLopHC", rs.getString("MaLopHC"));
        m.put("trangThaiHocVu", rs.getNString("TrangThaiHocVu"));
        m.put("maLoaiCC", rs.getString("MaLoaiCC"));
        m.put("tenChungChi", rs.getNString("TenChungChi"));
        m.put("maNganh", rs.getString("MaNganh"));
        m.put("nienKhoaApDung", rs.getString("NienKhoaApDung"));
        m.put("loaiCapPhat", rs.getNString("LoaiCapPhat"));
        m.put("dieuKienDat", rs.getNString("DieuKienDat"));
        m.put("nguoiDuyet", rs.getString("NguoiDuyet"));
        m.put("soHieuChungChi", soHieu);
        m.put("soHieu", soHieu);           // Portal 1/2 alias
        m.put("ngayCap", TimeUtil.formatDate(rs.getDate("NgayCap")));
        m.put("ketQuaDiemSo", ketQua);
        m.put("ketQua", ketQua);           // Portal 1/2 alias
        m.put("fileScan", fileScan);
        m.put("fileScanUrl", fileScan == null ? null : ("/api/v1/files/" + fileScan));
        m.put("lyDoTuChoi", rs.getNString("LyDoTuChoi"));
        m.put("trangThaiCC", rs.getNString("TrangThaiCC"));
        return m;
    }
}
