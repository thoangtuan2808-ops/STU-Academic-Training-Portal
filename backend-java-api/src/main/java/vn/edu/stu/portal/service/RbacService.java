package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.AuthDao;
import vn.edu.stu.portal.dao.RbacDao;
import vn.edu.stu.portal.dao.StaffAccountDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Dynamic 4-table RBAC service (UC-04 | API-011, API-012, API-013).
 * Enforces anti-lockout invariant: the sole active IT account holding RBAC_ROLE_MANAGE cannot be stripped of it.
 */
public class RbacService {

    public static final String CRITICAL_RBAC_PERMISSION = "RBAC_ROLE_MANAGE";
    private static volatile RbacService instance;

    public static RbacService getInstance() {
        if (instance == null) {
            synchronized (RbacService.class) {
                if (instance == null) {
                    instance = new RbacService();
                }
            }
        }
        return instance;
    }

    /**
     * API-011 (GET): Lists all roles with assigned permissions, plus all 68 atomic permissions.
     */
    public Map<String, Object> listRolesAndPermissions() throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("roles", RbacDao.getInstance().listRolesWithDetails(conn));
            out.put("allPermissions", RbacDao.getInstance().listAllPermissions(conn));
            return out;
        }
    }

    /**
     * API-011 (POST): Creates a new dynamic role (ROLE_ prefix, uppercase/underscore, UNIQUE).
     */
    public Map<String, Object> createRole(AuthPrincipal actor, String maRoleRaw, String tenVaiTroRaw,
                                          String moTaRaw, List<String> initialPermissions) throws Exception {
        if (maRoleRaw == null || maRoleRaw.isBlank() || tenVaiTroRaw == null || tenVaiTroRaw.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng nhập đầy đủ mã vai trò và tên vai trò.");
        }
        String maRole = maRoleRaw.trim().toUpperCase(Locale.ROOT);
        if (!maRole.startsWith("ROLE_")) {
            maRole = "ROLE_" + maRole;
        }
        if (!ValidationUtil.isValidMaRole(maRole)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Mã vai trò phải bắt đầu bằng ROLE_, chỉ chứa chữ in hoa, chữ số và gạch dưới (tối đa 30 ký tự).");
        }
        String tenVaiTro = tenVaiTroRaw.trim();
        String moTa = moTaRaw == null ? "" : moTaRaw.trim();
        final String finalMaRole = maRole;

        return DataSourceProvider.inTransaction(conn -> {
            if (RbacDao.getInstance().findRoleById(conn, finalMaRole) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã vai trò [" + finalMaRole + "] đã tồn tại.");
            }
            List<String> validPerms = validatePermissionsAgainstCatalog(conn, initialPermissions);
            if (validPerms.isEmpty()) {
                validPerms = List.of("AUTH_SELF_PWD", "NOTI_VIEW");
            }
            RbacDao.getInstance().createRole(conn, finalMaRole, tenVaiTro, moTa, validPerms);
            Map<String, Object> created = RbacDao.getInstance().findRoleById(conn, finalMaRole);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Tạo Vai trò RBAC động mới", "VAI_TRO", finalMaRole,
                    null, created, "Tạo mới vai trò RBAC (UC-04 / API-011).");
            return created;
        });
    }

    /**
     * API-011 (PUT): Updates role metadata and/or soft status ('Đang áp dụng' / 'Ngừng áp dụng').
     */
    public Map<String, Object> updateRole(AuthPrincipal actor, String maRoleRaw, String tenVaiTroRaw,
                                          String moTaRaw, String trangThaiRaw) throws Exception {
        if (maRoleRaw == null || maRoleRaw.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu mã vai trò cần cập nhật.");
        }
        String maRole = maRoleRaw.trim().toUpperCase(Locale.ROOT);

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> oldRole = RbacDao.getInstance().findRoleById(conn, maRole);
            if (oldRole == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy vai trò [" + maRole + "].");
            }
            String tenVaiTro = (tenVaiTroRaw == null || tenVaiTroRaw.isBlank())
                    ? String.valueOf(oldRole.get("tenVaiTro")) : tenVaiTroRaw.trim();
            String moTa = moTaRaw != null ? moTaRaw.trim() : String.valueOf(oldRole.get("moTa"));
            String trangThai = (trangThaiRaw == null || trangThaiRaw.isBlank())
                    ? String.valueOf(oldRole.get("trangThai")) : trangThaiRaw.trim();

            if (!"Đang áp dụng".equals(trangThai) && !"Ngừng áp dụng".equals(trangThai)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Trạng thái vai trò chỉ chấp nhận 'Đang áp dụng' hoặc 'Ngừng áp dụng'.");
            }

            // Anti-lockout guard when deactivating a role carrying RBAC_ROLE_MANAGE
            if ("Ngừng áp dụng".equals(trangThai) && "Đang áp dụng".equals(oldRole.get("trangThai"))) {
                List<String> perms = RbacDao.getInstance().getRolePermissions(conn, maRole);
                if (perms.contains(CRITICAL_RBAC_PERMISSION)) {
                    int others = RbacDao.getInstance()
                            .countActiveAccountsWithPermissionExcludingRole(conn, CRITICAL_RBAC_PERMISSION, maRole);
                    if (others <= 0) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001,
                                "Không thể ngừng áp dụng vai trò [" + maRole + "] vì sẽ làm mất quyền "
                                        + CRITICAL_RBAC_PERMISSION + " của quản trị viên IT duy nhất đang hoạt động.");
                    }
                }
            }

            RbacDao.getInstance().updateRole(conn, maRole, tenVaiTro, moTa, trangThai);
            Map<String, Object> updated = RbacDao.getInstance().findRoleById(conn, maRole);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật Vai trò RBAC", "VAI_TRO", maRole,
                    oldRole, updated, "Cập nhật vai trò / xóa mềm BR-22 (UC-04 / API-011).");
            return updated;
        });
    }

    public Map<String, Object> toggleRoleStatus(AuthPrincipal actor, String maRoleRaw) throws Exception {
        String maRole = maRoleRaw == null ? "" : maRoleRaw.trim().toUpperCase(Locale.ROOT);
        try (Connection conn = DataSourceProvider.getConnection()) {
            Map<String, Object> oldRole = RbacDao.getInstance().findRoleById(conn, maRole);
            if (oldRole == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy vai trò [" + maRole + "].");
            }
            String nextStatus = "Đang áp dụng".equals(oldRole.get("trangThai")) ? "Ngừng áp dụng" : "Đang áp dụng";
            return updateRole(actor, maRole, null, null, nextStatus);
        }
    }

    /**
     * API-012: PUT /api/v1/admin/roles/{maRole}/permissions.
     */
    public Map<String, Object> updateRolePermissions(AuthPrincipal actor, String maRoleRaw,
                                                     List<String> maQuyenList) throws Exception {
        if (maRoleRaw == null || maRoleRaw.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu mã vai trò.");
        }
        if (maQuyenList == null) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu danh sách mã quyền (maQuyenList).");
        }
        String maRole = maRoleRaw.trim().toUpperCase(Locale.ROOT);

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> role = RbacDao.getInstance().findRoleById(conn, maRole);
            if (role == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy vai trò [" + maRole + "].");
            }

            List<String> oldPerms = RbacDao.getInstance().getRolePermissions(conn, maRole);
            List<String> validPerms = validatePermissionsAgainstCatalog(conn, maQuyenList);

            // Anti-lockout guard: prevent stripping RBAC_ROLE_MANAGE from sole active IT admin
            boolean hadCritical = oldPerms.contains(CRITICAL_RBAC_PERMISSION);
            boolean keepsCritical = validPerms.contains(CRITICAL_RBAC_PERMISSION);
            if (hadCritical && !keepsCritical) {
                int remainingAdmins = RbacDao.getInstance()
                        .countActiveAccountsWithPermissionExcludingRole(conn, CRITICAL_RBAC_PERMISSION, maRole);
                if (remainingAdmins <= 0) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Không được thu hồi quyền RBAC_ROLE_MANAGE khỏi vai trò [" + maRole
                                    + "] vì không còn tài khoản IT hoạt động nào khác giữ quyền này.");
                }
            }

            RbacDao.getInstance().syncRolePermissions(conn, maRole, validPerms);
            Map<String, Object> updated = RbacDao.getInstance().findRoleById(conn, maRole);

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật Ma trận 68 Quyền (RBAC)", "VAI_TRO_QUYEN_HAN", maRole,
                    Map.of("maRole", maRole, "permissions", oldPerms),
                    Map.of("maRole", maRole, "permissions", validPerms),
                    "Cập nhật danh sách quyền nguyên tử của vai trò (UC-04 / API-012).");
            return updated;
        });
    }

    /**
     * API-013: PUT /api/v1/admin/accounts/{maTK}/roles (multi-role concurrent assignment, soft revoke).
     */
    public Map<String, Object> updateAccountRoles(AuthPrincipal actor, String maTaiKhoanRaw,
                                                  List<String> targetRolesRaw) throws Exception {
        if (maTaiKhoanRaw == null || maTaiKhoanRaw.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu mã tài khoản.");
        }
        if (targetRolesRaw == null || targetRolesRaw.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tài khoản phải được gán ít nhất 01 vai trò đang áp dụng.");
        }
        String maTK = maTaiKhoanRaw.trim().toUpperCase(Locale.ROOT);
        Set<String> cleanRoles = new LinkedHashSet<>();
        for (String r : targetRolesRaw) {
            if (r != null && !r.isBlank()) {
                cleanRoles.add(r.trim().toUpperCase(Locale.ROOT));
            }
        }
        if (cleanRoles.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tài khoản phải có ít nhất 01 vai trò hợp lệ.");
        }
        List<String> targetRoles = new ArrayList<>(cleanRoles);

        return DataSourceProvider.inTransaction(conn -> {
            if (!StaffAccountDao.getInstance().accountExists(conn, maTK)) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy tài khoản [" + maTK + "].");
            }
            for (String role : targetRoles) {
                if (!StaffAccountDao.getInstance().roleExistsAndActive(conn, role)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Vai trò [" + role + "] không tồn tại hoặc đã ngừng áp dụng.");
                }
            }

            List<String> oldRoles = AuthDao.getInstance().loadActiveRoles(conn, maTK);
            boolean oldHadRbacManage = RbacDao.getInstance().anyRoleHasPermission(conn, oldRoles, CRITICAL_RBAC_PERMISSION);
            boolean newHasRbacManage = RbacDao.getInstance().anyRoleHasPermission(conn, targetRoles, CRITICAL_RBAC_PERMISSION);

            // Anti-lockout guard: prevent removing RBAC_ROLE_MANAGE from sole active IT admin
            if (oldHadRbacManage && !newHasRbacManage) {
                int otherActiveAdmins = RbacDao.getInstance()
                        .countActiveAccountsWithPermissionExcludingAccount(conn, CRITICAL_RBAC_PERMISSION, maTK);
                if (otherActiveAdmins <= 0) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Không thể thu hồi quyền RBAC_ROLE_MANAGE của tài khoản IT duy nhất đang hoạt động [" + maTK + "].");
                }
            }

            RbacDao.getInstance().syncAccountRoles(conn, maTK, targetRoles);

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Gán đa vai trò kiêm nhiệm", "TAI_KHOAN_VAI_TRO", maTK,
                    Map.of("maTaiKhoan", maTK, "roles", oldRoles),
                    Map.of("maTaiKhoan", maTK, "roles", targetRoles),
                    "Cập nhật vai trò kiêm nhiệm (thu hồi mềm BR-22 – UC-04 / API-013).");

            Map<String, Object> staff = StaffAccountDao.getInstance().findStaffById(conn, maTK);
            if (staff != null) {
                return staff;
            }
            Map<String, Object> generic = new LinkedHashMap<>();
            generic.put("maTaiKhoan", maTK);
            generic.put("maCBNV", maTK);
            generic.put("roles", targetRoles);
            return generic;
        });
    }

    private List<String> validatePermissionsAgainstCatalog(Connection conn, List<String> requested) throws Exception {
        if (requested == null || requested.isEmpty()) {
            return List.of();
        }
        Set<String> validCatalog = RbacDao.getInstance().loadValidPermissionCodes(conn);
        Set<String> validated = new LinkedHashSet<>();
        List<String> invalid = new ArrayList<>();
        for (String perm : requested) {
            if (perm == null || perm.isBlank()) {
                continue;
            }
            String p = perm.trim().toUpperCase(Locale.ROOT);
            if (!validCatalog.contains(p)) {
                invalid.add(p);
            } else {
                validated.add(p);
            }
        }
        if (!invalid.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Danh sách chứa mã quyền không tồn tại trong bảng QUYEN_HAN: " + String.join(", ", invalid));
        }
        return new ArrayList<>(validated);
    }
}
