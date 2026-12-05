/**
 * STU Academic Training Portal - Cổng 1 (Web HTML5/JS + Bootstrap 5)
 * File cấu hình chuyển đổi giữa Mock Mode (chạy ngay không cần Backend)
 * và Live API Mode (kết nối trực tiếp Java Core API /api/v1).
 */
window.STU = window.STU || {};

window.STU.CONFIG = {
  // Pha 6: Kết nối trực tiếp Java Core API (Apache Tomcat 9 tại http://localhost:8080/api/v1)
  USE_MOCK: false,
  API_BASE_URL: "http://localhost:8080/api/v1",
  TIMEZONE_OFFSET: "+07:00",
  APP_VERSION: "Năm học 2026–2027",
  IDLE_TIMEOUT_MINUTES_SV: 60,  // NFR-01: 60 phút cho Sinh viên
  IDLE_TIMEOUT_MINUTES_GV: 30,  // NFR-01: 30 phút cho Giảng viên / CBNV
  IDLE_TIMEOUT_MINUTES: 60,
  ABSOLUTE_TIMEOUT_HOURS: 8,    // NFR-01: tối đa 8 giờ
  CURRENT_SEMESTER: "HK1_2627",
  STORAGE_KEYS: {
    TOKEN: "stu_access_token",
    USER: "stu_current_user",
    LAST_ACTIVITY: "stu_last_activity_at",
    MOCK_DB: "stu_mock_db_v2_0",
    RATE_LIMIT: "stu_login_rate_limit",
    OTP_STATE: "stu_otp_state"
  }
};

