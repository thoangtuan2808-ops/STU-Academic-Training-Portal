package vn.edu.stu.portal.dao;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dynamic 4-table RBAC DAO (VAI_TRO, QUYEN_HAN, VAI_TRO_QUYEN_HAN, TAI_KHOAN_VAI_TRO)
 * for UC-04 | API-011, API-012, API-013.
 */
public class RbacDao {

    private static volatile RbacDao instance;

    public static RbacDao getInstance() {
        if (instance == null) {
            synchronized (RbacDao.class) {
                if (instance == null) {
                    instance = new RbacDao();
                }
            }
        }
        return instance;
    }

    public List<Map<String, Object>> listAllPermissions(Connection conn) throws SQLException {
        String sql = "SELECT MaQuyen, TenQuyen, NhomChucNang, MoTa FROM dbo.QUYEN_HAN ORDER BY NhomChucNang, MaQuyen";
        List<Map<String, Object>> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("maQuyen", rs.getString("MaQuyen"));
                m.put("tenQuyen", rs.getNString("TenQuyen"));
                m.put("nhomChucNang", rs.getNString("NhomChucNang"));
                m.put("nhomPhanHe", rs.getNString("NhomChucNang")); // Portal 2 alias
                m.put("moTa", rs.getNString("MoTa") == null ? "" : rs.getNString("MoTa"));
                list.add(m);
            }
        }
        return list;
    }

    public Set<String> loadValidPermissionCodes(Connection conn) throws SQLException {
        String sql = "SELECT MaQuyen FROM dbo.QUYEN_HAN";
        Set<String> set = new HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                set.add(rs.getString("MaQuyen"));
            }
        }
        return set;
    }

    public List<Map<String, Object>> listRolesWithDetails(Connection conn) throws SQLException {
        String sql = "SELECT vt.MaRole, vt.TenVaiTro, vt.MoTa, vt.TrangThai, "
                + "(SELECT COUNT(*) FROM dbo.TAI_KHOAN_VAI_TRO tkvt "
                + " INNER JOIN dbo.TAI_KHOAN tk ON tk.MaTaiKhoan = tkvt.MaTaiKhoan "
                + " WHERE tkvt.MaRole = vt.MaRole AND tkvt.TrangThai = N'Đang áp dụng' AND tk.TrangThaiTK = N'Đang hoạt động') AS SoTaiKhoan "
                + "FROM dbo.VAI_TRO vt ORDER BY vt.MaRole";
        List<Map<String, Object>> roles = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String maRole = rs.getString("MaRole");
                List<String> assigned = getRolePermissions(conn, maRole);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("maRole", maRole);
                m.put("tenVaiTro", rs.getNString("TenVaiTro"));
                m.put("moTa", rs.getNString("MoTa") == null ? "" : rs.getNString("MoTa"));
                m.put("trangThai", rs.getNString("TrangThai"));
                m.put("soTaiKhoan", rs.getInt("SoTaiKhoan"));
                m.put("soQuyenGan", assigned.size());
                m.put("assignedPermissions", assigned);
                m.put("permissions", assigned);
                roles.add(m);
            }
        }
        return roles;
    }

    public Map<String, Object> findRoleById(Connection conn, String maRole) throws SQLException {
        String sql = "SELECT vt.MaRole, vt.TenVaiTro, vt.MoTa, vt.TrangThai, "
                + "(SELECT COUNT(*) FROM dbo.TAI_KHOAN_VAI_TRO tkvt "
                + " INNER JOIN dbo.TAI_KHOAN tk ON tk.MaTaiKhoan = tkvt.MaTaiKhoan "
                + " WHERE tkvt.MaRole = vt.MaRole AND tkvt.TrangThai = N'Đang áp dụng' AND tk.TrangThaiTK = N'Đang hoạt động') AS SoTaiKhoan "
                + "FROM dbo.VAI_TRO vt WHERE vt.MaRole = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maRole);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                List<String> assigned = getRolePermissions(conn, maRole);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("maRole", rs.getString("MaRole"));
                m.put("tenVaiTro", rs.getNString("TenVaiTro"));
                m.put("moTa", rs.getNString("MoTa") == null ? "" : rs.getNString("MoTa"));
                m.put("trangThai", rs.getNString("TrangThai"));
                m.put("soTaiKhoan", rs.getInt("SoTaiKhoan"));
                m.put("soQuyenGan", assigned.size());
                m.put("assignedPermissions", assigned);
                m.put("permissions", assigned);
                return m;
            }
        }
    }

    public List<String> getRolePermissions(Connection conn, String maRole) throws SQLException {
        String sql = "SELECT MaQuyen FROM dbo.VAI_TRO_QUYEN_HAN WHERE MaRole = ? ORDER BY MaQuyen";
        List<String> perms = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maRole);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    perms.add(rs.getString("MaQuyen"));
                }
            }
        }
        return perms;
    }

    public void createRole(Connection conn, String maRole, String tenVaiTro, String moTa, List<String> initialPermissions)
            throws SQLException {
        String sql = "INSERT INTO dbo.VAI_TRO (MaRole, TenVaiTro, MoTa, TrangThai) VALUES (?, ?, ?, N'Đang áp dụng')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maRole);
            ps.setNString(2, tenVaiTro);
            if (moTa == null || moTa.isBlank()) {
                ps.setNull(3, Types.NVARCHAR);
            } else {
                ps.setNString(3, moTa);
            }
            ps.executeUpdate();
        }
        if (initialPermissions != null && !initialPermissions.isEmpty()) {
            String insPerm = "INSERT INTO dbo.VAI_TRO_QUYEN_HAN (MaRole, MaQuyen, NgayCapQuyen) VALUES (?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(insPerm)) {
                for (String p : new LinkedHashSet<>(initialPermissions)) {
                    ps.setString(1, maRole);
                    ps.setString(2, p);
                    ps.setTimestamp(3, TimeUtil.nowTimestamp());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
    }

    public void updateRole(Connection conn, String maRole, String tenVaiTro, String moTa, String trangThai)
            throws SQLException {
        String sql = "UPDATE dbo.VAI_TRO SET TenVaiTro = ?, MoTa = ?, TrangThai = ? WHERE MaRole = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, tenVaiTro);
            if (moTa == null || moTa.isBlank()) {
                ps.setNull(2, Types.NVARCHAR);
            } else {
                ps.setNString(2, moTa);
            }
            ps.setNString(3, trangThai);
            ps.setString(4, maRole);
            ps.executeUpdate();
        }
    }

    /**
     * Synchronizes VAI_TRO_QUYEN_HAN for a role (API-012).
     * Falls back to dbo.sp_RbacSyncRolePermissions if DB login has DENY DELETE on schema dbo.
     */
    public void syncRolePermissions(Connection conn, String maRole, List<String> targetPermissions) throws SQLException {
        Set<String> current = new LinkedHashSet<>(getRolePermissions(conn, maRole));
        Set<String> target = new LinkedHashSet<>(targetPermissions);

        List<String> toAdd = new ArrayList<>();
        for (String p : target) {
            if (!current.contains(p)) {
                toAdd.add(p);
            }
        }
        List<String> toRemove = new ArrayList<>();
        for (String p : current) {
            if (!target.contains(p)) {
                toRemove.add(p);
            }
        }

        if (!toRemove.isEmpty()) {
            try {
                String delSql = "DELETE FROM dbo.VAI_TRO_QUYEN_HAN WHERE MaRole = ? AND MaQuyen = ?";
                try (PreparedStatement ps = conn.prepareStatement(delSql)) {
                    for (String p : toRemove) {
                        ps.setString(1, maRole);
                        ps.setString(2, p);
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
            } catch (SQLException ex) {
                if (ex.getErrorCode() == 229) {
                    // Fallback to ownership-chained stored procedure when connected as least-privilege stu_api_user
                    try (CallableStatement cs = conn.prepareCall("{call dbo.sp_RbacSyncRolePermissions(?, ?)}")) {
                        cs.setString(1, maRole);
                        cs.setString(2, String.join(",", target));
                        cs.execute();
                        return;
                    } catch (SQLException spEx) {
                        throw AppException.of(ErrorCodes.ERR_DATA_002,
                                "Tài khoản CSDL hiện tại chưa được cấp quyền đồng bộ bảng nối VAI_TRO_QUYEN_HAN "
                                        + "(vui lòng chạy script tạo dbo.sp_RbacSyncRolePermissions hoặc dùng tài khoản dbo).");
                    }
                }
                throw ex;
            }
        }

        if (!toAdd.isEmpty()) {
            String insSql = "INSERT INTO dbo.VAI_TRO_QUYEN_HAN (MaRole, MaQuyen, NgayCapQuyen) VALUES (?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(insSql)) {
                for (String p : toAdd) {
                    ps.setString(1, maRole);
                    ps.setString(2, p);
                    ps.setTimestamp(3, TimeUtil.nowTimestamp());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
    }

    /**
     * Soft-synchronizes TAI_KHOAN_VAI_TRO (API-013) without ever issuing DELETE (BR-22 compliant).
     * Uses CHECK-valid values: N'Đang áp dụng' and N'Ngừng áp dụng'.
     */
    public void syncAccountRoles(Connection conn, String maTaiKhoan, List<String> targetRoles) throws SQLException {
        Set<String> target = new LinkedHashSet<>(targetRoles);
        Map<String, String> existing = new LinkedHashMap<>();
        String selSql = "SELECT MaRole, TrangThai FROM dbo.TAI_KHOAN_VAI_TRO WHERE MaTaiKhoan = ?";
        try (PreparedStatement ps = conn.prepareStatement(selSql)) {
            ps.setString(1, maTaiKhoan);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    existing.put(rs.getString("MaRole"), rs.getNString("TrangThai"));
                }
            }
        }

        // Revoke roles removed from target list (Soft update -> N'Ngừng áp dụng')
        String revokeSql = "UPDATE dbo.TAI_KHOAN_VAI_TRO SET TrangThai = N'Ngừng áp dụng' WHERE MaTaiKhoan = ? AND MaRole = ?";
        try (PreparedStatement ps = conn.prepareStatement(revokeSql)) {
            boolean hasRevoke = false;
            for (Map.Entry<String, String> e : existing.entrySet()) {
                if (!target.contains(e.getKey()) && "Đang áp dụng".equals(e.getValue())) {
                    ps.setString(1, maTaiKhoan);
                    ps.setString(2, e.getKey());
                    ps.addBatch();
                    hasRevoke = true;
                }
            }
            if (hasRevoke) {
                ps.executeBatch();
            }
        }

        // Reactivate or insert roles in target list
        String reactivateSql = "UPDATE dbo.TAI_KHOAN_VAI_TRO SET TrangThai = N'Đang áp dụng', NgayGanVaiTro = ? WHERE MaTaiKhoan = ? AND MaRole = ?";
        String insertSql = "INSERT INTO dbo.TAI_KHOAN_VAI_TRO (MaTaiKhoan, MaRole, NgayGanVaiTro, TrangThai) VALUES (?, ?, ?, N'Đang áp dụng')";
        for (String role : target) {
            if (existing.containsKey(role)) {
                if (!"Đang áp dụng".equals(existing.get(role))) {
                    try (PreparedStatement ps = conn.prepareStatement(reactivateSql)) {
                        ps.setTimestamp(1, TimeUtil.nowTimestamp());
                        ps.setString(2, maTaiKhoan);
                        ps.setString(3, role);
                        ps.executeUpdate();
                    }
                }
            } else {
                try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                    ps.setString(1, maTaiKhoan);
                    ps.setString(2, role);
                    ps.setTimestamp(3, TimeUtil.nowTimestamp());
                    ps.executeUpdate();
                }
            }
        }
    }

    /**
     * Counts active accounts retaining a specific permission via any active role OTHER than excludedMaRole.
     */
    public int countActiveAccountsWithPermissionExcludingRole(Connection conn, String maQuyen, String excludedMaRole)
            throws SQLException {
        String sql = "SELECT COUNT(DISTINCT tk.MaTaiKhoan) "
                + "FROM dbo.TAI_KHOAN tk "
                + "INNER JOIN dbo.TAI_KHOAN_VAI_TRO tkvt ON tkvt.MaTaiKhoan = tk.MaTaiKhoan AND tkvt.TrangThai = N'Đang áp dụng' "
                + "INNER JOIN dbo.VAI_TRO vt ON vt.MaRole = tkvt.MaRole AND vt.TrangThai = N'Đang áp dụng' "
                + "INNER JOIN dbo.VAI_TRO_QUYEN_HAN vtqh ON vtqh.MaRole = vt.MaRole "
                + "WHERE tk.TrangThaiTK = N'Đang hoạt động' AND vtqh.MaQuyen = ? AND vt.MaRole <> ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maQuyen);
            ps.setString(2, excludedMaRole);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /**
     * Counts active accounts OTHER than excludedMaTK that currently hold the given permission.
     */
    public int countActiveAccountsWithPermissionExcludingAccount(Connection conn, String maQuyen, String excludedMaTK)
            throws SQLException {
        String sql = "SELECT COUNT(DISTINCT tk.MaTaiKhoan) "
                + "FROM dbo.TAI_KHOAN tk "
                + "INNER JOIN dbo.TAI_KHOAN_VAI_TRO tkvt ON tkvt.MaTaiKhoan = tk.MaTaiKhoan AND tkvt.TrangThai = N'Đang áp dụng' "
                + "INNER JOIN dbo.VAI_TRO vt ON vt.MaRole = tkvt.MaRole AND vt.TrangThai = N'Đang áp dụng' "
                + "INNER JOIN dbo.VAI_TRO_QUYEN_HAN vtqh ON vtqh.MaRole = vt.MaRole "
                + "WHERE tk.TrangThaiTK = N'Đang hoạt động' AND vtqh.MaQuyen = ? AND tk.MaTaiKhoan <> ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, maQuyen);
            ps.setString(2, excludedMaTK);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public boolean anyRoleHasPermission(Connection conn, List<String> roles, String maQuyen) throws SQLException {
        if (roles == null || roles.isEmpty()) {
            return false;
        }
        String sql = "SELECT TOP (1) 1 FROM dbo.VAI_TRO_QUYEN_HAN vtqh "
                + "INNER JOIN dbo.VAI_TRO vt ON vt.MaRole = vtqh.MaRole "
                + "WHERE vtqh.MaRole = ? AND vtqh.MaQuyen = ? AND vt.TrangThai = N'Đang áp dụng'";
        for (String role : roles) {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, role);
                ps.setString(2, maQuyen);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public List<Map<String, Object>> listRolesStandalone() throws SQLException {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return listRolesWithDetails(conn);
        }
    }
}
