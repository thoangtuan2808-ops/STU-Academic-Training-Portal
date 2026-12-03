package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC DAO for 2-level PDF Notifications (THONG_BAO) and multi-table Private File ownership verification (UC-05).
 */
public class NotificationAndFileDao {

    private static volatile NotificationAndFileDao instance;

    public static NotificationAndFileDao getInstance() {
        if (instance == null) {
            synchronized (NotificationAndFileDao.class) {
                if (instance == null) {
                    instance = new NotificationAndFileDao();
                }
            }
        }
        return instance;
    }

    public static final class FileOwnershipRecord {
        public String sourceTable;
        public String ownerMaSV;
        public String maKhoa;
        public String capThongBao;
        public String nguoiLap;
        public String trangThai;
        public String displayFileName;
        public boolean financeRelated;
    }

    public List<Map<String, Object>> listNotifications(String capThongBao, String maKhoaScope,
                                                       String keyword, boolean includeHidden) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT tb.MaThongBao, tb.NguoiDang, tb.MaKhoa, tb.TieuDe, tb.TomTat, "
                        + "tb.FilePDF_GUID, tb.TenFileGoc, tb.KichThuocFile, tb.CapThongBao, "
                        + "tb.CoGhimTin, tb.NgayDang, tb.TrangThai, "
                        + "COALESCE(cb.HoTen, tb.NguoiDang) AS TenNguoiDang, k.TenKhoa "
                        + "FROM dbo.THONG_BAO tb "
                        + "LEFT JOIN dbo.CAN_BO_NHAN_VIEN cb ON cb.MaCBNV = tb.NguoiDang "
                        + "LEFT JOIN dbo.KHOA k ON k.MaKhoa = tb.MaKhoa "
                        + "WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (!includeHidden) {
            sql.append(" AND tb.TrangThai = N'Hiển thị' ");
        }
        if (capThongBao != null && !capThongBao.isBlank() && !"ALL".equalsIgnoreCase(capThongBao)) {
            sql.append(" AND tb.CapThongBao = ? ");
            params.add(capThongBao.trim());
        }
        if (maKhoaScope != null && !maKhoaScope.isBlank()) {
            sql.append(" AND (tb.CapThongBao = N'Cấp Trường' OR tb.MaKhoa = ?) ");
            params.add(maKhoaScope.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (tb.TieuDe LIKE ? OR tb.TomTat LIKE ? OR tb.TenFileGoc LIKE ?) ");
            String pattern = "%" + keyword.trim() + "%";
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }

        sql.append(" ORDER BY tb.CoGhimTin DESC, tb.NgayDang DESC, tb.MaThongBao DESC");

        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            int i = 1;
            for (Object p : params) {
                ps.setNString(i++, String.valueOf(p));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapNotificationRow(rs));
                }
            }
        }
        return list;
    }

    public Map<String, Object> findNotificationById(Connection conn, int maThongBao) throws SQLException {
        String sql = "SELECT tb.MaThongBao, tb.NguoiDang, tb.MaKhoa, tb.TieuDe, tb.TomTat, "
                + "tb.FilePDF_GUID, tb.TenFileGoc, tb.KichThuocFile, tb.CapThongBao, "
                + "tb.CoGhimTin, tb.NgayDang, tb.TrangThai, "
                + "COALESCE(cb.HoTen, tb.NguoiDang) AS TenNguoiDang, k.TenKhoa "
                + "FROM dbo.THONG_BAO tb "
                + "LEFT JOIN dbo.CAN_BO_NHAN_VIEN cb ON cb.MaCBNV = tb.NguoiDang "
                + "LEFT JOIN dbo.KHOA k ON k.MaKhoa = tb.MaKhoa "
                + "WHERE tb.MaThongBao = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, maThongBao);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapNotificationRow(rs) : null;
            }
        }
    }

    public int insertNotification(Connection conn, String nguoiDang, String maKhoa, String tieuDe,
                                  String tomTat, String filePdfGuid, String tenFileGoc, String kichThuocFile,
                                  String capThongBao, boolean coGhimTin) throws SQLException {
        String sql = "INSERT INTO dbo.THONG_BAO "
                + "(NguoiDang, MaKhoa, TieuDe, TomTat, FilePDF_GUID, TenFileGoc, KichThuocFile, CapThongBao, CoGhimTin, NgayDang, TrangThai) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, N'Hiển thị')";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, nguoiDang);
            if (maKhoa == null || maKhoa.isBlank()) {
                ps.setNull(2, Types.VARCHAR);
            } else {
                ps.setString(2, maKhoa);
            }
            ps.setNString(3, tieuDe);
            if (tomTat == null || tomTat.isBlank()) {
                ps.setNull(4, Types.NVARCHAR);
            } else {
                ps.setNString(4, tomTat);
            }
            ps.setString(5, filePdfGuid);
            ps.setNString(6, tenFileGoc);
            ps.setString(7, kichThuocFile);
            ps.setNString(8, capThongBao);
            ps.setBoolean(9, coGhimTin);
            ps.setTimestamp(10, TimeUtil.nowTimestamp());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void updateNotification(Connection conn, int maThongBao, String tieuDe, String tomTat,
                                   boolean coGhimTin, String newFileGuid, String newFileName, String newFileSize)
            throws SQLException {
        if (newFileGuid != null && !newFileGuid.isBlank()) {
            String sql = "UPDATE dbo.THONG_BAO "
                    + "SET TieuDe = ?, TomTat = ?, CoGhimTin = ?, FilePDF_GUID = ?, TenFileGoc = ?, KichThuocFile = ? "
                    + "WHERE MaThongBao = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setNString(1, tieuDe);
                if (tomTat == null) ps.setNull(2, Types.NVARCHAR); else ps.setNString(2, tomTat);
                ps.setBoolean(3, coGhimTin);
                ps.setString(4, newFileGuid);
                ps.setNString(5, newFileName);
                ps.setString(6, newFileSize);
                ps.setInt(7, maThongBao);
                ps.executeUpdate();
            }
        } else {
            String sql = "UPDATE dbo.THONG_BAO SET TieuDe = ?, TomTat = ?, CoGhimTin = ? WHERE MaThongBao = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setNString(1, tieuDe);
                if (tomTat == null) ps.setNull(2, Types.NVARCHAR); else ps.setNString(2, tomTat);
                ps.setBoolean(3, coGhimTin);
                ps.setInt(4, maThongBao);
                ps.executeUpdate();
            }
        }
    }

    public void updateVisibility(Connection conn, int maThongBao, String newTrangThai) throws SQLException {
        String sql = "UPDATE dbo.THONG_BAO SET TrangThai = ? WHERE MaThongBao = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, newTrangThai);
            ps.setInt(2, maThongBao);
            ps.executeUpdate();
        }
    }

    /**
     * Resolves file ownership & table origin across all 8 DB file columns for API-017 authorization (NFR-02).
     */
    public FileOwnershipRecord resolveFileOwnership(String guidFileName) throws SQLException {
        try (Connection conn = DataSourceProvider.getConnection()) {
            // 1. THONG_BAO.FilePDF_GUID
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT CapThongBao, MaKhoa, TrangThai, TenFileGoc, NguoiDang FROM dbo.THONG_BAO WHERE FilePDF_GUID = ?")) {
                ps.setString(1, guidFileName);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        FileOwnershipRecord rec = new FileOwnershipRecord();
                        rec.sourceTable = "THONG_BAO";
                        rec.capThongBao = rs.getNString("CapThongBao");
                        rec.maKhoa = rs.getString("MaKhoa");
                        rec.trangThai = rs.getNString("TrangThai");
                        rec.displayFileName = rs.getNString("TenFileGoc");
                        rec.nguoiLap = rs.getString("NguoiDang");
                        return rec;
                    }
                }
            }

            // 2. MON_HOC.FileDeCuongPDF
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT MaKhoa, TenMonHoc, TrangThai FROM dbo.MON_HOC WHERE FileDeCuongPDF = ?")) {
                ps.setString(1, guidFileName);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        FileOwnershipRecord rec = new FileOwnershipRecord();
                        rec.sourceTable = "MON_HOC";
                        rec.maKhoa = rs.getString("MaKhoa");
                        rec.trangThai = rs.getNString("TrangThai");
                        rec.displayFileName = guidFileName;
                        return rec;
                    }
                }
            }

            // 3. SINH_VIEN.AnhThe_GUID
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT MaSV FROM dbo.SINH_VIEN WHERE AnhThe_GUID = ?")) {
                ps.setString(1, guidFileName);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        FileOwnershipRecord rec = new FileOwnershipRecord();
                        rec.sourceTable = "SINH_VIEN";
                        rec.ownerMaSV = rs.getString("MaSV");
                        rec.displayFileName = guidFileName;
                        return rec;
                    }
                }
            }

            // 4. GIAO_DICH_VIETQR.AnhBienLai (Finance sensitive)
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT cn.MaSV FROM dbo.GIAO_DICH_VIETQR qr "
                            + "INNER JOIN dbo.CONG_NO_HOC_KY cn ON cn.MaCongNo = qr.MaCongNo "
                            + "WHERE qr.AnhBienLai = ?")) {
                ps.setString(1, guidFileName);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        FileOwnershipRecord rec = new FileOwnershipRecord();
                        rec.sourceTable = "GIAO_DICH_VIETQR";
                        rec.ownerMaSV = rs.getString("MaSV");
                        rec.displayFileName = guidFileName;
                        rec.financeRelated = true;
                        return rec;
                    }
                }
            }

            // 5. CONG_NO_HOC_KY.FileBienLaiPDF (Finance sensitive)
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT MaSV FROM dbo.CONG_NO_HOC_KY WHERE FileBienLaiPDF = ?")) {
                ps.setString(1, guidFileName);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        FileOwnershipRecord rec = new FileOwnershipRecord();
                        rec.sourceTable = "CONG_NO_HOC_KY";
                        rec.ownerMaSV = rs.getString("MaSV");
                        rec.displayFileName = guidFileName;
                        rec.financeRelated = true;
                        return rec;
                    }
                }
            }

            // 6. PHIEU_DIEM_REN_LUYEN (AnhVNeID & AnhTheBHYT - highly sensitive: owner SV or CTSV only)
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT MaSV, AnhTheBHYT FROM dbo.PHIEU_DIEM_REN_LUYEN WHERE AnhVNeID = ? OR AnhTheBHYT = ?")) {
                ps.setString(1, guidFileName);
                ps.setString(2, guidFileName);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        FileOwnershipRecord rec = new FileOwnershipRecord();
                        rec.sourceTable = "PHIEU_DIEM_REN_LUYEN";
                        rec.ownerMaSV = rs.getString("MaSV");
                        rec.displayFileName = guidFileName;
                        rec.financeRelated = guidFileName.equals(rs.getString("AnhTheBHYT"));
                        return rec;
                    }
                }
            }

            // 6b. PHIEU_DIEM_REN_LUYEN Mục 5 optional evidence stored inside ChiTietDiemJSON (SV owner, assigned CVHT, or CTSV)
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT TOP (1) MaSV, MaCVHT FROM dbo.PHIEU_DIEM_REN_LUYEN WHERE ChiTietDiemJSON LIKE ?")) {
                ps.setNString(1, "%" + guidFileName + "%");
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        FileOwnershipRecord rec = new FileOwnershipRecord();
                        rec.sourceTable = "PHIEU_DIEM_REN_LUYEN_M5";
                        rec.ownerMaSV = rs.getString("MaSV");
                        rec.nguoiLap = rs.getString("MaCVHT");
                        rec.displayFileName = guidFileName;
                        return rec;
                    }
                }
            }

            // 7. CHUNG_CHI_SINH_VIEN.FileScan
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT MaSV FROM dbo.CHUNG_CHI_SINH_VIEN WHERE FileScan = ?")) {
                ps.setString(1, guidFileName);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        FileOwnershipRecord rec = new FileOwnershipRecord();
                        rec.sourceTable = "CHUNG_CHI_SINH_VIEN";
                        rec.ownerMaSV = rs.getString("MaSV");
                        rec.displayFileName = guidFileName;
                        return rec;
                    }
                }
            }

            // 8. TO_TRINH_PHE_DUYET.FileMinhChung (single GUID or JSON array)
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT TOP (1) NguoiLap, LoaiToTrinh FROM dbo.TO_TRINH_PHE_DUYET WHERE FileMinhChung LIKE ?")) {
                ps.setNString(1, "%" + guidFileName + "%");
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        FileOwnershipRecord rec = new FileOwnershipRecord();
                        rec.sourceTable = "TO_TRINH_PHE_DUYET";
                        rec.nguoiLap = rs.getString("NguoiLap");
                        rec.displayFileName = guidFileName;
                        return rec;
                    }
                }
            }
        }
        return null;
    }

    public boolean isAdvisorOfStudent(String maGV, String maSV) throws SQLException {
        String sql = "SELECT TOP (1) 1 FROM dbo.SINH_VIEN sv "
                + "INNER JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                + "WHERE sv.MaSV = ? AND lhc.MaCVHT = ?";
        try (Connection conn = DataSourceProvider.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maSV);
            ps.setString(2, maGV);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static Map<String, Object> mapNotificationRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("MaThongBao");
        String fileGuid = rs.getString("FilePDF_GUID");
        String tenFileGoc = rs.getNString("TenFileGoc");
        String fileSize = rs.getString("KichThuocFile");
        String tomTat = rs.getNString("TomTat");
        String ngayDang = TimeUtil.formatIso(rs.getTimestamp("NgayDang"));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);                  // Portal 1 field
        m.put("maThongBao", id);          // FRS / Portal 2 field
        m.put("tieuDe", rs.getNString("TieuDe"));
        m.put("tomTat", tomTat == null ? "" : tomTat);
        m.put("summary", tomTat == null ? "" : tomTat); // Portal 1 alias
        m.put("capThongBao", rs.getNString("CapThongBao"));
        m.put("maKhoa", rs.getString("MaKhoa"));
        m.put("tenKhoa", rs.getNString("TenKhoa"));
        m.put("nguoiDang", rs.getString("NguoiDang"));
        m.put("tenNguoiDang", rs.getNString("TenNguoiDang"));
        m.put("filePdfGuid", fileGuid);
        m.put("fileUrl", "/api/v1/files/" + fileGuid);
        m.put("fileName", tenFileGoc == null ? fileGuid : tenFileGoc);     // Portal 1 alias
        m.put("filePdfName", tenFileGoc == null ? fileGuid : tenFileGoc);  // Portal 2 alias
        m.put("fileSize", fileSize == null ? "" : fileSize);               // Portal 1 alias
        m.put("fileSizeText", fileSize == null ? "" : fileSize);           // Portal 2 alias
        m.put("coGhimTin", rs.getBoolean("CoGhimTin"));
        m.put("trangThai", rs.getNString("TrangThai"));
        m.put("ngayDang", ngayDang);
        return m;
    }
}
