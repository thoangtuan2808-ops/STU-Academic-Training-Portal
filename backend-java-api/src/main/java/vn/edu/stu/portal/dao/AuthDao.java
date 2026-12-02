package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC DAO for authentication, OTP recovery, and realtime RBAC/Fee-Lock state lookup (UC-01, UC-02).
 */
public class AuthDao {

    private static volatile AuthDao instance;

    public static AuthDao getInstance() {
        if (instance == null) {
            synchronized (AuthDao.class) {
                if (instance == null) {
                    instance = new AuthDao();
                }
            }
        }
        return instance;
    }

    public static final class RealtimeAuthState {
        private final String maTaiKhoan;
        private final String hoTen;
        private final String emailTruong;
        private final String maKhoa;
        private final boolean active;
        private final boolean feeLocked;
        private final List<String> roles;
        private final List<String> permissions;

        public RealtimeAuthState(String maTaiKhoan, String hoTen, String emailTruong, String maKhoa,
                                 boolean active, boolean feeLocked, List<String> roles, List<String> permissions) {
            this.maTaiKhoan = maTaiKhoan;
            this.hoTen = hoTen;
            this.emailTruong = emailTruong;
            this.maKhoa = maKhoa;
            this.active = active;
            this.feeLocked = feeLocked;
            this.roles = roles;
            this.permissions = permissions;
        }

        public String getMaTaiKhoan() { return maTaiKhoan; }
        public String getHoTen() { return hoTen; }
        public String getEmailTruong() { return emailTruong; }
        public String getMaKhoa() { return maKhoa; }
        public boolean isActive() { return active; }
        public boolean isFeeLocked() { return feeLocked; }
        public List<String> getRoles() { return roles; }
        public List<String> getPermissions() { return permissions; }
    }

    public static final class AccountAuthRecord {
        public String maTaiKhoan;
        public String matKhauHash;
        public String emailTruong;
        public boolean coDoiMK;
        public String maOTPHash;
        public LocalDateTime hanOTP;
        public int soLanSaiOTP;
        public boolean coKhoaCongHocPhi;
        public String trangThaiTK;
        public String hoTen;
        public String phongBan;
        public String maKhoa;
        public String tenKhoa;
        public String maLopHC;
        public String hocVi;
        public String trangThaiHocVu;
        public List<String> roles = new ArrayList<>();
        public List<String> permissions = new ArrayList<>();

        public boolean isActive() {
            return "Đang hoạt động".equals(trangThaiTK);
        }
    }