window.STU.Utils = {
  nowIsoVietnam() {
    const d = new Date();
    const pad = (n) => String(n).padStart(2, "0");
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}+07:00`;
  },
  formatVnd(amount) {
    return new Intl.NumberFormat("vi-VN").format(Math.round(amount || 0)) + " đ";
  },
  formatDateVn(isoDate) {
    if (!isoDate) return "—";
    const parts = isoDate.substring(0, 10).split("-");
    return parts.length === 3 ? `${parts[2]}/${parts[1]}/${parts[0]}` : isoDate;
  },
  formatDateTimeVn(isoStr) {
    if (!isoStr) return "—";
    const [dPart, tPart] = isoStr.split("T");
    const hm = tPart ? tPart.substring(0, 5) : "";
    return `${this.formatDateVn(dPart)} ${hm}`;
  },
  calcDynamicAge(dobIso) {
    const yearNow = new Date().getFullYear();
    const birthYear = parseInt((dobIso || "2005").substring(0, 4), 10);
    return Math.max(0, yearNow - birthYear);
  },
  // BR-14: Làm tròn đến 1 chữ số thập phân khi chữ số thập phân thứ hai >= 5 (HALF_UP)
  roundGradeBR14(val) {
    return Math.round((Number(val) + Number.EPSILON) * 10) / 10;
  },
  // VAL-06: 5 bậc điểm chữ cố định (không có dấu +)
  toLetterGrade(score10, camThi = false, vangThi = false) {
    if (camThi || vangThi || score10 < 4.0) return { chu: "F", he4: 0.0, dat: false };
    if (score10 >= 8.5) return { chu: "A", he4: 4.0, dat: true };
    if (score10 >= 7.0) return { chu: "B", he4: 3.0, dat: true };
    if (score10 >= 5.5) return { chu: "C", he4: 2.0, dat: true };
    return { chu: "D", he4: 1.0, dat: true };
  },
  // VAL-02: Mật khẩu 8–64 ký tự, chữ hoa, chữ thường, chữ số
  validatePasswordVAL02(pwd) {
    if (!pwd || pwd.length < 8 || pwd.length > 64) return false;
    return /[A-Z]/.test(pwd) && /[a-z]/.test(pwd) && /[0-9]/.test(pwd);
  },
  escapeHtml(str) {
    return String(str ?? "")
      .replace(/&/g, "&amp;").replace(/</g, "&lt;")
      .replace(/>/g, "&gt;").replace(/"/g, "&quot;").replace(/'/g, "&#39;");
  },
  showToast(message, type = "info", title = null) {
    let container = document.getElementById("stu-toast-container");
    if (!container) {
      container = document.createElement("div");
      container.id = "stu-toast-container";
      document.body.appendChild(container);
    }
    const palette = {
      success: { bg: "#F0FDF4", bd: "#16A34A", txt: "#15803D", icon: "bi-check-circle-fill", label: "Thành công" },
      danger:  { bg: "#FEF2F2", bd: "#DC2626", txt: "#991B1B", icon: "bi-exclamation-octagon-fill", label: "Lỗi nghiệp vụ" },
      warn:    { bg: "#FFFBEB", bd: "#D97706", txt: "#92400E", icon: "bi-exclamation-triangle-fill", label: "Cảnh báo" },
      info:    { bg: "#EFF6FF", bd: "#2563EB", txt: "#1E3A8A", icon: "bi-info-circle-fill", label: "Thông báo" }
    }[type] || { bg: "#EFF6FF", bd: "#2563EB", txt: "#1E3A8A", icon: "bi-info-circle-fill", label: "Thông báo" };

    const el = document.createElement("div");
    el.className = "shadow-sm rounded-3 p-3 mb-2";
    el.style.cssText = `background:${palette.bg};border:1px solid ${palette.bd};border-left:5px solid ${palette.bd};color:${palette.txt};font-size:13px;`;
    el.innerHTML = `
      <div class="d-flex justify-content-between align-items-start gap-2">
        <div class="d-flex gap-2 align-items-start">
          <i class="bi ${palette.icon} fs-6 mt-1"></i>
          <div>
            <div class="fw-bold">${this.escapeHtml(title || palette.label)}</div>
            <div>${this.escapeHtml(message)}</div>
          </div>
        </div>
        <button type="button" class="btn-close btn-sm" aria-label="Close"></button>
      </div>`;
    el.querySelector(".btn-close").onclick = () => el.remove();
    container.appendChild(el);
    setTimeout(() => { if (el.parentNode) el.remove(); }, 6500);
  },
  // Tạo mã QR động dạng vector SVG dựa trên mã tham chiếu (dùng hiển thị VietQR)
  buildVietQrSvg(refCode, size = 160) {
    const pat = [
      "111111101011001111111",
      "100000100100101000001",
      "101110101110101011101",
      "101110100011001011101",
      "101110101001101011101",
      "100000100110001000001",
      "111111101010101111111",
      "000000001101000000000",
      "101101110010110110101",
      "010010001101001001010",
      "110111101011101101110",
      "001001010100010010001",
      "101110111011011101101",
      "000000001001100010100",
      "111111101110101101011",
      "100000100011000110100",
      "101110101101111001110",
      "101110100110010110001",
      "101110101001101011011",
      "100000100110100100100",
      "111111101011011011101"
    ];
    let seed = 0;
    for (let i = 0; i < (refCode || "").length; i++) seed = (seed * 31 + refCode.charCodeAt(i)) % 997;
    const cell = 6, pad = 8, vb = 21 * cell + 2 * pad;
    let rects = "";
    for (let r = 0; r < 21; r++) {
      for (let c = 0; c < 21; c++) {
        let bit = pat[r][c] === "1";
        // Deterministic variation in data area only (preserve 3 finder squares)
        const inFinder = (r < 8 && c < 8) || (r < 8 && c > 12) || (r > 12 && c < 8);
        if (!inFinder && ((r * 13 + c * 7 + seed) % 5 === 0)) bit = !bit;
        if (bit) rects += `<rect x="${pad + c * cell}" y="${pad + r * cell}" width="${cell}" height="${cell}" fill="#0F172A"/>`;
      }
    }
    return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 ${vb} ${vb}" style="background:#FFF;border-radius:10px;border:1px solid #CBD5E1;">${rects}<rect x="${vb/2-20}" y="${vb/2-11}" width="40" height="22" rx="4" fill="#FFF" stroke="#1E3A8A" stroke-width="1.5"/><text x="${vb/2}" y="${vb/2+4}" text-anchor="middle" font-family="Be Vietnam Pro,sans-serif" font-size="9" font-weight="800" fill="#1E3A8A">VietQR</text></svg>`;
  },
  statusBadgeClass(status) {
    const map = {
      "Đang học": "badge-soft-green",
      "Cảnh báo học vụ": "badge-soft-warn",
      "Bảo lưu": "badge-soft-slate",
      "Thôi học": "badge-soft-danger",
      "Đủ điều kiện tốt nghiệp": "badge-soft-teal",
      "Đã tốt nghiệp": "badge-soft-blue",
      "Đã thanh toán đủ": "badge-soft-green",
      "Chờ thanh toán": "badge-soft-warn",
      "Thanh toán một phần": "badge-soft-warn",
      "Chờ đối soát": "badge-soft-warn",
      "Đã xác nhận": "badge-soft-green",
      "Từ chối đối soát": "badge-soft-danger",
      "Hợp lệ": "badge-soft-green",
      "Đã cấp phát": "badge-soft-teal",
      "Chờ duyệt": "badge-soft-warn",
      "Từ chối": "badge-soft-danger"
    };
    return map[status] || "badge-soft-slate";
  }
};
