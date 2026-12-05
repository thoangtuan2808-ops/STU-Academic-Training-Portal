document.addEventListener("DOMContentLoaded", () => {
  const API = window.STU.ApiClient;
  const U = window.STU.Utils;

  // Nếu đã đăng nhập, điều hướng thẳng vào cổng tương ứng
  const existing = API.getSession();
  if (existing?.user) {
    window.location.href = window.STU.AuthGuard.getHomePage(existing.user);
    return;
  }

  const params = new URLSearchParams(window.location.search);
  if (params.get("reason") === "timeout") {
    U.showToast("Phiên làm việc đã hết hạn. Vui lòng đăng nhập lại.", "warn", "Hết phiên đăng nhập");
  }

  // Toggle ẩn/hiện mật khẩu
  const toggleBtn = document.getElementById("btn-toggle-pwd");
  const pwdInput = document.getElementById("login-password");
  toggleBtn?.addEventListener("click", () => {
    const isPwd = pwdInput.type === "password";
    pwdInput.type = isPwd ? "text" : "password";
    toggleBtn.innerHTML = isPwd ? '<i class="bi bi-eye-slash"></i>' : '<i class="bi bi-eye"></i>';
  });

  // Nút điền nhanh 3 tài khoản Demo
  document.querySelectorAll("[data-demo-user]").forEach((btn) => {
    btn.addEventListener("click", () => {
      document.getElementById("login-username").value = btn.dataset.demoUser;
      document.getElementById("login-password").value = "Stu@2026";
      U.showToast(`Đã điền tài khoản mẫu ${btn.dataset.demoUser} (MK: Stu@2026). Bấm Đăng nhập để trải nghiệm.`, "info");
    });
  });

  // Submit Đăng nhập
  const loginForm = document.getElementById("form-login");
  loginForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const username = document.getElementById("login-username").value.trim();
    const password = document.getElementById("login-password").value;
    const alertBox = document.getElementById("login-alert");
    const submitBtn = document.getElementById("btn-login-submit") || loginForm.querySelector('button[type="submit"]');
    alertBox.classList.add("d-none");

    if (submitBtn) submitBtn.disabled = true;
    try {
      const res = await API.post("/auth/login", { username, password });
      if (!res.success || !res.data?.accessToken) {
        alertBox.className = "alert alert-danger py-2 px-3 mb-3";
        alertBox.innerHTML = `<i class="bi bi-exclamation-octagon-fill me-1"></i>${U.escapeHtml(res.message || "Đăng nhập thất bại.")}`;
        return;
      }

      // Lưu JWT & thông tin phiên vào localStorage (áp dụng cho cả Live API Mode và Mock Mode)
      const userPayload = { ...res.data, loginAt: res.data.loginAt || Date.now() };
      API.setSession(res.data.accessToken, userPayload);

      if (userPayload.feeLocked) {
        U.showToast("Tài khoản đang tạm khóa học vụ do quá hạn học phí. Đang chuyển tới mục Tài chính...", "warn", "Thông báo học phí");
        setTimeout(() => { window.location.href = "finance.html?locked=1"; }, 650);
      } else {
        window.location.href = window.STU.AuthGuard.getHomePage(userPayload);
      }
    } finally {
      if (submitBtn) submitBtn.disabled = false;
    }
  });

  // Quên mật khẩu OTP
  let otpTimer = null;
  let cooldownTimer = null;

  document.getElementById("form-otp-request").addEventListener("submit", async (e) => {
    e.preventDefault();
    const maTaiKhoan = document.getElementById("otp-user").value.trim();
    const emailTruong = document.getElementById("otp-email").value.trim();
    const btnSend = document.getElementById("btn-send-otp");
    if (btnSend) btnSend.disabled = true;

    const res = await API.post("/auth/forgot-password/otp", { maTaiKhoan, emailTruong });
    if (!res.success) {
      if (btnSend) btnSend.disabled = false;
      U.showToast(res.message, "danger");
      return;
    }

    // Hiển thị Bước 2
    document.getElementById("otp-step2-box").classList.remove("d-none");
    const previewOtp = res.data?.demoOtpPreview;
    const hintEl = document.getElementById("otp-demo-hint");
    if (previewOtp) {
      hintEl.innerHTML = `
        <i class="bi bi-envelope-paper-fill text-primary me-1"></i>
        <strong>Mã xác thực đã gửi về Email trường:</strong> Mã OTP 6 số là <span class="badge bg-primary fs-6">${U.escapeHtml(previewOtp)}</span> (Hiệu lực 10 phút, sai tối đa 5 lần).`;
      U.showToast(`Mã xác thực OTP: ${previewOtp}`, "success", "Đã gửi Email OTP");
    } else {
      hintEl.textContent = res.message || "Mã xác thực OTP 6 chữ số đã được gửi về Email trường (@stu.edu.vn). Hiệu lực 10 phút, nhập sai tối đa 5 lần.";
      U.showToast(res.message || "Đã gửi mã OTP qua Email trường.", "success", "Đã gửi Email OTP");
    }

    // Đếm ngược hiệu lực 10 phút
    clearInterval(otpTimer);
    let remain = Number(res.data?.expiresInSeconds || 600);
    const badgeEl = document.getElementById("otp-countdown");
    otpTimer = setInterval(() => {
      remain--;
      const m = String(Math.floor(Math.max(0, remain) / 60)).padStart(2, "0");
      const s = String(Math.max(0, remain) % 60).padStart(2, "0");
      badgeEl.textContent = `Hiệu lực: ${m}:${s}`;
      if (remain <= 0) clearInterval(otpTimer);
    }, 1000);

    // Cooldown 60s nút gửi lại
    clearInterval(cooldownTimer);
    let cd = Number(res.data?.cooldownSeconds || 60);
    if (btnSend) btnSend.disabled = true;
    cooldownTimer = setInterval(() => {
      cd--;
      if (btnSend) btnSend.textContent = cd > 0 ? `Gửi lại mã OTP (${cd}s)` : "Gửi lại mã OTP";
      if (cd <= 0) {
        clearInterval(cooldownTimer);
        if (btnSend) btnSend.disabled = false;
      }
    }, 1000);
  });

  const otpResetForm = document.getElementById("form-otp-reset");
  otpResetForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const maTaiKhoan = document.getElementById("otp-user").value.trim();
    const otpCode = document.getElementById("otp-code-input").value.trim();
    const newPassword = document.getElementById("otp-new-pwd").value;
    const submitBtn = otpResetForm.querySelector('button[type="submit"]');
    if (submitBtn) submitBtn.disabled = true;
    try {
      const res = await API.post("/auth/forgot-password/reset", { maTaiKhoan, otpCode, newPassword });
      if (!res.success) {
        U.showToast(res.message, "danger");
        return;
      }
      U.showToast(res.message, "success");
      document.getElementById("login-username").value = maTaiKhoan.toUpperCase();
      document.getElementById("login-password").value = newPassword;
      bootstrap.Modal.getInstance(document.getElementById("otpModal"))?.hide();
    } finally {
      if (submitBtn) submitBtn.disabled = false;
    }
  });
});
