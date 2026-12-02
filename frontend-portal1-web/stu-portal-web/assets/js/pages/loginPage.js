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
  document.getElementById("form-login").addEventListener("submit", async (e) => {
    e.preventDefault();
    const username = document.getElementById("login-username").value.trim();
    const password = document.getElementById("login-password").value;
    const alertBox = document.getElementById("login-alert");
    alertBox.classList.add("d-none");

    const res = await API.post("/auth/login", { username, password });
    if (!res.success) {
      alertBox.className = "alert alert-danger py-2 px-3 mb-3";
      alertBox.innerHTML = `<i class="bi bi-exclamation-octagon-fill me-1"></i>${U.escapeHtml(res.message)}`;
      return;
    }

    if (res.data.feeLocked) {
      U.showToast("Tài khoản đang tạm khóa học vụ do quá hạn học phí. Đang chuyển tới mục Tài chính...", "warn", "Thông báo học phí");
      setTimeout(() => { window.location.href = "finance.html?locked=1"; }, 650);
    } else {
      window.location.href = window.STU.AuthGuard.getHomePage(res.data);
    }
  });

  // Quên mật khẩu OTP
  let otpTimer = null;
  let cooldownTimer = null;

  document.getElementById("form-otp-request").addEventListener("submit", async (e) => {
    e.preventDefault();
    const maTaiKhoan = document.getElementById("otp-user").value.trim();
    const emailTruong = document.getElementById("otp-email").value.trim();
    const res = await API.post("/auth/forgot-password/otp", { maTaiKhoan, emailTruong });
    if (!res.success) {
      U.showToast(res.message, "danger", );
      return;
    }

    // Hiển thị Bước 2 & Simulated Email OTP Toast
    document.getElementById("otp-step2-box").classList.remove("d-none");
    document.getElementById("otp-demo-hint").innerHTML = `
      <i class="bi bi-envelope-paper-fill text-primary me-1"></i>
      <strong>Mã xác thực đã gửi về Email trường:</strong> Mã OTP 6 số của bạn là <span class="badge bg-primary fs-6">${res.data.demoOtpPreview}</span> (Hiệu lực 10 phút, sai tối đa 5 lần).`;
    U.showToast(`Mã xác thực OTP: ${res.data.demoOtpPreview}`, "success", "Đã gửi Email OTP");

    // Đếm ngược hiệu lực 10 phút
    clearInterval(otpTimer);
    let remain = res.data.expiresInSeconds;
    const badgeEl = document.getElementById("otp-countdown");
    otpTimer = setInterval(() => {
      remain--;
      const m = String(Math.floor(Math.max(0, remain) / 60)).padStart(2, "0");
      const s = String(Math.max(0, remain) % 60).padStart(2, "0");
      badgeEl.textContent = `Hiệu lực: ${m}:${s}`;
      if (remain <= 0) clearInterval(otpTimer);
    }, 1000);

    // Cooldown 60s nút gửi lại
    const btnSend = document.getElementById("btn-send-otp");
    clearInterval(cooldownTimer);
    let cd = res.data.cooldownSeconds;
    btnSend.disabled = true;
    cooldownTimer = setInterval(() => {
      cd--;
      btnSend.textContent = cd > 0 ? `Gửi lại mã OTP (${cd}s)` : "Gửi lại mã OTP";
      if (cd <= 0) {
        clearInterval(cooldownTimer);
        btnSend.disabled = false;
      }
    }, 1000);
  });

  document.getElementById("form-otp-reset").addEventListener("submit", async (e) => {
    e.preventDefault();
    const maTaiKhoan = document.getElementById("otp-user").value.trim();
    const otpCode = document.getElementById("otp-code-input").value.trim();
    const newPassword = document.getElementById("otp-new-pwd").value;
    const res = await API.post("/auth/forgot-password/reset", { maTaiKhoan, otpCode, newPassword });
    if (!res.success) {
      U.showToast(res.message, "danger", );
      return;
    }
    U.showToast(res.message, "success");
    document.getElementById("login-username").value = maTaiKhoan.toUpperCase();
    document.getElementById("login-password").value = newPassword;
    bootstrap.Modal.getInstance(document.getElementById("otpModal"))?.hide();
  });
});
