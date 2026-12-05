/**
 * AuthGuard & Role/Fee-Lock Guard (BR-01, BR-23, NFR-01)
 * - Hỗ trợ kiểm tra phiên, Idle/Absolute Timeout (8h)
 * - Cưỡng chế Khóa cổng học phí (BR-23) đối với Sinh viên
 * - Kiểm tra vai trò RBAC (hỗ trợ kiêm nhiệm ROLE_GIANGVIEN + ROLE_CVHT)
 */
window.STU = window.STU || {};

window.STU.AuthGuard = (function () {
  function getHomePage(user) {
    if (!user) return "login.html";
    const roles = user.roles || [];
    if (roles.includes("ROLE_SINHVIEN")) {
      return user.feeLocked ? "finance.html?locked=1" : "notifications.html";
    }
    if (roles.includes("ROLE_GIANGVIEN") || roles.includes("ROLE_CVHT")) {
      return "gv-timetable.html";
    }
    return "notifications.html";
  }

  function requireAuth(options = {}) {
    const { allowWhenFeeLocked = false, requiredAnyRoles = null } = options;
    const session = window.STU.ApiClient.getSession();
    if (!session || !session.user) {
      window.location.href = "login.html";
      return null;
    }

    const user = session.user;
    const CFG = window.STU.CONFIG;
    const now = Date.now();

    // Kiểm tra Absolute Timeout (8 giờ - NFR-01)
    const maxMs = (user.absoluteTimeoutHours || CFG.ABSOLUTE_TIMEOUT_HOURS || 8) * 3600 * 1000;
    if (user.loginAt && (now - user.loginAt) > maxMs) {
      window.STU.ApiClient.clearSession();
      window.location.href = "login.html?reason=timeout";
      return null;
    }

    // Kiểm tra Idle Timeout (NFR-01: 60 phút SV / 30 phút GV-CVHT)
    const isStudent = (user.roles || []).includes("ROLE_SINHVIEN");
    const idleMins = user.idleTimeoutMinutes || (isStudent ? CFG.IDLE_TIMEOUT_MINUTES_SV : CFG.IDLE_TIMEOUT_MINUTES_GV) || 60;
    const lastKey = CFG.STORAGE_KEYS.LAST_ACTIVITY || "stu_last_activity_at";
    const lastAct = Number(localStorage.getItem(lastKey) || user.loginAt || now);
    if ((now - lastAct) > idleMins * 60 * 1000) {
      window.STU.ApiClient.clearSession();
      window.location.href = "login.html?reason=timeout";
      return null;
    }
    localStorage.setItem(lastKey, String(now));
    if (!window.__stuIdleBound) {
      window.__stuIdleBound = true;
      const bump = () => window.STU.ApiClient.touchActivity?.();
      ["click", "keydown"].forEach((ev) => document.addEventListener(ev, bump, { passive: true }));
    }

    // Kiểm tra Khóa cổng quá hạn học phí (chỉ áp dụng cho Sinh viên - BR-23)
    if (user.feeLocked && !allowWhenFeeLocked) {
      window.location.href = "finance.html?locked=1";
      return null;
    }

    // Kiểm tra quyền vai trò truy cập trang
    if (Array.isArray(requiredAnyRoles) && requiredAnyRoles.length > 0) {
      const userRoles = user.roles || [];
      const ok = requiredAnyRoles.some((r) => userRoles.includes(r));
      if (!ok) {
        window.STU.Utils.showToast("Bạn không có quyền truy cập trang chức năng này (403 ERR-RBAC-001).", "danger", "403 Forbidden");
        setTimeout(() => { window.location.href = getHomePage(user); }, 900);
        return null;
      }
    }

    return user;
  }

  return { requireAuth, getHomePage };
})();
