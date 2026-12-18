/**
 * REST API Client (Fetch API + Bearer JWT) chuẩn hóa 100% theo Hợp đồng API FRS v1.1.
 */
window.STU = window.STU || {};

window.STU.ApiClient = (function () {
  const CFG = window.STU.CONFIG;
  const U = window.STU.Utils;

  function envelope(success, status, code, message, data = null, errors = null) {
    return { status, success, code, message, data, errors, timestamp: U.nowIsoVietnam() };
  }

  function getSession() {
    try {
      const token = localStorage.getItem(CFG.STORAGE_KEYS.TOKEN);
      const user = JSON.parse(localStorage.getItem(CFG.STORAGE_KEYS.USER) || "null");
      return token && user ? { token, user } : null;
    } catch { return null; }
  }

  function setSession(token, user) {
    localStorage.setItem(CFG.STORAGE_KEYS.TOKEN, token);
    localStorage.setItem(CFG.STORAGE_KEYS.USER, JSON.stringify(user));
    localStorage.setItem(CFG.STORAGE_KEYS.LAST_ACTIVITY || "stu_last_activity_at", String(Date.now()));
  }

  function clearSession() {
    localStorage.removeItem(CFG.STORAGE_KEYS.TOKEN);
    localStorage.removeItem(CFG.STORAGE_KEYS.USER);
    localStorage.removeItem(CFG.STORAGE_KEYS.LAST_ACTIVITY || "stu_last_activity_at");
  }

  function touchActivity() {
    if (localStorage.getItem(CFG.STORAGE_KEYS.TOKEN)) {
      localStorage.setItem(CFG.STORAGE_KEYS.LAST_ACTIVITY || "stu_last_activity_at", String(Date.now()));
    }
  }

  
  function handleAuthAndFeeIntercept(status, code, path) {
    const pageName = (window.location.pathname.split("/").pop() || "").toLowerCase();
    const isAuthEndpoint = path.startsWith("/auth/login") || path.startsWith("/auth/forgot-password");

    // 401 ERR-AUTH-007: Tự động xóa phiên và chuyển hướng về login.html
    if (status === 401 && !isAuthEndpoint) {
      clearSession();
      if (pageName !== "login.html") {
        window.location.href = "login.html?reason=timeout";
      }
      return;
    }

    // 403 ERR-AUTH-006: Tài khoản bị khóa cổng học phí -> chỉ mở finance.html (BR-23)
    if (status === 403 && code === "ERR-AUTH-006") {
      const session = getSession();
      if (session?.user) {
        session.user.feeLocked = true;
        session.user.scope = "FINANCE_ONLY";
        setSession(session.token, session.user);
      }
      if (pageName !== "finance.html") {
        window.location.href = "finance.html?locked=1";
      }
    }
  }

  function extractFileNameFromDisposition(disposition, fallback) {
    if (!disposition) return fallback;
    const starMatch = /filename\*\s*=\s*UTF-8''([^;\r\n]+)/i.exec(disposition);
    if (starMatch && starMatch[1]) {
      try { return decodeURIComponent(starMatch[1].trim()); } catch { /* ignore */ }
    }
    const plainMatch = /filename\s*=\s*"?([^";\r\n]+)"?/i.exec(disposition);
    if (plainMatch && plainMatch[1]) return plainMatch[1].trim();
    return fallback;
  }

  // Gửi request REST JSON hoặc FormData kèm Bearer JWT tới Java Core API
  async function request(method, path, body = null) {
    const session = getSession();
    const isForm = body instanceof FormData;
    const headers = {};
    if (!isForm) headers["Content-Type"] = "application/json";
    if (session?.token) headers["Authorization"] = `Bearer ${session.token}`;
    touchActivity();

    try {
      const res = await fetch(CFG.API_BASE_URL + path, {
        method,
        headers,
        body: body ? (isForm ? body : JSON.stringify(body)) : undefined
      });
      const text = await res.text();
      let json = null;
      if (text) {
        try {
          json = JSON.parse(text);
        } catch {
          json = {
            success: res.ok,
            code: res.ok ? "OK" : `HTTP-${res.status}`,
            message: res.ok ? "Thao tác thành công." : `Máy chủ trả về phản hồi không đúng chuẩn JSON (HTTP ${res.status}).`,
            data: null
          };
        }
      } else {
        json = {
          success: res.ok,
          code: res.ok ? "OK" : `HTTP-${res.status}`,
          message: res.ok ? "Thao tác thành công." : `Máy chủ trả về mã HTTP ${res.status}.`,
          data: null
        };
      }

      handleAuthAndFeeIntercept(res.status, json?.code, path);
      return { status: res.status, ...json };
    } catch (err) {
      return envelope(false, 0, "ERR-NET-001", `Không thể kết nối tới Java Core API (${CFG.API_BASE_URL}): ${err?.message || "Lỗi mạng"}`);
    }
  }

  // Tải hoặc mở trực tiếp tệp nhị phân (PDF / Ảnh / XLSX) kèm Bearer JWT qua Java Core API
  async function downloadFile(path, fallbackFileName = "document.bin", openInline = false) {
    const session = getSession();
    const headers = {};
    if (session?.token) headers["Authorization"] = `Bearer ${session.token}`;
    touchActivity();

    try {
      const res = await fetch(CFG.API_BASE_URL + path, { method: "GET", headers });
      if (!res.ok) {
        let errJson = null;
        try { errJson = await res.json(); } catch { /* ignore */ }
        const code = errJson?.code || `HTTP-${res.status}`;
        const msg = errJson?.message || `Không thể tải tệp (HTTP ${res.status}).`;
        handleAuthAndFeeIntercept(res.status, code, path);
        U.showToast(msg, "danger", code);
        return envelope(false, res.status, code, msg);
      }

      const blob = await res.blob();
      const fileName = extractFileNameFromDisposition(res.headers.get("Content-Disposition"), fallbackFileName);
      const blobUrl = URL.createObjectURL(blob);

      if (openInline) {
        const win = window.open(blobUrl, "_blank", "noopener");
        if (!win) {
          const a = document.createElement("a");
          a.href = blobUrl;
          a.download = fileName;
          document.body.appendChild(a);
          a.click();
          a.remove();
        }
      } else {
        const a = document.createElement("a");
        a.href = blobUrl;
        a.download = fileName;
        document.body.appendChild(a);
        a.click();
        a.remove();
      }

      setTimeout(() => URL.revokeObjectURL(blobUrl), 60000);
      return envelope(true, 200, "OK", `Đã tải tệp ${fileName}.`, { fileName });
    } catch (err) {
      const msg = `Lỗi kết nối khi tải tệp: ${err?.message || "Lỗi mạng"}`;
      U.showToast(msg, "danger", "ERR-NET-001");
      return envelope(false, 0, "ERR-NET-001", msg);
    }
  }

  return {
    request,
    get: (path) => request("GET", path),
    post: (path, body) => request("POST", path, body),
    put: (path, body) => request("PUT", path, body),
    patch: (path, body) => request("PATCH", path, body),
    postForm: (path, formData) => request("POST", path, formData),
    putForm: (path, formData) => request("PUT", path, formData),
    downloadFile,
    touchActivity,
    getSession,
    setSession,
    clearSession
  };
})();
