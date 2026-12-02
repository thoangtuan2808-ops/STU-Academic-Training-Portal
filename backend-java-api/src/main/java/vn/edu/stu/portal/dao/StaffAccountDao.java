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
 * JDBC DAO for Staff (CAN_BO_NHAN_VIEN), bulk account provisioning (YEU_CAU_CAP_TK),
 * and account status toggling (UC-03 | API-007..API-010).
 */
public class StaffAccountDao {

    private static volatile StaffAccountDao instance;

    public static StaffAccountDao getInstance() {
        if (instance == null) {
            synchronized (StaffAccountDao.class) {
                if (instance == null) {
                    instance = new StaffAccountDao();
                }
            }
        }
        return instance;
    }

    public static final class StaffPage {
        private final List<Map<String, Object>> items;
        private final long totalItems;

        public StaffPage(List<Map<String, Object>> items, long totalItems) {
            this.items = items;
            this.totalItems = totalItems;
        }

        public List<Map<String, Object>> getItems() { return items; }
        public long getTotalItems() { return totalItems; }
    }

    public static final class PendingProvisionAccount {
        public String maTaiKhoan;
        public String hoTen;
        public String emailTruong;
        public String doiTuong;    // "Sinh viên" | "Giảng viên"
        public String donViLop;
        public String defaultRole; // ROLE_SINHVIEN | ROLE_GIANGVIEN
        public String nguonYeuCau;

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("maTaiKhoan", maTaiKhoan);
            m.put("hoTen", hoTen);
            m.put("emailTruong", emailTruong);
            m.put("doiTuong", doiTuong);
            m.put("donViLop", donViLop);
            m.put("defaultRole", defaultRole);
            m.put("nguonYeuCau", nguonYeuCau);
            m.put("trangThai", "Chờ cấp tài khoản");
            return m;
        }
    }

    public static final class AccountStatusRecord {
        public String maTaiKhoan;
        public String trangThaiTK;
        public boolean isStaff;
        public String trangThaiCongTac;
    }

    public StaffPage listStaff(String keyword, String trangThaiCongTac, int offset, int pageSize, String sortDir) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (cb.MaCBNV LIKE ? OR cb.HoTen LIKE ? OR cb.EmailTruong LIKE ? OR cb.PhongBan LIKE ?) ");
            String pattern = "%" + keyword.trim() + "%";
            for (int i = 0; i < 4; i++) {
                params.add(pattern);
            }
        }
        if (trangThaiCongTac != null && !trangThaiCongTac.isBlank() && !"ALL".equalsIgnoreCase(trangThaiCongTac)) {
            where.append(" AND cb.TrangThaiCongTac = ? ");
            params.add(trangThaiCongTac.trim());
        }

        String dir = "DESC".equalsIgnoreCase(sortDir) ? "DESC" : "ASC";
        String countSql = "SELECT COUNT(*) FROM dbo.CAN_BO_NHAN_VIEN cb" + where;
        String dataSql = "SELECT cb.MaCBNV, cb.MaKhoa, cb.HoTen, cb.EmailTruong, cb.PhongBan, cb.ChucDanh, "
                + "cb.TrangThaiCongTac, tk.TrangThaiTK, tk.CoDoiMK "
                + "FROM dbo.CAN_BO_NHAN_VIEN cb "
                + "INNER JOIN dbo.TAI_KHOAN tk ON tk.MaTaiKhoan = cb.MaCBNV "
                + where
                + " ORDER BY cb.MaCBNV " + dir
                + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection conn = DataSourceProvider.getConnection()) {
            long total;
            try (PreparedStatement ps = conn.prepareStatement(countSql)) {
                bindParams(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    total = rs.next() ? rs.getLong(1) : 0L;
                }
            }

            List<Map<String, Object>> items = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(dataSql)) {
                int idx = bindParams(ps, params);
                ps.setInt(idx++, offset);
                ps.setInt(idx, pageSize);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> row = mapStaffRow(rs);
                        row.put("roles", AuthDao.getInstance().loadActiveRoles(conn, rs.getString("MaCBNV")));
                        items.add(row);
                    }
                }
            }
            return new StaffPage(items, total);
        }
    }

    public Map<String, Object> findStaffById(Connection conn, String maCBNV) throws SQLException {
        String sql = "SELECT cb.MaCBNV, cb.MaKhoa, cb.HoTen, cb.EmailTruong, cb.PhongBan, cb.ChucDanh, "
                + "cb.TrangThaiCongTac, tk.TrangThaiTK, tk.CoDoiMK "
                + "FROM dbo.CAN_BO_NHAN_VIEN cb "
                + "INNER JOIN dbo.TAI_KHOAN tk ON tk.MaTaiKhoan = cb.MaCBNV "
                + "WHERE cb.MaCBNV = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maCBNV);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Map<String, Object> row = mapStaffRow(rs);
                row.put("roles", AuthDao.getInstance().loadActiveRoles(conn, maCBNV));
                return row;
            }
        }
    }

    public boolean accountExists(Connection conn, String maTaiKhoan) throws SQLException {
        String sql = "SELECT TOP (1) 1 FROM dbo.TAI_KHOAN WHERE MaTaiKhoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maTaiKhoan);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean emailExists(Connection conn, String email, String excludeMaTK) throws SQLException {
        String sql = excludeMaTK == null
                ? "SELECT TOP (1) 1 FROM dbo.TAI_KHOAN WHERE LOWER(EmailTruong) = LOWER(?)"
                : "SELECT TOP (1) 1 FROM dbo.TAI_KHOAN WHERE LOWER(EmailTruong) = LOWER(?) AND MaTaiKhoan <> ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            if (excludeMaTK != null) {
                ps.setString(2, excludeMaTK);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean facultyExistsAndActive(Connection conn, String maKhoa) throws SQLException {
        String sql = "SELECT TOP (1) 1 FROM dbo.KHOA WHERE MaKhoa = ? AND TrangThai = N'Đang áp dụng'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maKhoa);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean roleExistsAndActive(Connection conn, String maRole) throws SQLException {
        String sql = "SELECT TOP (1) 1 FROM dbo.VAI_TRO WHERE MaRole = ? AND TrangThai = N'Đang áp dụng'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maRole);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void insertStaff(Connection conn, String maCBNV, String matKhauHash, String hoTen,
                            String emailTruong, String phongBan, String chucDanh,
                            String maRole, String maKhoa) throws SQLException {
        String sqlTk = "INSERT INTO dbo.TAI_KHOAN (MaTaiKhoan, MatKhauHash, EmailTruong, CoDoiMK, CoKhoaCongHocPhi, TrangThaiTK) "
                + "VALUES (?, ?, ?, 0, 0, N'Đang hoạt động')";
        try (PreparedStatement ps = conn.prepareStatement(sqlTk)) {
            ps.setString(1, maCBNV);
            ps.setString(2, matKhauHash);
            ps.setString(3, emailTruong);
            ps.executeUpdate();
        }

        String sqlCb = "INSERT INTO dbo.CAN_BO_NHAN_VIEN (MaCBNV, MaKhoa, HoTen, EmailTruong, PhongBan, ChucDanh, TrangThaiCongTac) "
                + "VALUES (?, ?, ?, ?, ?, ?, N'Đang công tác')";
        try (PreparedStatement ps = conn.prepareStatement(sqlCb)) {
            ps.setString(1, maCBNV);
            if (maKhoa == null || maKhoa.isBlank()) {
                ps.setNull(2, Types.VARCHAR);
            } else {
                ps.setString(2, maKhoa);
            }
            ps.setNString(3, hoTen);
            ps.setString(4, emailTruong);
            ps.setNString(5, phongBan);
            if (chucDanh == null || chucDanh.isBlank()) {
                ps.setNull(6, Types.NVARCHAR);
            } else {
                ps.setNString(6, chucDanh);
            }
            ps.executeUpdate();
        }

        String sqlRole = "INSERT INTO dbo.TAI_KHOAN_VAI_TRO (MaTaiKhoan, MaRole, NgayGanVaiTro, TrangThai) "
                + "VALUES (?, ?, ?, N'Đang áp dụng')";
        try (PreparedStatement ps = conn.prepareStatement(sqlRole)) {
            ps.setString(1, maCBNV);
            ps.setString(2, maRole);
            ps.setTimestamp(3, TimeUtil.nowTimestamp());
            ps.executeUpdate();
        }
    }

    public void updateStaff(Connection conn, String maCBNV, String hoTen, String emailTruong,
                            String phongBan, String chucDanh, String maKhoa) throws SQLException {
        String sqlCb = "UPDATE dbo.CAN_BO_NHAN_VIEN "
                + "SET HoTen = ?, EmailTruong = ?, PhongBan = ?, ChucDanh = ?, MaKhoa = ? "
                + "WHERE MaCBNV = ?";
        try (PreparedStatement ps = conn.prepareStatement(sqlCb)) {
            ps.setNString(1, hoTen);
            ps.setString(2, emailTruong);
            ps.setNString(3, phongBan);
            if (chucDanh == null || chucDanh.isBlank()) {
                ps.setNull(4, Types.NVARCHAR);
            } else {
                ps.setNString(4, chucDanh);
            }
            if (maKhoa == null || maKhoa.isBlank()) {
                ps.setNull(5, Types.VARCHAR);
            } else {
                ps.setString(5, maKhoa);
            }
            ps.setString(6, maCBNV);
            ps.executeUpdate();
        }

        String sqlTk = "UPDATE dbo.TAI_KHOAN SET EmailTruong = ? WHERE MaTaiKhoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sqlTk)) {
            ps.setString(1, emailTruong);
            ps.setString(2, maCBNV);
            ps.executeUpdate();
        }
    }

    /**
     * Lists SV & GV accounts waiting for IT bulk provisioning (MatKhauHash IS NULL AND TrangThaiTK = 'Đã vô hiệu hóa').
     */
    public List<PendingProvisionAccount> listPendingProvisionAccounts(Connection conn, String doiTuongFilter) throws SQLException {
        List<PendingProvisionAccount> result = new ArrayList<>();
        boolean includeSv = doiTuongFilter == null || doiTuongFilter.isBlank()
                || "ALL".equalsIgnoreCase(doiTuongFilter) || "SINH_VIEN".equalsIgnoreCase(doiTuongFilter)
                || "Sinh viên".equalsIgnoreCase(doiTuongFilter);
        boolean includeGv = doiTuongFilter == null || doiTuongFilter.isBlank()
                || "ALL".equalsIgnoreCase(doiTuongFilter) || "GIANG_VIEN".equalsIgnoreCase(doiTuongFilter)
                || "Giảng viên".equalsIgnoreCase(doiTuongFilter);

        if (includeSv) {
            String sqlSv = "SELECT tk.MaTaiKhoan, sv.HoTen, tk.EmailTruong, sv.MaLopHC "
                    + "FROM dbo.TAI_KHOAN tk "
                    + "INNER JOIN dbo.SINH_VIEN sv ON sv.MaSV = tk.MaTaiKhoan "
                    + "WHERE tk.MatKhauHash IS NULL AND tk.TrangThaiTK = N'Đã vô hiệu hóa' "
                    + "ORDER BY tk.MaTaiKhoan";
            try (PreparedStatement ps = conn.prepareStatement(sqlSv);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PendingProvisionAccount p = new PendingProvisionAccount();
                    p.maTaiKhoan = rs.getString("MaTaiKhoan");
                    p.hoTen = rs.getNString("HoTen");
                    p.emailTruong = rs.getString("EmailTruong");
                    p.doiTuong = "Sinh viên";
                    p.donViLop = rs.getString("MaLopHC");
                    p.defaultRole = "ROLE_SINHVIEN";
                    p.nguonYeuCau = "P.ĐT yêu cầu cấp TK (YEU_CAU_CAP_TK)";
                    result.add(p);
                }
            }
        }

        if (includeGv) {
            String sqlGv = "SELECT tk.MaTaiKhoan, gv.HoTen, tk.EmailTruong, gv.MaKhoa "
                    + "FROM dbo.TAI_KHOAN tk "
                    + "INNER JOIN dbo.GIANG_VIEN gv ON gv.MaGV = tk.MaTaiKhoan "
                    + "WHERE tk.MatKhauHash IS NULL AND tk.TrangThaiTK = N'Đã vô hiệu hóa' "
                    + "ORDER BY tk.MaTaiKhoan";
            try (PreparedStatement ps = conn.prepareStatement(sqlGv);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PendingProvisionAccount p = new PendingProvisionAccount();
                    p.maTaiKhoan = rs.getString("MaTaiKhoan");
                    p.hoTen = rs.getNString("HoTen");
                    p.emailTruong = rs.getString("EmailTruong");
                    p.doiTuong = "Giảng viên";
                    p.donViLop = "Khoa " + rs.getString("MaKhoa");
                    p.defaultRole = "ROLE_GIANGVIEN";
                    p.nguonYeuCau = "P.ĐT yêu cầu cấp TK (YEU_CAU_CAP_TK)";
                    result.add(p);
                }
            }
        }
        return result;
    }

    public int insertProvisionRequest(Connection conn, String nguoiLap, String maThamChieu,
                                      String tieuDe, String chiTietDeXuat, String lyDo) throws SQLException {
        String sql = "INSERT INTO dbo.TO_TRINH_PHE_DUYET "
                + "(NguoiLap, LoaiToTrinh, MaThamChieu, TieuDe, ChiTietCu, ChiTietDeXuat, LyDo, NgayLap, TrangThai) "
                + "VALUES (?, N'YEU_CAU_CAP_TK', ?, ?, N'Chưa cấp TK', ?, ?, ?, N'Chờ IT cấp tài khoản')";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, nguoiLap);
            ps.setString(2, maThamChieu.length() > 50 ? maThamChieu.substring(0, 50) : maThamChieu);
            ps.setNString(3, tieuDe.length() > 250 ? tieuDe.substring(0, 250) : tieuDe);
            ps.setNString(4, chiTietDeXuat.length() > 500 ? chiTietDeXuat.substring(0, 500) : chiTietDeXuat);
            ps.setNString(5, lyDo.length() > 500 ? lyDo.substring(0, 500) : lyDo);
            ps.setTimestamp(6, TimeUtil.nowTimestamp());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void activateProvisionedAccount(Connection conn, String maTaiKhoan, String bcryptHash, String maRole) throws SQLException {
        String sqlTk = "UPDATE dbo.TAI_KHOAN "
                + "SET MatKhauHash = ?, CoDoiMK = 0, TrangThaiTK = N'Đang hoạt động' "
                + "WHERE MaTaiKhoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sqlTk)) {
            ps.setString(1, bcryptHash);
            ps.setString(2, maTaiKhoan);
            ps.executeUpdate();
        }

        // Upsert TAI_KHOAN_VAI_TRO (no DELETE)
        String sqlCheck = "SELECT TOP (1) 1 FROM dbo.TAI_KHOAN_VAI_TRO WHERE MaTaiKhoan = ? AND MaRole = ?";
        boolean exists;
        try (PreparedStatement ps = conn.prepareStatement(sqlCheck)) {
            ps.setString(1, maTaiKhoan);
            ps.setString(2, maRole);
            try (ResultSet rs = ps.executeQuery()) {
                exists = rs.next();
            }
        }

        if (exists) {
            String sqlUpd = "UPDATE dbo.TAI_KHOAN_VAI_TRO SET TrangThai = N'Đang áp dụng', NgayGanVaiTro = ? "
                    + "WHERE MaTaiKhoan = ? AND MaRole = ?";
            try (PreparedStatement ps = conn.prepareStatement(sqlUpd)) {
                ps.setTimestamp(1, TimeUtil.nowTimestamp());
                ps.setString(2, maTaiKhoan);
                ps.setString(3, maRole);
                ps.executeUpdate();
            }
        } else {
            String sqlIns = "INSERT INTO dbo.TAI_KHOAN_VAI_TRO (MaTaiKhoan, MaRole, NgayGanVaiTro, TrangThai) "
                    + "VALUES (?, ?, ?, N'Đang áp dụng')";
            try (PreparedStatement ps = conn.prepareStatement(sqlIns)) {
                ps.setString(1, maTaiKhoan);
                ps.setString(2, maRole);
                ps.setTimestamp(3, TimeUtil.nowTimestamp());
                ps.executeUpdate();
            }
        }
    }

    public int markProvisionRequestsCompletedIfNoPendingLeft(Connection conn) throws SQLException {
        String checkPending = "SELECT COUNT(*) FROM dbo.TAI_KHOAN WHERE MatKhauHash IS NULL AND TrangThaiTK = N'Đã vô hiệu hóa'";
        try (PreparedStatement ps = conn.prepareStatement(checkPending);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next() && rs.getInt(1) > 0) {
                return 0;
            }
        }
        String sql = "UPDATE dbo.TO_TRINH_PHE_DUYET "
                + "SET TrangThai = N'Đã hoàn tất' "
                + "WHERE LoaiToTrinh = N'YEU_CAU_CAP_TK' AND TrangThai = N'Chờ IT cấp tài khoản'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            return ps.executeUpdate();
        }
    }

    public AccountStatusRecord findAccountStatusRecord(Connection conn, String maTK) throws SQLException {
        String sql = "SELECT tk.MaTaiKhoan, tk.TrangThaiTK, cb.MaCBNV, cb.TrangThaiCongTac "
                + "FROM dbo.TAI_KHOAN tk "
                + "LEFT JOIN dbo.CAN_BO_NHAN_VIEN cb ON cb.MaCBNV = tk.MaTaiKhoan "
                + "WHERE tk.MaTaiKhoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maTK);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                AccountStatusRecord r = new AccountStatusRecord();
                r.maTaiKhoan = rs.getString("MaTaiKhoan");
                r.trangThaiTK = rs.getNString("TrangThaiTK");
                r.isStaff = rs.getString("MaCBNV") != null;
                r.trangThaiCongTac = rs.getNString("TrangThaiCongTac");
                return r;
            }
        }
    }

    public void updateAccountStatus(Connection conn, String maTK, String newTrangThaiTK,
                                    boolean syncStaff, String newTrangThaiCongTac) throws SQLException {
        String sqlTk = "UPDATE dbo.TAI_KHOAN SET TrangThaiTK = ? WHERE MaTaiKhoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sqlTk)) {
            ps.setNString(1, newTrangThaiTK);
            ps.setString(2, maTK);
            ps.executeUpdate();
        }
        if (syncStaff && newTrangThaiCongTac != null) {
            String sqlCb = "UPDATE dbo.CAN_BO_NHAN_VIEN SET TrangThaiCongTac = ? WHERE MaCBNV = ?";
            try (PreparedStatement ps = conn.prepareStatement(sqlCb)) {
                ps.setNString(1, newTrangThaiCongTac);
                ps.setString(2, maTK);
                ps.executeUpdate();
            }
        }
    }

    public List<Map<String, Object>> listLecturersForOverview(Connection conn) throws SQLException {
        String sql = "SELECT gv.MaGV, gv.HoTen, gv.EmailTruong, gv.MaKhoa, gv.HocVi, gv.TrangThaiGV, "
                + "CASE WHEN tk.MatKhauHash IS NULL THEN N'Chờ IT cấp TK' ELSE tk.TrangThaiTK END AS TrangThaiTaiKhoan "
                + "FROM dbo.GIANG_VIEN gv "
                + "INNER JOIN dbo.TAI_KHOAN tk ON tk.MaTaiKhoan = gv.MaGV "
                + "ORDER BY gv.MaGV";
        List<Map<String, Object>> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("maGV", rs.getString("MaGV"));
                m.put("hoTen", rs.getNString("HoTen"));
                m.put("emailTruong", rs.getString("EmailTruong"));
                m.put("maKhoa", rs.getString("MaKhoa"));
                m.put("hocVi", rs.getNString("HocVi"));
                m.put("trangThaiGV", rs.getNString("TrangThaiGV"));
                m.put("trangThaiTaiKhoan", rs.getNString("TrangThaiTaiKhoan"));
                m.put("roles", AuthDao.getInstance().loadActiveRoles(conn, rs.getString("MaGV")));
                list.add(m);
            }
        }
        return list;
    }

    private static Map<String, Object> mapStaffRow(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maCBNV", rs.getString("MaCBNV"));
        m.put("hoTen", rs.getNString("HoTen"));
        m.put("emailTruong", rs.getString("EmailTruong"));
        m.put("phongBan", rs.getNString("PhongBan"));
        m.put("chucDanh", rs.getNString("ChucDanh") == null ? "" : rs.getNString("ChucDanh"));
        m.put("maKhoa", rs.getString("MaKhoa"));
        m.put("trangThaiCongTac", rs.getNString("TrangThaiCongTac"));
        m.put("trangThaiTK", rs.getNString("TrangThaiTK"));
        m.put("coDoiMK", rs.getBoolean("CoDoiMK"));
        return m;
    }

    private static int bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        int i = 1;
        for (Object p : params) {
            ps.setNString(i++, String.valueOf(p));
        }
        return i;
    }
}
