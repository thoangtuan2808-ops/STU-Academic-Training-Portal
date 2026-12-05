window.STU = window.STU || {};

window.STU.Layout = (function () {
  const U = window.STU.Utils;
  const API = window.STU.ApiClient;

  const STUDENT_NAV = [
    { id: "notifications", href: "notifications.html", label: "Thông báo",  short: "Thông báo", icon: "bi-megaphone-fill" },
    { id: "profile",       href: "profile.html",       label: "Hồ sơ",      short: "Hồ sơ",     icon: "bi-person-vcard-fill" },
    { id: "curriculum",    href: "curriculum.html",    label: "CT Khung",   short: "CT Khung",  icon: "bi-diagram-3-fill" },
    { id: "registration",  href: "registration.html",  label: "ĐKHP",       short: "ĐKHP",      icon: "bi-journal-plus" },
    { id: "timetable",     href: "timetable.html",     label: "TKB & Thi",  short: "TKB/Thi",   icon: "bi-calendar2-week-fill" },
    { id: "finance",       href: "finance.html",       label: "Tài chính",  short: "Tài chính", icon: "bi-qr-code-scan", allowLocked: true },
    { id: "grades",        href: "grades.html",        label: "Bảng điểm",  short: "Điểm",      icon: "bi-award-fill" },
    { id: "student-ctsv",  href: "student-ctsv.html",  label: "CTSV & ĐRL", short: "CTSV/ĐRL",  icon: "bi-star-half" },
    { id: "graduation",    href: "graduation.html",    label: "Tốt nghiệp", short: "Tốt nghiệp",icon: "bi-mortarboard-fill" }
  ];

  function getLecturerNav(roles) {
    const items = [
      { id: "notifications",     href: "notifications.html",     label: "Thông báo",    short: "Thông báo", icon: "bi-megaphone-fill" },
      { id: "gv-timetable",      href: "gv-timetable.html",      label: "TKB & Dạy bù", short: "TKB",       icon: "bi-calendar2-week-fill" },
      { id: "gv-attendance",     href: "gv-attendance.html",     label: "Điểm danh",    short: "Điểm danh", icon: "bi-clipboard2-check-fill" },
      { id: "gv-midterm-grades", href: "gv-midterm-grades.html", label: "Điểm QT/GK",   short: "QT/GK",     icon: "bi-pencil-square" },
      { id: "gv-blind-grading",  href: "gv-blind-grading.html",  label: "Chấm phách",   short: "Chấm thi",  icon: "bi-incognito" },
      { id: "gv-thesis",         href: "gv-thesis.html",         label: "Khóa luận",    short: "Khóa luận", icon: "bi-mortarboard-fill" }
    ];
    if (roles.includes("ROLE_CVHT")) {
      items.push({ id: "cvht-portal", href: "cvht-portal.html", label: "CVHT & ĐRL", short: "CVHT/ĐRL", icon: "bi-people-fill" });
    }
    items.push({ id: "gv-profile", href: "gv-profile.html", label: "Hồ sơ GV", short: "Hồ sơ", icon: "bi-person-badge-fill" });
    return items;
  }

  function renderShell(activeId, user) {
    const roles = user.roles || [];
    const isStudent = roles.includes("ROLE_SINHVIEN");
    const isLocked = isStudent && !!user.feeLocked;
    const navItems = isStudent ? STUDENT_NAV : getLecturerNav(roles);
    const homeHref = window.STU.AuthGuard.getHomePage(user);
    const portalLabel = isStudent ? "Cổng Sinh viên STU" : (roles.includes("ROLE_CVHT") ? "Cổng Giảng viên & CVHT" : "Cổng Giảng viên STU");

    const roleBadges = isStudent
      ? (isLocked ? '<span class="badge bg-danger">Khóa cổng học phí</span>' : `<span class="badge ${U.statusBadgeClass(user.trangThaiHocVu)}">${U.escapeHtml(user.trangThaiHocVu)}</span>`)
      : roles.map((r) => `<span class="badge ${r === "ROLE_CVHT" ? "bg-info text-dark" : "bg-primary"}">${r === "ROLE_CVHT" ? "CVHT" : "Giảng viên"}</span>`).join(" ");

    const navHtml = navItems.map((item) => {
      const isActive = item.id === activeId;
      const lockedCls = (isLocked && !item.allowLocked) ? "fee-locked-link" : "";
      const icon = (isLocked && !item.allowLocked) ? "bi-lock-fill" : item.icon;
      return `<li class="nav-item">
        <a class="nav-link ${isActive ? "active" : ""} ${lockedCls}" href="${isLocked && !item.allowLocked ? "#" : item.href}">
          <i class="bi ${icon} me-1"></i>${item.label}
        </a>
      </li>`;
    }).join("");

    const mobilePick = isStudent
      ? [navItems[4], navItems[3], navItems[5], navItems[7], navItems[1]]
      : (roles.includes("ROLE_CVHT")
          ? [navItems[1], navItems[2], navItems[4], navItems[6], navItems[7]]
          : [navItems[1], navItems[2], navItems[3], navItems[4], navItems[5]]);

    const mobileHtml = mobilePick.filter(Boolean).map((item) => {
      const isActive = item.id === activeId;
      const lockedCls = (isLocked && !item.allowLocked) ? "fee-locked-link" : "";
      return `<a href="${isLocked && !item.allowLocked ? "#" : item.href}" class="${isActive ? "active" : ""} ${lockedCls}">
        <i class="bi ${isLocked && !item.allowLocked ? "bi-lock-fill" : item.icon} d-block fs-6"></i>${item.short}
      </a>`;
    }).join("");

    const headerEl = document.getElementById("stu-header");
    if (headerEl) {
      headerEl.innerHTML = `
        <nav class="navbar navbar-expand-xl stu-navbar py-2">
          <div class="container-fluid px-3 px-lg-4">
            <a class="navbar-brand d-flex align-items-center gap-2 text-white fw-bold" href="${homeHref}" style="font-size:15px;">
              <span class="stu-logo-badge">STU</span>
              <span class="d-none d-sm-inline">${portalLabel}</span>
            </a>
            <button class="navbar-toggler border-light" type="button" data-bs-toggle="collapse" data-bs-target="#stuMainNav">
              <span class="navbar-toggler-icon" style="filter:invert(1);"></span>
            </button>
            <div class="collapse navbar-collapse" id="stuMainNav">
              <ul class="navbar-nav me-auto mb-2 mb-xl-0 gap-1 ms-xl-3">${navHtml}</ul>
              <div class="d-flex align-items-center gap-2">
                ${roleBadges}
                <div class="dropdown">
                  <button class="btn btn-sm btn-outline-light dropdown-toggle d-flex align-items-center gap-2" data-bs-toggle="dropdown">
                    <i class="bi bi-person-circle"></i>
                    <span class="d-none d-md-inline">${U.escapeHtml(user.hoTen)} (${U.escapeHtml(user.maTaiKhoan)})</span>
                  </button>
                  <ul class="dropdown-menu dropdown-menu-end shadow-sm" style="font-size:13px;">
                    <li class="px-3 py-2 border-bottom">
                      <div class="fw-bold">${U.escapeHtml(user.hoTen)}</div>
                      <div class="text-muted" style="font-size:11.5px;">${U.escapeHtml(user.maTaiKhoan)} • ${U.escapeHtml(user.subTitle || user.maLopHC || "")}</div>
                    </li>
                    <li><a class="dropdown-item py-2" href="#" data-bs-toggle="modal" data-bs-target="#changePwdModal"><i class="bi bi-key me-2 text-primary"></i>Đổi mật khẩu</a></li>
                    ${window.STU.CONFIG.USE_MOCK ? `<li><a class="dropdown-item py-2 text-muted" href="#" id="btn-reset-mock"><i class="bi bi-arrow-counterclockwise me-2"></i>Đặt lại dữ liệu mẫu</a></li>` : ""}
                    <li><hr class="dropdown-divider my-1"></li>
                    <li><a class="dropdown-item py-2 text-danger fw-semibold" href="#" id="btn-logout"><i class="bi bi-box-arrow-right me-2"></i>Đăng xuất</a></li>
                  </ul>
                </div>
              </div>
            </div>
          </div>
        </nav>`;
    }

    const footerEl = document.getElementById("stu-footer");
    if (footerEl) {
      footerEl.innerHTML = `
        <footer class="mt-auto py-3 bg-white border-top text-center" style="font-size:12px;color:var(--stu-muted);">
          Trường Đại học Công nghệ Sài Gòn (STU) – Cổng thông tin Đào tạo Tín chỉ
        </footer>
        <div class="mobile-bottom-nav">${mobileHtml}</div>
        ${buildChangePasswordModalHtml()}`;
    }

    document.getElementById("btn-logout")?.addEventListener("click", async (e) => {
      e.preventDefault();
      try {
        await API.post("/auth/logout");
      } finally {
        API.clearSession();
        window.location.href = "login.html";
      }
    });

    document.getElementById("btn-reset-mock")?.addEventListener("click", (e) => {
      e.preventDefault();
      window.STU.MockDb.reset();
      U.showToast("Đã khôi phục dữ liệu mẫu về trạng thái ban đầu.", "info");
      setTimeout(() => window.location.reload(), 600);
    });

    const pwdForm = document.getElementById("form-change-password");
    if (pwdForm) {
      pwdForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        const currentPassword = document.getElementById("cp-current").value;
        const newPassword = document.getElementById("cp-new").value;
        const confirmPassword = document.getElementById("cp-confirm").value;
        if (newPassword !== confirmPassword) {
          U.showToast("Xác nhận mật khẩu mới không trùng khớp.", "danger");
          return;
        }
        const submitBtn = pwdForm.querySelector('button[type="submit"]');
        if (submitBtn) submitBtn.disabled = true;
        try {
          const res = await API.put("/auth/change-password", { currentPassword, newPassword });
          if (!res.success) { U.showToast(res.message, "danger"); return; }
          const sess = API.getSession();
          if (sess?.user) {
            sess.user.forceChangePassword = false;
            API.setSession(sess.token, sess.user);
          }
          U.showToast(res.message, "success");
          pwdForm.reset();
          bootstrap.Modal.getInstance(document.getElementById("changePwdModal"))?.hide();
        } finally {
          if (submitBtn) submitBtn.disabled = false;
        }
      });
    }
  }

  function buildChangePasswordModalHtml() {
    return `
      <div class="modal fade" id="changePwdModal" tabindex="-1">
        <div class="modal-dialog modal-dialog-centered">
          <form class="modal-content" id="form-change-password">
            <div class="modal-header" style="background:var(--stu-navy);color:#FFF;">
              <h6 class="modal-title fw-bold"><i class="bi bi-key-fill me-2"></i>Đổi mật khẩu cá nhân</h6>
              <button type="button" class="btn-close btn-close-white" data-bs-dismiss="modal"></button>
            </div>
            <div class="modal-body" style="font-size:13px;">
              <div class="mb-3">
                <label class="form-label fw-semibold">Mật khẩu hiện tại <span class="text-danger">*</span></label>
                <input type="password" class="form-control" id="cp-current" required placeholder="Nhập mật khẩu hiện tại">
              </div>
              <div class="mb-3">
                <label class="form-label fw-semibold">Mật khẩu mới <span class="text-danger">*</span></label>
                <input type="password" class="form-control" id="cp-new" required placeholder="Tối thiểu 8 ký tự, gồm chữ hoa, chữ thường, chữ số">
              </div>
              <div class="mb-2">
                <label class="form-label fw-semibold">Xác nhận mật khẩu mới <span class="text-danger">*</span></label>
                <input type="password" class="form-control" id="cp-confirm" required placeholder="Nhập lại mật khẩu mới">
              </div>
              <div class="text-muted" style="font-size:11.5px;"><i class="bi bi-shield-check text-success me-1"></i>Mật khẩu mới phải dài từ 8–64 ký tự, gồm chữ hoa, chữ thường, chữ số và khác mật khẩu cũ.</div>
            </div>
            <div class="modal-footer">
              <button type="button" class="btn btn-sm btn-outline-secondary" data-bs-dismiss="modal">Đóng</button>
              <button type="submit" class="btn btn-sm btn-stu-navy px-3">Lưu mật khẩu mới</button>
            </div>
          </form>
        </div>
      </div>`;
  }

  return { renderShell };
})();
