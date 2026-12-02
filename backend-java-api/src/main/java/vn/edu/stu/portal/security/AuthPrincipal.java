package vn.edu.stu.portal.security;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Authenticated principal attached to HttpServletRequest after AuthAndRbacFilter passes.
 */
public class AuthPrincipal {

    private final String jti;
    private final String maTaiKhoan;
    private final String hoTen;
    private final String emailTruong;
    private final String maKhoa;
    private final Set<String> roles;
    private final Set<String> permissions;
    private final boolean feeLocked;
    private final String scope;
    private final int idleTimeoutMinutes;
    private final long issuedAtEpochSec;
    private final long absoluteExpiryEpochSec;

    public AuthPrincipal(String jti, String maTaiKhoan, String hoTen, String emailTruong, String maKhoa,
                         List<String> roles, List<String> permissions, boolean feeLocked, String scope,
                         int idleTimeoutMinutes, long issuedAtEpochSec, long absoluteExpiryEpochSec) {
        this.jti = jti;
        this.maTaiKhoan = maTaiKhoan;
        this.hoTen = hoTen;
        this.emailTruong = emailTruong;
        this.maKhoa = maKhoa;
        this.roles = roles == null ? Collections.emptySet() : Collections.unmodifiableSet(new LinkedHashSet<>(roles));
        this.permissions = permissions == null ? Collections.emptySet() : Collections.unmodifiableSet(new LinkedHashSet<>(permissions));
        this.feeLocked = feeLocked;
        this.scope = scope;
        this.idleTimeoutMinutes = idleTimeoutMinutes;
        this.issuedAtEpochSec = issuedAtEpochSec;
        this.absoluteExpiryEpochSec = absoluteExpiryEpochSec;
    }

    public String getJti() {
        return jti;
    }

    public String getMaTaiKhoan() {
        return maTaiKhoan;
    }

    public String getHoTen() {
        return hoTen;
    }

    public String getEmailTruong() {
        return emailTruong;
    }

    public String getMaKhoa() {
        return maKhoa;
    }

    public Set<String> getRoles() {
        return roles;
    }

    public Set<String> getPermissions() {
        return permissions;
    }

    public boolean isFeeLocked() {
        return feeLocked;
    }

    public String getScope() {
        return scope;
    }

    public int getIdleTimeoutMinutes() {
        return idleTimeoutMinutes;
    }

    public long getIssuedAtEpochSec() {
        return issuedAtEpochSec;
    }

    public long getAbsoluteExpiryEpochSec() {
        return absoluteExpiryEpochSec;
    }

    public boolean hasRole(String maRole) {
        return maRole != null && roles.contains(maRole);
    }

    public boolean hasPermission(String maQuyen) {
        return maQuyen != null && permissions.contains(maQuyen);
    }

    public boolean hasAnyPermission(String... maQuyenList) {
        if (maQuyenList == null) {
            return false;
        }
        for (String perm : maQuyenList) {
            if (hasPermission(perm)) {
                return true;
            }
        }
        return false;
    }
}