    /**
     * Loads full account profile, BCrypt hashes, OTP state, and active RBAC roles & permissions.
     */
    public AccountAuthRecord findAccountForAuth(String maTaiKhoan) throws SQLException {
        String sql = "SELECT tk.MaTaiKhoan, tk.MatKhauHash, tk.EmailTruong, tk.CoDoiMK, "
                + "tk.MaOTPHash, tk.HanOTP, tk.SoLanSaiOTP, tk.CoKhoaCongHocPhi, tk.TrangThaiTK, "
                + "COALESCE(cb.HoTen, gv.HoTen, sv.HoTen, tk.MaTaiKhoan) AS HoTen, "
                + "COALESCE(cb.PhongBan, kGv.TenKhoa, kSv.TenKhoa, N'Trường Đại học Công nghệ Sài Gòn') AS PhongBan, "
                + "COALESCE(cb.MaKhoa, gv.MaKhoa, nSv.MaKhoa) AS MaKhoa, "
                + "COALESCE(kCb.TenKhoa, kGv.TenKhoa, kSv.TenKhoa) AS TenKhoa, "
                + "sv.MaLopHC, gv.HocVi, "
                + "COALESCE(sv.TrangThaiHocVu, gv.TrangThaiGV, cb.TrangThaiCongTac) AS TrangThaiHocVu "
                + "FROM dbo.TAI_KHOAN tk "
                + "LEFT JOIN dbo.CAN_BO_NHAN_VIEN cb ON cb.MaCBNV = tk.MaTaiKhoan "
                + "LEFT JOIN dbo.KHOA kCb ON kCb.MaKhoa = cb.MaKhoa "
                + "LEFT JOIN dbo.GIANG_VIEN gv ON gv.MaGV = tk.MaTaiKhoan "
                + "LEFT JOIN dbo.KHOA kGv ON kGv.MaKhoa = gv.MaKhoa "
                + "LEFT JOIN dbo.SINH_VIEN sv ON sv.MaSV = tk.MaTaiKhoan "
                + "LEFT JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                + "LEFT JOIN dbo.NGANH nSv ON nSv.MaNganh = lhc.MaNganh "
                + "LEFT JOIN dbo.KHOA kSv ON kSv.MaKhoa = nSv.MaKhoa "
                + "WHERE tk.MaTaiKhoan = ?";

        try (Connection conn = DataSourceProvider.getConnection()) {
            AccountAuthRecord rec = null;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, maTaiKhoan);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        rec = new AccountAuthRecord();
                        rec.maTaiKhoan = rs.getString("MaTaiKhoan");
                        rec.matKhauHash = rs.getString("MatKhauHash");
                        rec.emailTruong = rs.getString("EmailTruong");
                        rec.coDoiMK = rs.getBoolean("CoDoiMK");
                        rec.maOTPHash = rs.getString("MaOTPHash");
                        rec.hanOTP = TimeUtil.fromTimestamp(rs.getTimestamp("HanOTP"));
                        rec.soLanSaiOTP = rs.getInt("SoLanSaiOTP");
                        rec.coKhoaCongHocPhi = rs.getBoolean("CoKhoaCongHocPhi");
                        rec.trangThaiTK = rs.getNString("TrangThaiTK");
                        rec.hoTen = rs.getNString("HoTen");
                        rec.phongBan = rs.getNString("PhongBan");
                        rec.maKhoa = rs.getString("MaKhoa");
                        rec.tenKhoa = rs.getNString("TenKhoa");
                        rec.maLopHC = rs.getString("MaLopHC");
                        rec.hocVi = rs.getNString("HocVi");
                        rec.trangThaiHocVu = rs.getNString("TrangThaiHocVu");
                    }
                }
            }
            if (rec == null) {
                return null;
            }
            rec.roles = loadActiveRoles(conn, rec.maTaiKhoan);
            rec.permissions = loadActivePermissions(conn, rec.maTaiKhoan);
            return rec;
        }
    }

    /**
     * Fast realtime check invoked by AuthAndRbacFilter on every protected request.
     */
    public RealtimeAuthState loadRealtimeAuthState(String maTaiKhoan) throws SQLException {
        String sql = "SELECT tk.MaTaiKhoan, tk.EmailTruong, tk.TrangThaiTK, tk.CoKhoaCongHocPhi, "
                + "COALESCE(cb.HoTen, gv.HoTen, sv.HoTen, tk.MaTaiKhoan) AS HoTen, "
                + "COALESCE(cb.MaKhoa, gv.MaKhoa, nSv.MaKhoa) AS MaKhoa "
                + "FROM dbo.TAI_KHOAN tk "
                + "LEFT JOIN dbo.CAN_BO_NHAN_VIEN cb ON cb.MaCBNV = tk.MaTaiKhoan "
                + "LEFT JOIN dbo.GIANG_VIEN gv ON gv.MaGV = tk.MaTaiKhoan "
                + "LEFT JOIN dbo.SINH_VIEN sv ON sv.MaSV = tk.MaTaiKhoan "
                + "LEFT JOIN dbo.LOP_HANH_CHINH lhc ON lhc.MaLopHC = sv.MaLopHC "
                + "LEFT JOIN dbo.NGANH nSv ON nSv.MaNganh = lhc.MaNganh "
                + "WHERE tk.MaTaiKhoan = ?";

        try (Connection conn = DataSourceProvider.getConnection()) {
            String dbMaTK;
            String email;
            String trangThai;
            boolean feeLocked;
            String hoTen;
            String maKhoa;

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, maTaiKhoan);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return null;
                    }
                    dbMaTK = rs.getString("MaTaiKhoan");
                    email = rs.getString("EmailTruong");
                    trangThai = rs.getNString("TrangThaiTK");
                    feeLocked = rs.getBoolean("CoKhoaCongHocPhi");
                    hoTen = rs.getNString("HoTen");
                    maKhoa = rs.getString("MaKhoa");
                }
            }

            boolean active = "Đang hoạt động".equals(trangThai);
            List<String> roles = active ? loadActiveRoles(conn, dbMaTK) : List.of();
            List<String> permissions = active ? loadActivePermissions(conn, dbMaTK) : List.of();
            return new RealtimeAuthState(dbMaTK, hoTen, email, maKhoa, active, feeLocked, roles, permissions);
        }
    }

    public List<String> loadActiveRoles(Connection conn, String maTaiKhoan) throws SQLException {
        String sql = "SELECT tkvt.MaRole "
                + "FROM dbo.TAI_KHOAN_VAI_TRO tkvt "
                + "INNER JOIN dbo.VAI_TRO vt ON vt.MaRole = tkvt.MaRole "
                + "WHERE tkvt.MaTaiKhoan = ? "
                + "  AND tkvt.TrangThai = N'Đang áp dụng' "
                + "  AND vt.TrangThai = N'Đang áp dụng' "
                + "ORDER BY tkvt.MaRole";
        List<String> roles = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maTaiKhoan);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    roles.add(rs.getString("MaRole"));
                }
            }
        }
        return roles;
    }

    public List<String> loadActivePermissions(Connection conn, String maTaiKhoan) throws SQLException {
        String sql = "SELECT DISTINCT vtqh.MaQuyen "
                + "FROM dbo.TAI_KHOAN_VAI_TRO tkvt "
                + "INNER JOIN dbo.VAI_TRO vt ON vt.MaRole = tkvt.MaRole "
                + "INNER JOIN dbo.VAI_TRO_QUYEN_HAN vtqh ON vtqh.MaRole = vt.MaRole "
                + "WHERE tkvt.MaTaiKhoan = ? "
                + "  AND tkvt.TrangThai = N'Đang áp dụng' "
                + "  AND vt.TrangThai = N'Đang áp dụng' "
                + "ORDER BY vtqh.MaQuyen";
        List<String> perms = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maTaiKhoan);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    perms.add(rs.getString("MaQuyen"));
                }
            }
        }
        return perms;
    }

    public void updatePasswordAndClearOtp(Connection conn, String maTaiKhoan, String newBcryptHash) throws SQLException {
        String sql = "UPDATE dbo.TAI_KHOAN "
                + "SET MatKhauHash = ?, CoDoiMK = 1, MaOTPHash = NULL, HanOTP = NULL, SoLanSaiOTP = 0 "
                + "WHERE MaTaiKhoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newBcryptHash);
            ps.setString(2, maTaiKhoan);
            ps.executeUpdate();
        }
    }

    public void saveOtp(Connection conn, String maTaiKhoan, String otpBcryptHash, LocalDateTime hanOtp) throws SQLException {
        String sql = "UPDATE dbo.TAI_KHOAN "
                + "SET MaOTPHash = ?, HanOTP = ?, SoLanSaiOTP = 0 "
                + "WHERE MaTaiKhoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, otpBcryptHash);
            ps.setTimestamp(2, TimeUtil.toTimestamp(hanOtp));
            ps.setString(3, maTaiKhoan);
            ps.executeUpdate();
        }
    }

    public void recordWrongOtpAttempt(Connection conn, String maTaiKhoan, int newWrongCount, boolean invalidate) throws SQLException {
        int clamped = Math.min(5, Math.max(0, newWrongCount));
        String sql = invalidate
                ? "UPDATE dbo.TAI_KHOAN SET SoLanSaiOTP = ?, MaOTPHash = NULL, HanOTP = NULL WHERE MaTaiKhoan = ?"
                : "UPDATE dbo.TAI_KHOAN SET SoLanSaiOTP = ? WHERE MaTaiKhoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clamped);
            ps.setString(2, maTaiKhoan);
            ps.executeUpdate();
        }
    }

    public void clearExpiredOtp(Connection conn, String maTaiKhoan) throws SQLException {
        String sql = "UPDATE dbo.TAI_KHOAN SET MaOTPHash = NULL, HanOTP = NULL WHERE MaTaiKhoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maTaiKhoan);
            ps.executeUpdate();
        }
    }
}
