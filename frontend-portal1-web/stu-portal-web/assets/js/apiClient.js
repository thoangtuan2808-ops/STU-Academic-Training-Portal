/**
 * REST API Client (Fetch API + Bearer JWT) chuẩn hóa 100% theo Hợp đồng API FRS v1.1.
 * Khi STU.CONFIG.USE_MOCK === true, toàn bộ lời gọi được định tuyến sang MockServer nội bộ
 * với đúng HTTP status (200/201/400/401/403/409/422/429) và mã lỗi ERR-*.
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

  // Helper: Tính lại học phí tạm tính & nợ
  function calcDebtTotals(debt) {
    const tongPhaiThu = Math.max(0, (debt.hocPhiTC || 0) + (debt.phiBHYT || 0) + (debt.phiBHTN || 0) - (debt.tienMienGiam || 0) - (debt.khauTruKyTruoc || 0));
    const conNo = Math.max(0, tongPhaiThu - (debt.daThanhToan || 0));
    return { ...debt, tongPhaiThu, conNo };
  }

  // Helper: Phân loại Học mới / Học lại (F) / Học cải thiện (D, C) / Chặn B, A (BR-05)
  function classifyCourse(db, maSV, maMonHoc) {
    const hist = (db.transcripts[maSV] || []).filter((t) => t.maMonHoc === maMonHoc);
    if (hist.length === 0) return { label: "Học mới", blocked: false, highestLetter: null };
    const maxScore = Math.max(...hist.map((h) => h.diemTK));
    const best = hist.find((h) => h.diemTK === maxScore);
    if (maxScore < 4.0) return { label: "Học lại", blocked: false, highestLetter: "F" };
    if (maxScore < 7.0) return { label: "Học cải thiện", blocked: false, highestLetter: best.diemChu };
    return { label: `Đã đạt (${best.diemChu})`, blocked: true, highestLetter: best.diemChu };
  }

  // Helper: Kiểm tra trùng lịch Thứ - Tiết (BR-05 ĐK2)
  function hasTimeOverlap(secA, secB) {
    if (secA.thu !== secB.thu) return false;
    const endA = secA.tietBD + secA.soTiet - 1;
    const endB = secB.tietBD + secB.soTiet - 1;
    return secA.tietBD <= endB && secB.tietBD <= endA;
  }

  // Mock Server Router (thực thi đúng logic Java Core API trong FRS v1.1)
  async function handleMockRequest(method, path, body = null) {
    await new Promise((r) => setTimeout(r, 120)); // Độ trễ mạng nhẹ cho cảm giác thực
    const db = window.STU.MockDb.load();
    const session = getSession();

    // ---------- API-001: POST /auth/login (SSD-01) ----------
    if (method === "POST" && path === "/auth/login") {
      // Kiểm tra IP Rate-Limit (10 lần sai/60s - NFR-01)
      const rl = JSON.parse(localStorage.getItem(CFG.STORAGE_KEYS.RATE_LIMIT) || '{"fails":0,"blockedUntil":0}');
      if (rl.blockedUntil && Date.now() < rl.blockedUntil) {
        const secs = Math.ceil((rl.blockedUntil - Date.now()) / 1000);
        return envelope(false, 429, "ERR-AUTH-003", `Bạn đã thử đăng nhập quá nhiều lần. Vui lòng thử lại sau ${secs} giây.`);
      }

      const username = (body?.username || "").trim().toUpperCase();
      const password = body?.password || "";
      const acc = db.accounts[username];

      if (!acc || acc.passwordPlain !== password) {
        rl.fails = (rl.fails || 0) + 1;
        if (rl.fails >= 10) {
          rl.blockedUntil = Date.now() + 60000;
          rl.fails = 0;
          localStorage.setItem(CFG.STORAGE_KEYS.RATE_LIMIT, JSON.stringify(rl));
          return envelope(false, 429, "ERR-AUTH-003", "Vượt quá 10 lần đăng nhập sai/phút. Tạm chặn IP trong 60 giây (không khóa tài khoản).");
        }
        localStorage.setItem(CFG.STORAGE_KEYS.RATE_LIMIT, JSON.stringify(rl));
        return envelope(false, 401, "ERR-AUTH-001", `Tên đăng nhập hoặc mật khẩu không chính xác. (Thử sai: ${rl.fails}/10)`);
      }

      if (acc.trangThaiTK !== "Đang hoạt động") {
        return envelope(false, 403, "ERR-AUTH-002", "Tài khoản đã bị vô hiệu hóa. Vui lòng liên hệ Phòng IT.");
      }

      // Reset IP rate-limit on success
      localStorage.setItem(CFG.STORAGE_KEYS.RATE_LIMIT, JSON.stringify({ fails: 0, blockedUntil: 0 }));

      const isStudent = acc.roles.includes("ROLE_SINHVIEN");
      const sv = isStudent ? db.students[username] : null;
      const gv = !isStudent ? db.lecturers[username] : null;
      const payload = {
        accessToken: "mock.jwt." + btoa(username + ":" + Date.now()),
        idleTimeoutMinutes: isStudent ? CFG.IDLE_TIMEOUT_MINUTES_SV : CFG.IDLE_TIMEOUT_MINUTES_GV,
        absoluteTimeoutHours: CFG.ABSOLUTE_TIMEOUT_HOURS,
        maTaiKhoan: acc.maTaiKhoan,
        hoTen: isStudent ? sv.hoTen : gv.hoTen,
        maLopHC: isStudent ? sv.maLopHC : null,
        subTitle: isStudent ? sv.maLopHC : `${gv.hocVi} • ${gv.tenKhoa}`,
        maKhoa: isStudent ? sv.maKhoa : gv.maKhoa,
        emailTruong: acc.emailTruong,
        trangThaiHocVu: isStudent ? sv.trangThaiHocVu : gv.trangThaiGV,
        roles: acc.roles,
        permissions: acc.coKhoaCongHocPhi ? ["FIN_DEBT_SELF_VIEW", "FIN_VIETQR_SUBMIT"] : acc.permissions,
        forceChangePassword: !acc.coDoiMK,
        feeLocked: isStudent && acc.coKhoaCongHocPhi,
        scope: (isStudent && acc.coKhoaCongHocPhi) ? "FINANCE_ONLY" : "FULL",
        loginAt: Date.now()
      };
      setSession(payload.accessToken, payload);
      return envelope(true, 200, "OK", "Đăng nhập thành công.", payload);
    }

    // ---------- API-005: POST /auth/forgot-password/otp ----------
    if (method === "POST" && path === "/auth/forgot-password/otp") {
      const maTK = (body?.maTaiKhoan || "").trim().toUpperCase();
      const email = (body?.emailTruong || "").trim().toLowerCase();
      const acc = db.accounts[maTK];
      if (!acc || acc.emailTruong.toLowerCase() !== email) {
        return envelope(false, 400, "ERR-VAL-001", "Mã tài khoản và Email trường (@stu.edu.vn) không trùng khớp trong hệ thống.");
      }
      if (acc.trangThaiTK !== "Đang hoạt động") {
        return envelope(false, 403, "ERR-AUTH-002", "Tài khoản đã bị vô hiệu hóa.");
      }
      const prev = JSON.parse(localStorage.getItem(CFG.STORAGE_KEYS.OTP_STATE) || "null");
      if (prev && prev.maTaiKhoan === maTK && Date.now() - prev.sentAt < 60000) {
        const wait = Math.ceil((60000 - (Date.now() - prev.sentAt)) / 1000);
        return envelope(false, 429, "ERR-AUTH-005", `Vui lòng chờ ${wait} giây trước khi yêu cầu gửi lại mã OTP (Cooldown 60s).`);
      }
      const otp = String(Math.floor(100000 + Math.random() * 900000));
      const state = { maTaiKhoan: maTK, emailTruong: email, otp, sentAt: Date.now(), expiresAt: Date.now() + 10 * 60000, wrongCount: 0 };
      localStorage.setItem(CFG.STORAGE_KEYS.OTP_STATE, JSON.stringify(state));
      return envelope(true, 200, "OK", "Đã gửi mã OTP 6 chữ số đến Email trường (hiệu lực 10 phút).", {
        expiresInSeconds: 600, cooldownSeconds: 60, demoOtpPreview: otp // Chỉ trả thêm để test Mock Mode
      });
    }

    // ---------- API-006: POST /auth/forgot-password/reset ----------
    if (method === "POST" && path === "/auth/forgot-password/reset") {
      const maTK = (body?.maTaiKhoan || "").trim().toUpperCase();
      const otpCode = (body?.otpCode || "").trim();
      const newPassword = body?.newPassword || "";
      const state = JSON.parse(localStorage.getItem(CFG.STORAGE_KEYS.OTP_STATE) || "null");

      if (!state || state.maTaiKhoan !== maTK || Date.now() > state.expiresAt) {
        localStorage.removeItem(CFG.STORAGE_KEYS.OTP_STATE);
        return envelope(false, 400, "ERR-AUTH-004", "Mã OTP không hợp lệ hoặc đã hết hạn 10 phút. Vui lòng yêu cầu cấp mã mới.");
      }
      if (state.otp !== otpCode) {
        state.wrongCount += 1;
        if (state.wrongCount >= 5) {
          localStorage.removeItem(CFG.STORAGE_KEYS.OTP_STATE);
          return envelope(false, 400, "ERR-AUTH-004", "Bạn đã nhập sai OTP 5 lần. Mã OTP đã bị vô hiệu hóa, vui lòng cấp mã mới.");
        }
        localStorage.setItem(CFG.STORAGE_KEYS.OTP_STATE, JSON.stringify(state));
        return envelope(false, 400, "ERR-AUTH-004", `Mã OTP không chính xác (sai ${state.wrongCount}/5 lần).`);
      }
      if (!U.validatePasswordVAL02(newPassword)) {
        return envelope(false, 400, "ERR-VAL-001", "Mật khẩu mới phải dài 8–64 ký tự, gồm chữ hoa, chữ thường và chữ số.");
      }
      db.accounts[maTK].passwordPlain = newPassword;
      db.accounts[maTK].coDoiMK = true;
      window.STU.MockDb.save(db);
      localStorage.removeItem(CFG.STORAGE_KEYS.OTP_STATE);
      return envelope(true, 200, "OK", "Đặt lại mật khẩu thành công. Bạn có thể đăng nhập bằng mật khẩu mới.");
    }

    // ---------- AUTH GUARD FOR PROTECTED ENDPOINTS ----------
    if (!session) {
      return envelope(false, 401, "ERR-AUTH-007", "Phiên làm việc đã hết hạn. Vui lòng đăng nhập lại.");
    }
    const maSV = session.user.maTaiKhoan;
    const acc = db.accounts[maSV];

    // BR-23 Fee-Lock Middleware Check on every non-finance/non-auth request
    const isAllowedWhenLocked = path.startsWith("/finance") || path.startsWith("/vietqr") || path.startsWith("/health-insurance") || path.startsWith("/auth");
    if (acc.coKhoaCongHocPhi && !isAllowedWhenLocked) {
      return envelope(false, 403, "ERR-AUTH-006", "Tài khoản đang bị khóa cổng do quá hạn học phí. Vui lòng hoàn tất công nợ tại mục Tài chính.");
    }

    // ---------- API-002: POST /auth/logout ----------
    if (method === "POST" && path === "/auth/logout") {
      clearSession();
      return envelope(true, 200, "OK", "Đã đăng xuất khỏi hệ thống.");
    }

    // ---------- API-003: PUT /auth/change-password ----------
    if (method === "PUT" && path === "/auth/change-password") {
      if (acc.passwordPlain !== body?.currentPassword) {
        return envelope(false, 400, "ERR-VAL-001", "Mật khẩu hiện tại không chính xác.");
      }
      if (!U.validatePasswordVAL02(body?.newPassword) || body.newPassword === body.currentPassword) {
        return envelope(false, 400, "ERR-VAL-001", "Mật khẩu mới phải thỏa VAL-02 (8–64 ký tự, hoa/thường/số) và khác mật khẩu cũ.");
      }
      acc.passwordPlain = body.newPassword;
      acc.coDoiMK = true;
      window.STU.MockDb.save(db);
      session.user.forceChangePassword = false;
      setSession(session.token, session.user);
      return envelope(true, 200, "OK", "Đổi mật khẩu thành công.");
    }

    // ---------- API-014: GET /notifications ----------
    if (method === "GET" && path.startsWith("/notifications")) {
      const userKhoa = session.user.maKhoa || db.students[maSV]?.maKhoa || db.lecturers[maSV]?.maKhoa || "CNTT";
      const list = db.notifications
        .filter((n) => n.trangThai === "Hiển thị" && (n.capThongBao === "Cấp Trường" || n.maKhoa === userKhoa))
        .sort((a, b) => (b.coGhimTin - a.coGhimTin) || b.ngayDang.localeCompare(a.ngayDang));
      return envelope(true, 200, "OK", "Tải danh sách thông báo thành công.", list);
    }

    // ---------- API-026: GET /students/me/profile ----------
    if (method === "GET" && path === "/students/me/profile") {
      const sv = db.students[maSV];
      const ctk = db.curricula[sv.maCTK];
      return envelope(true, 200, "OK", "Tải hồ sơ cá nhân thành công.", {
        ...sv,
        doTuoi: U.calcDynamicAge(sv.ngaySinh),
        tongTinChiChuan: ctk.tongTinChiChuan
      });
    }

    // ---------- API-044: GET /students/me/curriculum ----------
    if (method === "GET" && path === "/students/me/curriculum") {
      const sv = db.students[maSV];
      const ctk = db.curricula[sv.maCTK];
      const hist = db.transcripts[maSV] || [];
      const curRegs = (db.registrations[maSV] || []).filter((r) => r.trangThaiDK === "Đã đăng ký");
      const theses = db.studentTheses[maSV] || [];

      const coursesWithStatus = ctk.courses.map((c) => {
        if (c.maMonHoc === "CS499") {
          const passedKl = theses.find((t) => t.trangThaiKhoaLuan === "Đã khóa điểm bảo vệ" && t.diemHe4 >= 1.0);
          if (passedKl) return { ...c, trangThaiSV: "Đã đạt", diemTK: passedKl.diemTongKetKL, diemChu: passedKl.diemChu };
          if (theses.length > 0) return { ...c, trangThaiSV: "Đang thực hiện", diemTK: null, diemChu: null };
        }
        const mHist = hist.filter((h) => h.maMonHoc === c.maMonHoc);
        if (mHist.length > 0) {
          const best = mHist.reduce((a, b) => (b.diemTK > a.diemTK ? b : a));
          if (best.diemHe4 >= 1.0) return { ...c, trangThaiSV: "Đã đạt", diemTK: best.diemTK, diemChu: best.diemChu };
          return { ...c, trangThaiSV: "Chưa đạt (Nợ môn F)", diemTK: best.diemTK, diemChu: "F" };
        }
        if (curRegs.some((r) => r.maMonHoc === c.maMonHoc)) {
          return { ...c, trangThaiSV: "Đang đăng ký", diemTK: null, diemChu: null };
        }
        return { ...c, trangThaiSV: "Chưa học", diemTK: null, diemChu: null };
      });
      return envelope(true, 200, "OK", "Tải Chương trình khung thành công.", {
        ...ctk, tinChiTichLuy: sv.tinChiTichLuy, courses: coursesWithStatus
      });
    }

    // ---------- API-055: GET /registrations/open-sections ----------
    if (method === "GET" && path === "/registrations/open-sections") {
      const sv = db.students[maSV];
      const myRegs = (db.registrations[maSV] || []).map((r) => {
        const sec = db.openSections.find((s) => s.maLHP === r.maLHP);
        return { ...r, section: sec };
      });
      const activeRegs = myRegs.filter((r) => r.trangThaiDK === "Đã đăng ký");
      const tongTinChi = activeRegs.reduce((sum, r) => sum + (r.section?.soTinChi || 0), 0);
      const hocPhiTamTinh = activeRegs.reduce((sum, r) => sum + (r.hocPhiMon || 0), 0);
      const tranTinChi = sv.trangThaiHocVu === "Cảnh báo học vụ" ? 15 : 30;

      const sections = db.openSections.map((s) => {
        const cls = classifyCourse(db, maSV, s.maMonHoc);
        const alreadyReg = activeRegs.some((r) => r.maLHP === s.maLHP);
        return { ...s, classification: cls, alreadyRegistered: alreadyReg };
      });

      return envelope(true, 200, "OK", "Tải danh sách lớp học phần mở thành công.", {
        semester: db.semester,
        studentStatus: sv.trangThaiHocVu,
        tranTinChi,
        tongTinChi,
        hocPhiTamTinh,
        sections,
        myRegistrations: myRegs
      });
    }

    // ---------- API-056: POST /registrations (BR-05 3 ĐK + BR-06 RowVersion) ----------
    if (method === "POST" && path === "/registrations") {
      const sv = db.students[maSV];
      if (!["Đang học", "Cảnh báo học vụ"].includes(sv.trangThaiHocVu)) {
        return envelope(false, 422, "ERR-REG-001", "Trạng thái học vụ hiện tại không đủ điều kiện đăng ký học phần.");
      }
      const sec = db.openSections.find((s) => s.maLHP === body?.maLHP);
      if (!sec || sec.trangThaiLHP !== "Mở đăng ký") {
        return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy lớp học phần đang mở đăng ký.");
      }
      // Check cải thiện môn B/A (FR-SV-02)
      const cls = classifyCourse(db, maSV, sec.maMonHoc);
      if (cls.blocked) {
        return envelope(false, 422, "ERR-REG-005", `Môn ${sec.maMonHoc} đã đạt điểm ${cls.highestLetter}, không thuộc diện đăng ký học cải thiện.`);
      }

      const myRegs = db.registrations[maSV] || [];
      const activeRegs = myRegs.filter((r) => r.trangThaiDK === "Đã đăng ký");

      // ĐK1 + BR-06 RowVersion
      if (sec.siSoHienTai >= sec.siSoToiDa || (body?.rowVersion && body.rowVersion !== sec.rowVersion)) {
        return envelope(false, 409, "ERR-REG-002", `Lớp học phần ${sec.maLHP} vừa đầy chỗ hoặc dữ liệu sĩ số vừa thay đổi, vui lòng chọn nhóm lớp khác.`);
      }

      // ĐK2: Không trùng MaMonHoc & không trùng lịch Thứ-Tiết trong kỳ
      const dupCourse = activeRegs.find((r) => r.maMonHoc === sec.maMonHoc);
      if (dupCourse) {
        return envelope(false, 422, "ERR-REG-003", `Bạn đã đăng ký môn ${sec.maMonHoc} (${dupCourse.maLHP}) trong học kỳ này.`);
      }
      for (const r of activeRegs) {
        const other = db.openSections.find((s) => s.maLHP === r.maLHP);
        if (other && hasTimeOverlap(sec, other)) {
          return envelope(false, 422, "ERR-REG-003", `Trùng thời khóa biểu (Thứ ${sec.thu}, Tiết ${sec.tietBD}–${sec.tietBD + sec.soTiet - 1}) với lớp ${other.maLHP} (${other.tenMonHoc}).`);
        }
      }

      // ĐK3: Không vượt trần tín chỉ (30 TC thường / 15 TC cảnh báo)
      const tranTC = sv.trangThaiHocVu === "Cảnh báo học vụ" ? 15 : 30;
      const curTC = activeRegs.reduce((sum, r) => sum + (db.openSections.find((s) => s.maLHP === r.maLHP)?.soTinChi || 0), 0);
      if (curTC + sec.soTinChi > tranTC) {
        return envelope(false, 422, "ERR-REG-004", `Tổng số tín chỉ (${curTC + sec.soTinChi} TC) vượt quá giới hạn tối đa cho phép (${tranTC} TC đối với diện ${sv.trangThaiHocVu}).`);
      }

      // Commit Transaction + bump RowVersion
      sec.siSoHienTai += 1;
      sec.rowVersion = "RV-" + Math.random().toString(16).substring(2, 6).toUpperCase();
      const hocPhiMon = Math.round(sec.soTinChi * db.semester.donGiaTinChi * sec.heSoHocPhi);

      // Khôi phục dòng Đã hủy đăng ký nếu trùng UNIQUE(MaSV, MaLHP) theo BR-22
      const existingCancelled = myRegs.find((r) => r.maLHP === sec.maLHP && r.trangThaiDK === "Đã hủy đăng ký");
      let rec;
      if (existingCancelled) {
        existingCancelled.trangThaiDK = "Đã đăng ký";
        existingCancelled.coPhanLoai = cls.label;
        existingCancelled.hocPhiMon = hocPhiMon;
        rec = existingCancelled;
      } else {
        rec = {
          maDK_KQHT: Date.now() % 1000000,
          maHocKy: db.semester.maHocKy,
          maLHP: sec.maLHP,
          maMonHoc: sec.maMonHoc,
          coPhanLoai: cls.label,
          trangThaiDK: "Đã đăng ký",
          hocPhiMon
        };
        myRegs.push(rec);
      }
      db.registrations[maSV] = myRegs;
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", `Đăng ký lớp ${sec.maLHP} (${sec.tenMonHoc}) thành công!`, {
        ...rec, siSo: `${sec.siSoHienTai}/${sec.siSoToiDa}`
      });
    }

    // ---------- API-057: PUT /registrations/{maDK}/cancel (Soft Delete BR-22) ----------
    if (method === "PUT" && /^\/registrations\/\d+\/cancel$/.test(path)) {
      const maDK = Number(path.split("/")[2]);
      const myRegs = db.registrations[maSV] || [];
      const rec = myRegs.find((r) => r.maDK_KQHT === maDK && r.trangThaiDK === "Đã đăng ký");
      if (!rec) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy lượt đăng ký hợp lệ để hủy.");
      rec.trangThaiDK = "Đã hủy đăng ký"; // Xóa mềm BR-22
      const sec = db.openSections.find((s) => s.maLHP === rec.maLHP);
      if (sec && sec.siSoHienTai > 0) {
        sec.siSoHienTai -= 1;
        sec.rowVersion = "RV-" + Math.random().toString(16).substring(2, 6).toUpperCase();
      }
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", `Đã hủy đăng ký lớp ${rec.maLHP}.`, rec);
    }

    // ---------- API-064: GET /finance/me/debts ----------
    if (method === "GET" && path === "/finance/me/debts") {
      const debts = (db.debts[maSV] || []).map(calcDebtTotals);
      const txs = db.vietqrTransactions[maSV] || [];
      return envelope(true, 200, "OK", "Tải bảng kê công nợ thành công.", {
        feeLocked: acc.coKhoaCongHocPhi,
        debts,
        transactions: txs
      });
    }


    // ---------- Toggle Optional BHTN (CoDangKyBHTN) ----------
    if (method === "PUT" && /^\/finance\/me\/debts\/\d+\/bhtn$/.test(path)) {
      const maCongNo = Number(path.split("/")[4]);
      const debt = (db.debts[maSV] || []).find((d) => d.maCongNo === maCongNo);
      if (!debt) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy bảng kê công nợ.");
      const txs = db.vietqrTransactions[maSV] || [];
      if (debt.trangThaiCongNo !== "Chờ thanh toán" || txs.some((t) => t.maCongNo === maCongNo && t.trangThai === "Chờ đối soát")) {
        return envelope(false, 409, "ERR-VAL-001", "Không thể thay đổi đăng ký Bảo hiểm tai nạn khi đã gửi biên lai chờ đối soát hoặc đã thanh toán.");
      }
      const checked = !!body?.coDangKyBHTN;
      debt.coDangKyBHTN = checked;
      debt.phiBHTN = checked ? (debt.mucPhiBHTN || 150000) : 0;
      // Clear any un-submitted QR so next QR matches updated amount
      db.vietqrTransactions[maSV] = txs.filter((t) => !(t.maCongNo === maCongNo && t.trangThai === "Khởi tạo mã QR"));
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", checked
        ? "Đã đăng ký Bảo hiểm tai nạn tự nguyện (+150.000 đ)."
        : "Đã hủy đăng ký Bảo hiểm tai nạn tự nguyện.", calcDebtTotals(debt));
    }

    // ---------- API-065: POST /vietqr-transactions/generate ----------
    if (method === "POST" && path === "/vietqr-transactions/generate") {
      const txs = db.vietqrTransactions[maSV] || [];
      if (txs.some((t) => t.trangThai === "Chờ đối soát")) {
        return envelope(false, 409, "ERR-FIN-001", "Bạn đang có một giao dịch chờ Phòng Kế toán đối soát. Không thể tạo thêm giao dịch mới.");
      }
      const debt = (db.debts[maSV] || []).find((d) => d.maCongNo === body?.maCongNo);
      if (!debt) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy bảng kê công nợ.");
      const calc = calcDebtTotals(debt);
      if (calc.conNo <= 0) return envelope(false, 422, "ERR-VAL-001", "Khoản công nợ này đã thanh toán đủ.");

      const rand4 = Math.random().toString(36).substring(2, 6).toUpperCase();
      const hkShort = debt.maHocKy.replace("HK", "").replace("_", "").substring(0, 3);
      const refCode = `STU${hkShort}${maSV}${rand4}`;
      const tx = {
        maGiaoDichQR: Date.now() % 1000000,
        maCongNo: debt.maCongNo,
        maHocKy: debt.maHocKy,
        maThamChieuQR: refCode,
        soTien: calc.conNo,
        createdAt: U.nowIsoVietnam(),
        maGDNganHang: null,
        trangThai: "Khởi tạo mã QR",
        anhBienLai: null
      };
      // Replace any previous un-submitted QR for cleanliness
      db.vietqrTransactions[maSV] = [tx, ...txs.filter((t) => t.trangThai !== "Khởi tạo mã QR")];
      window.STU.MockDb.save(db);
      return envelope(true, 201, "OK", "Đã khởi tạo mã động VietQR EMVCo thành công.", tx);
    }

    // ---------- API-066: POST /vietqr-transactions/{id}/receipt ----------
    if (method === "POST" && /^\/vietqr-transactions\/\d+\/receipt$/.test(path)) {
      const txId = Number(path.split("/")[2]);
      const txs = db.vietqrTransactions[maSV] || [];
      if (txs.some((t) => t.trangThai === "Chờ đối soát")) {
        return envelope(false, 409, "ERR-FIN-001", "Bạn đang có một giao dịch chờ Phòng Kế toán đối soát.");
      }
      const tx = txs.find((t) => t.maGiaoDichQR === txId);
      if (!tx) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy giao dịch VietQR.");
      if (!body?.fileName) return envelope(false, 400, "ERR-VAL-001", "Vui lòng chọn ảnh biên lai chuyển khoản (.jpg/.png <= 5MB).");

      tx.soTien = Number(body.soTienChuyen || tx.soTien);
      tx.ngayChuyenKhoan = body.ngayChuyenKhoan;
      tx.anhBienLai = body.fileName;
      tx.createdAt = U.nowIsoVietnam();
      tx.trangThai = "Chờ đối soát"; // Chưa giảm ConNo!
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", "Đã gửi ảnh biên lai vào hàng đợi Chờ đối soát (Phòng Kế toán sẽ xử lý trong 24 giờ làm việc hành chính).", tx);
    }

    // ---------- DEMO ONLY: Mô phỏng Kế toán đối soát gạch nợ đủ 100% (API-069) ----------
    if (method === "POST" && path === "/mock/accountant-confirm") {
      const txs = db.vietqrTransactions[maSV] || [];
      const tx = txs.find((t) => t.trangThai === "Chờ đối soát");
      if (!tx) return envelope(false, 400, "ERR-VAL-001", "Không có giao dịch nào đang Chờ đối soát để mô phỏng gạch nợ.");
      const debt = (db.debts[maSV] || []).find((d) => d.maCongNo === tx.maCongNo);
      const calc = calcDebtTotals(debt);
      tx.trangThai = "Đã xác nhận";
      tx.maGDNganHang = "FT" + String(Date.now()).slice(-11);
      debt.daThanhToan = calc.tongPhaiThu;
      debt.trangThaiCongNo = "Đã thanh toán đủ";
      debt.soBienLai = "BL-2026-" + String(Date.now()).slice(-6);
      debt.ngayThu = U.nowIsoVietnam();
      debt.maGDNganHang = tx.maGDNganHang;
      debt.nguoiDoiSoat = "Trần Thị Hương (Phòng Kế toán)";
      // Tự động mở khóa cổng nếu đang bị khóa (BR-23)
      acc.coKhoaCongHocPhi = false;
      window.STU.MockDb.save(db);
      session.user.feeLocked = false;
      session.user.scope = "FULL";
      session.user.permissions = acc.permissions;
      setSession(session.token, session.user);
      return envelope(true, 200, "OK", "Kế toán đã xác nhận gạch nợ 100%, mở khóa cổng học vụ và xuất Biên lai điện tử PDF!", { tx, debt });
    }

    // ---------- API-061: POST /health-insurance/me ----------
    if (method === "POST" && path === "/health-insurance/me") {
      if (!/^[0-9]{10}$/.test(body?.maSoBHXH || "")) {
        return envelope(false, 400, "ERR-VAL-001", "Mã số BHXH bắt buộc phải gồm đúng 10 chữ số.");
      }
      const debt = (db.debts[maSV] || []).find((d) => d.maHocKy === db.semester.maHocKy);
      if (debt) {
        debt.maSoBHXH = body.maSoBHXH;
        debt.trangThaiBHYT = "Chờ CTSV duyệt";
        window.STU.MockDb.save(db);
      }
      return envelope(true, 200, "OK", "Đã nộp kê khai thẻ BHYT địa phương vào hàng đợi Phòng CTSV duyệt.");
    }

    // ---------- API-087: GET /students/me/transcript ----------
    if (method === "GET" && path === "/students/me/transcript") {
      const sv = db.students[maSV];
      const rows = db.transcripts[maSV] || [];
      return envelope(true, 200, "OK", "Tải bảng điểm thành công.", {
        student: sv,
        rows
      });
    }

    // ---------- API-088: POST /grade-appeals (BR-16: <=7 ngày & 1 đơn/môn) ----------
    if (method === "POST" && path === "/grade-appeals") {
      const rows = db.transcripts[maSV] || [];
      const row = rows.find((r) => r.maDK_KQHT === Number(body?.maDK_KQHT));
      if (!row) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy học phần.");
      if (row.appeal) {
        return envelope(false, 409, "ERR-EXAM-004", "Bạn đã gửi đơn phúc khảo cho học phần này trước đó (mỗi môn tối đa 01 đơn).");
      }
      const diffDays = Math.floor((Date.now() - new Date(row.ngayCongBo).getTime()) / 86400000);
      if (diffDays > 7) {
        return envelope(false, 422, "ERR-EXAM-003", `Đã quá thời hạn 07 ngày nộp đơn phúc khảo cho học phần này (đã qua ${diffDays} ngày từ ngày công bố).`);
      }
      if (!body?.lyDo || body.lyDo.trim().length < 5) {
        return envelope(false, 400, "ERR-VAL-001", "Vui lòng nhập lý do phúc khảo tối thiểu 5 ký tự.");
      }
      row.appeal = {
        maDonPK: Date.now() % 10000,
        ngayGui: U.nowIsoVietnam().substring(0, 10),
        lyDo: body.lyDo.trim(),
        trangThai: "Chờ chấm phúc khảo"
      };
      window.STU.MockDb.save(db);
      return envelope(true, 201, "OK", "Đã gửi đơn phúc khảo thành công. Phòng Đào tạo sẽ rút bài theo Số phách chuyển Khoa chấm lại.", row.appeal);
    }

    // ---------- API-105: GET /students/me/graduation-progress (BR-21 + ERD v7) ----------
    if (method === "GET" && path === "/students/me/graduation-progress") {
      const sv = db.students[maSV];
      const ctk = db.curricula[sv.maCTK];
      const reqCerts = db.requiredCertificates[sv.maCTK] || [];
      const myCerts = db.studentCertificates[maSV] || [];
      const myTheses = db.studentTheses[maSV] || [];
      const hist = db.transcripts[maSV] || [];

      const dk1Dat = sv.tinChiTichLuy >= ctk.tongTinChiChuan;
      const monNoCount = ctk.courses.filter((c) => {
        if (c.loaiHocPhan !== "Bắt buộc") return false;
        if (c.maMonHoc === "CS499") {
          return !myTheses.some((t) => t.trangThaiKhoaLuan === "Đã khóa điểm bảo vệ" && t.diemHe4 >= 1.0);
        }
        const mHist = hist.filter((h) => h.maMonHoc === c.maMonHoc);
        if (mHist.length === 0) return false; // Mock: chỉ đếm môn đã học nhưng còn F hoặc KL chưa xong
        return Math.max(...mHist.map((h) => h.diemHe4)) < 1.0;
      }).length;
      const dk2Dat = monNoCount === 0 && sv.cpaToanKhoa >= ctk.cpaToiThieuTN;
      const dk3Dat = sv.tongNgayCTXH >= ctk.soNgayCTXHToiThieu;

      const certDetails = reqCerts.map((rc) => {
        const found = myCerts.find((mc) => mc.maLoaiCC === rc.maLoaiCC);
        const dat = found && (found.trangThaiCC === "Hợp lệ" || found.trangThaiCC === "Đã cấp phát");
        return {
          ...rc,
          trangThai: found ? found.trangThaiCC : "Chưa nộp",
          ketQua: found ? found.ketQua : "—",
          soHieu: found ? found.soHieu : "—",
          dat: !!dat
        };
      });
      const dk4Dat = certDetails.every((c) => c.dat);

      const reasons = [];
      if (!dk1Dat) reasons.push(`Thiếu ${ctk.tongTinChiChuan - sv.tinChiTichLuy} tín chỉ tích lũy theo ${ctk.maCTK}`);
      if (!dk2Dat) reasons.push(`CPA < ${ctk.cpaToiThieuTN.toFixed(2)} hoặc còn ${monNoCount} môn bắt buộc/Khóa luận chưa hoàn thành`);
      if (!dk3Dat) reasons.push(`Thiếu ${(ctk.soNgayCTXHToiThieu - sv.tongNgayCTXH).toFixed(1)} ngày CTXH theo chuẩn khóa ${ctk.nienKhoaApDung}`);
      if (!dk4Dat) {
        const missing = certDetails.filter((c) => !c.dat).map((c) => `${c.tenChungChi} (${c.trangThai})`);
        reasons.push("Chứng chỉ chưa đạt: " + missing.join("; "));
      }

      return envelope(true, 200, "OK", "Tải tiến độ xét tốt nghiệp thành công.", {
        student: sv,
        ctk,
        dk1_TinChi: { dat: dk1Dat, hienTai: sv.tinChiTichLuy, yeuCau: ctk.tongTinChiChuan },
        dk2_MonVaCPA: { dat: dk2Dat, soMonBatBuocNo: monNoCount, cpaToanKhoa: sv.cpaToanKhoa, yeuCauCPA: ctk.cpaToiThieuTN },
        dk3_CTXH: { dat: dk3Dat, hienTai: sv.tongNgayCTXH, yeuCau: ctk.soNgayCTXHToiThieu },
        dk4_ChungChi: { dat: dk4Dat, chiTiet: certDetails },
        theses: myTheses,
        ketLuanTamThoi: reasons.length === 0 ? "Đủ 4 điều kiện tốt nghiệp" : "Chưa đủ điều kiện",
        lyDoChuaDat: reasons.join(" | ")
      });
    }

    // ---------- API-096: POST /certificates/me ----------
    if (method === "POST" && path === "/certificates/me") {
      if (!body?.maLoaiCC || !body?.soHieu || !body?.ketQua) {
        return envelope(false, 400, "ERR-VAL-001", "Vui lòng nhập đầy đủ Loại chứng chỉ, Số hiệu và Kết quả/Điểm số.");
      }
      const list = db.studentCertificates[maSV] || [];
      const existing = list.find((c) => c.maLoaiCC === body.maLoaiCC);
      const rec = {
        maCC_SV: Date.now() % 10000,
        maLoaiCC: body.maLoaiCC,
        tenChungChi: body.tenChungChi || body.maLoaiCC,
        soHieu: body.soHieu.trim(),
        ngayCap: body.ngayCap || U.nowIsoVietnam().substring(0, 10),
        ketQua: body.ketQua.trim(),
        fileScan: body.fileName || "cert_scan.pdf",
        trangThaiCC: "Chờ duyệt"
      };
      if (existing) Object.assign(existing, rec);
      else list.push(rec);
      db.studentCertificates[maSV] = list;
      window.STU.MockDb.save(db);
      return envelope(true, 201, "OK", "Đã nộp minh chứng chứng chỉ quốc tế thành công. Trạng thái: Chờ P.ĐT hậu kiểm.", rec);
    }


    // =========================================================================
    // PHÂN HỆ GIẢNG VIÊN & CỐ VẤN HỌC TẬP (CỔNG 1 – HTML5/JS + BOOTSTRAP 5)
    // =========================================================================

    // ---------- API-033: GET /lecturers/me/profile (SCR-018 / UC-12) ----------
    if (method === "GET" && path === "/lecturers/me/profile") {
      const gv = db.lecturers[maSV];
      if (!gv) return envelope(false, 403, "ERR-RBAC-001", "Chỉ tài khoản Giảng viên mới có quyền truy cập hồ sơ giảng viên.");
      const myClasses = db.teachingClasses.filter((c) => c.maGV === maSV);
      const myBags = db.examBags.filter((b) => b.maGVCham === maSV);
      const myTheses = db.gvThesisSupervisions.filter((t) => t.maGVHuongDan === maSV);
      const myAdvClasses = db.advisorClasses.filter((c) => c.maCVHT === maSV);
      return envelope(true, 200, "OK", "Tải hồ sơ Giảng viên thành công.", {
        ...gv,
        stats: {
          soLopGiangDay: myClasses.length,
          soTuiChamPhach: myBags.length,
          soSinhVienHuongDanKL: myTheses.length,
          soLopChuNhiem: myAdvClasses.length
        }
      });
    }

    // ---------- API-050: GET /timetables/me (SCR-028 / UC-21) ----------
    if (method === "GET" && path === "/timetables/me") {
      const teaching = db.teachingClasses.filter((c) => c.maGV === maSV).map((c) => ({
        maLHP: c.maLHP, maMonHoc: c.maMonHoc, tenMonHoc: c.tenMonHoc, soTinChi: c.soTinChi,
        maPhong: c.maPhong, thu: c.thu, tietBD: c.tietBD, soTiet: c.soTiet, tuanHoc: c.tuanHoc,
        siSoHienTai: c.siSoHienTai, trangThaiLHP: c.trangThaiLHP
      }));
      const proctoring = db.proctoringSchedules.filter((p) => p.maGV === maSV);
      const makeups = db.makeupRequests.filter((m) => m.maGV === maSV);
      return envelope(true, 200, "OK", "Tải thời khóa biểu giảng dạy & lịch coi thi thành công.", {
        semester: db.semester,
        teaching,
        proctoring,
        makeups,
        rooms: db.rooms
      });
    }

    // ---------- API-051: POST /makeup-classes (SCR-028 / UC-21 / BR-07) ----------
    if (method === "POST" && path === "/makeup-classes") {
      const cls = db.teachingClasses.find((c) => c.maLHP === body?.maLHP && c.maGV === maSV);
      if (!cls) return envelope(false, 403, "ERR-RBAC-003", "Bạn chỉ được lập phiếu Báo nghỉ – Dạy bù cho lớp mình trực tiếp giảng dạy.");
      if (cls.trangThaiLHP !== "Đang học") return envelope(false, 422, "ERR-VAL-001", "Chỉ được lập phiếu Báo nghỉ – Dạy bù khi lớp ở trạng thái Đang học.");

      const room = db.rooms.find((r) => r.maPhong === body?.maPhongBu);
      if (!room) return envelope(false, 400, "ERR-VAL-001", "Phòng dạy bù không tồn tại.");
      if (room.sucChuaToiDa < cls.siSoHienTai) {
        return envelope(false, 422, "ERR-PLAN-002", `Sức chứa phòng ${room.maPhong} (${room.sucChuaToiDa}) nhỏ hơn sĩ số hiện tại của lớp (${cls.siSoHienTai}).`);
      }

      const ngayDayBu = body?.ngayDayBu || "";
      const tietBD = Number(body?.tietBD);
      const soTiet = Number(body?.soTiet || cls.soTietBuoi);
      const endTiet = tietBD + soTiet - 1;
      if (!body?.buoiNghi || !ngayDayBu || !body?.lyDo || body.lyDo.trim().length < 5) {
        return envelope(false, 400, "ERR-VAL-001", "Vui lòng nhập đầy đủ Ngày nghỉ, Ngày dạy bù và Lý do (tối thiểu 5 ký tự).");
      }

      // Compute weekday (JS getDay: 0=Sun->8, 1=Mon->2 ... 6=Sat->7)
      const jsDay = new Date(ngayDayBu + "T08:00:00").getDay();
      const thuBu = jsDay === 0 ? 8 : jsDay + 1;

      // BR-07 Check 1: Trùng lịch phòng học với các lớp khác hoặc phiếu dạy bù khác
      const roomConflictLhp = db.teachingClasses.find((c) => c.maPhong === room.maPhong && c.thu === thuBu && (tietBD <= (c.tietBD + c.soTiet - 1) && c.tietBD <= endTiet));
      if (roomConflictLhp) {
        return envelope(false, 422, "ERR-PLAN-001", `Phòng ${room.maPhong} bị trùng lịch Thứ ${thuBu} Tiết ${tietBD}–${endTiet} với lớp ${roomConflictLhp.maLHP} (${roomConflictLhp.tenMonHoc}).`);
      }

      // BR-07 Check 2: Trùng lịch dạy khác hoặc ca coi thi của chính Giảng viên
      const gvConflictLhp = db.teachingClasses.find((c) => c.maGV === maSV && c.thu === thuBu && (tietBD <= (c.tietBD + c.soTiet - 1) && c.tietBD <= endTiet));
      if (gvConflictLhp) {
        return envelope(false, 422, "ERR-PLAN-001", `Giảng viên bị trùng lịch giảng dạy Thứ ${thuBu} Tiết ${tietBD}–${endTiet} với lớp ${gvConflictLhp.maLHP}.`);
      }
      const gvConflictExam = db.proctoringSchedules.find((p) => p.maGV === maSV && p.ngayThi === ngayDayBu && (tietBD <= (p.tietBD + p.soTiet - 1) && p.tietBD <= endTiet));
      if (gvConflictExam) {
        return envelope(false, 422, "ERR-PLAN-001", `Giảng viên bị trùng lịch coi thi ngày ${U.formatDateVn(ngayDayBu)} với ca thi ${gvConflictExam.maCaThi} (${gvConflictExam.tenMonThi}).`);
      }

      const rec = {
        maPhieuDayBu: Date.now() % 100000,
        maLHP: cls.maLHP, tenMonHoc: cls.tenMonHoc, maGV: maSV,
        buoiNghi: body.buoiNghi, ngayDayBu, tietBD, soTiet, maPhongBu: room.maPhong,
        lyDo: body.lyDo.trim(), trangThai: "Chờ duyệt dạy bù"
      };
      db.makeupRequests.unshift(rec);
      window.STU.MockDb.save(db);
      return envelope(true, 201, "OK", "Đã lập phiếu Báo nghỉ – Dạy bù thành công (Chờ Phòng Đào tạo phê duyệt).", rec);
    }

    // ---------- API-073 / 074: Attendance (SCR-039 / UC-31 / BR-12) ----------
    if (method === "GET" && path === "/lecturer/classes") {
      const list = db.teachingClasses.filter((c) => c.maGV === maSV);
      return envelope(true, 200, "OK", "Tải danh sách lớp giảng dạy thành công.", list);
    }

    if (method === "POST" && /^\/course-sections\/[^/]+\/attendance$/.test(path)) {
      const maLHP = path.split("/")[2];
      const cls = db.teachingClasses.find((c) => c.maLHP === maLHP);
      if (!cls) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy lớp học phần.");
      if (cls.maGV !== maSV) return envelope(false, 403, "ERR-RBAC-003", "Bạn không phải giảng viên phụ trách lớp học phần này.");
      if (cls.coKhoaDiemDanhCuoi || cls.trangThaiLHP !== "Đang học") {
        return envelope(false, 409, "ERR-VAL-001", "Lớp học phần đã khóa điểm danh buổi cuối, không thể chỉnh sửa.");
      }
      const items = body?.items || [];
      for (const it of items) {
        const row = cls.roster.find((r) => r.maDK_KQHT === Number(it.maDK_KQHT));
        if (row && ["Có mặt", "Đi trễ", "Vắng có phép", "Vắng không phép"].includes(it.trangThaiChuyenCan)) {
          row.currentStatus = it.trangThaiChuyenCan;
        }
      }
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", `Đã lưu điểm danh buổi hiện tại của lớp ${maLHP} thành công (quy đổi 02 đi trễ = 01 vắng KP).`, cls);
    }

    if (method === "POST" && /^\/course-sections\/[^/]+\/attendance\/lock$/.test(path)) {
      const maLHP = path.split("/")[2];
      const cls = db.teachingClasses.find((c) => c.maLHP === maLHP);
      if (!cls) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy lớp học phần.");
      if (cls.maGV !== maSV) return envelope(false, 403, "ERR-RBAC-003", "Bạn không có quyền khóa điểm danh lớp này.");
      if (cls.coKhoaDiemDanhCuoi) return envelope(false, 409, "ERR-VAL-001", "Điểm danh buổi cuối đã được khóa trước đó.");
      cls.coKhoaDiemDanhCuoi = true;
      cls.trangThaiLHP = "Chờ điểm thi"; // Chuyển máy trạng thái LHP
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", `Đã khóa điểm danh buổi cuối lớp ${maLHP}. Trạng thái lớp tự động chuyển sang "Chờ điểm thi".`, cls);
    }

    // ---------- API-075 / 076: Midterm & Process Grades (SCR-040 / UC-32) ----------
    if (method === "PUT" && /^\/course-sections\/[^/]+\/grades\/midterm$/.test(path)) {
      const maLHP = path.split("/")[2];
      const cls = db.teachingClasses.find((c) => c.maLHP === maLHP);
      if (!cls) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy lớp học phần.");
      if (cls.maGV !== maSV) return envelope(false, 403, "ERR-RBAC-003", "Bạn không có quyền nhập điểm lớp này.");
      if (cls.coKhoaDiemQTGK) {
        return envelope(false, 409, "ERR-EXAM-002", "Điểm quá trình & giữa kỳ đã khóa sổ. Mọi điều chỉnh bắt buộc phải lập Tờ trình xin mở khóa sửa điểm.");
      }
      for (const g of (body?.grades || [])) {
        const row = cls.roster.find((r) => r.maDK_KQHT === Number(g.maDK_KQHT));
        if (!row) continue;
        const qt = g.diemQT === "" || g.diemQT === null ? null : Number(g.diemQT);
        const gk = g.diemGK === "" || g.diemGK === null ? null : Number(g.diemGK);
        if ((qt !== null && (isNaN(qt) || qt < 0 || qt > 10)) || (gk !== null && (isNaN(gk) || gk < 0 || gk > 10))) {
          return envelope(false, 400, "ERR-VAL-001", `Điểm của sinh viên ${row.maSV} phải nằm trong khoảng 0.00 – 10.00.`);
        }
        row.diemQT = qt;
        row.diemGK = gk;
      }
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", `Đã lưu tạm điểm quá trình & giữa kỳ lớp ${maLHP}.`, cls);
    }

    if (method === "POST" && /^\/course-sections\/[^/]+\/grades\/midterm\/lock$/.test(path)) {
      const maLHP = path.split("/")[2];
      const cls = db.teachingClasses.find((c) => c.maLHP === maLHP);
      if (!cls) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy lớp học phần.");
      if (cls.maGV !== maSV) return envelope(false, 403, "ERR-RBAC-003", "Không có quyền khóa điểm lớp này.");
      if (cls.coKhoaDiemQTGK) return envelope(false, 409, "ERR-EXAM-002", "Điểm quá trình & giữa kỳ đã được khóa trước đó.");
      const missing = cls.roster.find((r) => r.diemQT === null || r.diemGK === null);
      if (missing) {
        return envelope(false, 422, "ERR-VAL-001", `Sinh viên ${missing.maSV} (${missing.hoTen}) chưa đủ điểm QT/GK. Vui lòng nhập đủ 100% trước khi khóa.`);
      }
      cls.coKhoaDiemQTGK = true;
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", `Đã khóa Điểm quá trình & Giữa kỳ lớp ${maLHP}. Điểm hiển thị ngay trên cổng Sinh viên!`, cls);
    }

    // ---------- API-089: POST /grade-appeals/unlock-requests (SSD-03 / UC-37) ----------
    if (method === "GET" && path === "/grade-appeals/unlock-requests/me") {
      return envelope(true, 200, "OK", "Tải tờ trình sửa điểm thành công.", db.gradeUnlockRequests.filter((u) => u.nguoiLap === maSV));
    }

    if (method === "POST" && path === "/grade-appeals/unlock-requests") {
      const diemDeXuat = Number(body?.diemDeXuat);
      if (isNaN(diemDeXuat) || diemDeXuat < 0 || diemDeXuat > 10) {
        return envelope(false, 400, "ERR-VAL-001", "Điểm đề xuất phải nằm trong [0.00..10.00].");
      }
      if (!body?.lyDoSuaDiem || body.lyDoSuaDiem.trim().length < 10) {
        return envelope(false, 400, "ERR-VAL-001", "Vui lòng nhập lý do sửa điểm tối thiểu 10 ký tự (lưu vào AUDIT_LOG).");
      }
      const files = body?.files || [];
      if (files.length === 0 || files.length > 5) {
        return envelope(false, 400, "ERR-FILE-002", "Tờ trình xin sửa điểm phải đính kèm từ 1 đến tối đa 5 tệp ảnh bài thi minh chứng (<= 5MB/tệp).");
      }
      const rec = {
        maToTrinh: Date.now() % 100000,
        maDK_KQHT: Number(body.maDK_KQHT),
        maLHP: body.maLHP,
        maSV: body.maSV,
        loaiDiemSua: body.loaiDiemSua || "GK",
        diemCu: Number(body.diemCu),
        diemDeXuat,
        nguoiLap: maSV,
        lyDo: body.lyDoSuaDiem.trim(),
        files,
        trangThai: "Chờ Trưởng P.ĐT duyệt",
        createdAt: U.nowIsoVietnam()
      };
      db.gradeUnlockRequests.unshift(rec);
      window.STU.MockDb.save(db);
      return envelope(true, 201, "OK", `Đã lập Tờ trình Mở khóa Sửa điểm #${rec.maToTrinh} (Chờ Trưởng P.ĐT duyệt bất kiêm nhiệm – BR-15).`, rec);
    }

    // ---------- API-084 / 085: Blind Grading Exam Bags (SCR-044 / UC-35 / BR-13) ----------
    if (method === "GET" && path === "/exams/bags") {
      // Trả danh sách túi giao cho GV hiện tại (ẩn hoàn toàn MaSV/HoTen)
      const myBags = db.examBags
        .filter((b) => b.maGVCham === maSV)
        .map((b) => ({
          maTuiBaiThi: b.maTuiBaiThi, maLHP: b.maLHP, tenMonHoc: b.tenMonHoc,
          ngayThi: b.ngayThi, caThi: b.caThi, trangThaiTui: b.trangThaiTui,
          tongSoBai: b.papers.length,
          daNhap: b.papers.filter((p) => p.vangThi || (p.diemThiPhach !== null && p.diemThiPhach !== "")).length
        }));
      return envelope(true, 200, "OK", "Tải danh sách túi bài thi được giao chấm thành công.", myBags);
    }

    if (method === "GET" && /^\/exams\/bags\/[^/]+\/grades$/.test(path)) {
      const maTui = path.split("/")[3];
      const bag = db.examBags.find((b) => b.maTuiBaiThi === maTui);
      if (!bag) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy túi bài thi.");
      // CHỐT BẢO MẬT BR-13 / AC-13: Chặn GV không được giao chấm túi này
      if (bag.maGVCham !== maSV) {
        return envelope(false, 403, "ERR-RBAC-003", `Từ chối truy cập: Túi bài thi ${maTui} không được Phòng Đào tạo giao cho bạn chấm!`);
      }
      // DTO ẩn danh tuyệt đối (chỉ đúng 5 trường chuẩn BM-EXAM-02)
      return envelope(true, 200, "OK", "Tải danh sách phách ẩn danh thành công.", {
        maTuiBaiThi: bag.maTuiBaiThi, tenMonHoc: bag.tenMonHoc, ngayThi: bag.ngayThi,
        caThi: bag.caThi, trangThaiTui: bag.trangThaiTui, tongSoBai: bag.papers.length,
        items: bag.papers.map((p) => ({
          stt: p.stt, maTuiBaiThi: bag.maTuiBaiThi, soPhachAnDanh: p.soPhachAnDanh,
          diemThiPhach: p.diemThiPhach, vangThi: p.vangThi, ghiChuBaiThi: p.ghiChuBaiThi
        }))
      });
    }

    if (method === "PUT" && /^\/exams\/bags\/[^/]+\/grades$/.test(path)) {
      const maTui = path.split("/")[3];
      const bag = db.examBags.find((b) => b.maTuiBaiThi === maTui);
      if (!bag) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy túi bài thi.");
      if (bag.maGVCham !== maSV) return envelope(false, 403, "ERR-RBAC-003", "Bạn không có quyền chấm túi bài thi này.");
      if (bag.trangThaiTui !== "Đã giao chấm") {
        return envelope(false, 409, "ERR-EXAM-002", "Túi bài thi đã khóa điểm, không thể chỉnh sửa trực tiếp.");
      }
      for (const it of (body?.items || [])) {
        const p = bag.papers.find((x) => x.soPhachAnDanh === it.soPhachAnDanh);
        if (!p) continue;
        p.vangThi = !!it.vangThi;
        if (p.vangThi) {
          p.diemThiPhach = 0.0;
          p.ghiChuBaiThi = it.ghiChuBaiThi || "Vắng thi";
        } else {
          const val = it.diemThiPhach === "" || it.diemThiPhach === null ? null : Number(it.diemThiPhach);
          if (val !== null && (isNaN(val) || val < 0 || val > 10)) {
            return envelope(false, 400, "ERR-VAL-001", `Điểm số phách ${p.soPhachAnDanh} không hợp lệ (chỉ nhận 0.00 – 10.00).`);
          }
          p.diemThiPhach = val;
          p.ghiChuBaiThi = it.ghiChuBaiThi || "";
        }
      }
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", `Đã lưu tạm điểm túi phách ${maTui} thành công.`);
    }

    if (method === "POST" && /^\/exams\/bags\/[^/]+\/lock$/.test(path)) {
      const maTui = path.split("/")[3];
      const bag = db.examBags.find((b) => b.maTuiBaiThi === maTui);
      if (!bag) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy túi bài thi.");
      if (bag.maGVCham !== maSV) return envelope(false, 403, "ERR-RBAC-003", "Không có quyền khóa túi bài thi này.");
      if (bag.trangThaiTui !== "Đã giao chấm") return envelope(false, 409, "ERR-EXAM-002", "Túi bài thi đã được khóa trước đó.");

      // Yêu cầu 100% số phách hợp lệ (không Partial Commit - ERR-EXAM-001)
      const incomplete = bag.papers.filter((p) => !p.vangThi && (p.diemThiPhach === null || p.diemThiPhach === ""));
      if (incomplete.length > 0) {
        const codes = incomplete.map((x) => x.soPhachAnDanh).join(", ");
        return envelope(false, 422, "ERR-EXAM-001", `Chưa thể khóa túi! Còn ${incomplete.length} số phách chưa nhập điểm (${codes}). Bắt buộc đủ 100% bài thi hợp lệ.`);
      }
      bag.trangThaiTui = "Đã khóa điểm túi phách";
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", `Đã khóa điểm túi phách ${maTui} thành công! Chuyển Phòng Đào tạo ghép phách & công bố.`, bag);
    }

    // ---------- API-102 / 103: Thesis Supervision & Grading (SCR-052 / UC-42 / ERD v7) ----------
    if (method === "GET" && path === "/theses/supervisions/me") {
      const list = db.gvThesisSupervisions.filter((t) => t.maGVHuongDan === maSV);
      return envelope(true, 200, "OK", "Tải danh sách hướng dẫn Khóa luận thành công.", list);
    }

    if (method === "PATCH" && /^\/theses\/registrations\/\d+\/defense-eligibility$/.test(path)) {
      const id = Number(path.split("/")[3]);
      const rec = db.gvThesisSupervisions.find((t) => t.id === id);
      if (!rec) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy hồ sơ Khóa luận.");
      if (rec.maGVHuongDan !== maSV) return envelope(false, 403, "ERR-RBAC-003", "Chỉ Giảng viên hướng dẫn được phép xác nhận điều kiện bảo vệ.");
      if (rec.trangThaiKhoaLuan === "Đã khóa điểm bảo vệ") return envelope(false, 409, "ERR-EXAM-002", "Điểm Khóa luận đã được Phòng Đào tạo khóa sổ.");

      rec.nhanXetTienDo = (body?.nhanXetTienDo || "").trim();
      rec.coChoPhepBaoVe = !!body?.coChoPhepBaoVe;
      if (rec.coChoPhepBaoVe) {
        rec.trangThaiKhoaLuan = "Đủ điều kiện bảo vệ";
        if (rec.diemTongKetKL === 0.0 && rec.diemGVHD === null) {
          rec.diemTongKetKL = null; rec.diemChu = null; rec.diemHe4 = null;
        }
      } else {
        // Không được bảo vệ -> tự động gán 0.0 / F (FR-GV-04)
        rec.trangThaiKhoaLuan = "Không được bảo vệ";
        rec.diemGVHD = null; rec.diemGVPB = null; rec.diemHD = null;
        rec.diemTongKetKL = 0.0; rec.diemChu = "F"; rec.diemHe4 = 0.0;
      }
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", rec.coChoPhepBaoVe
        ? `Đã xác nhận SV ${rec.hoTenSV} Đủ điều kiện bảo vệ Khóa luận.`
        : `Đã đánh dấu Không được bảo vệ (tự động gán 0.0 / F – SV được đăng ký lại đợt cố định T5/T11 tiếp theo).`, rec);
    }

    if (method === "PUT" && /^\/theses\/registrations\/\d+\/grades$/.test(path)) {
      const id = Number(path.split("/")[3]);
      const rec = db.gvThesisSupervisions.find((t) => t.id === id);
      if (!rec) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy hồ sơ Khóa luận.");
      if (rec.maGVHuongDan !== maSV) return envelope(false, 403, "ERR-RBAC-003", "Không có quyền chấm điểm hồ sơ Khóa luận này.");
      if (rec.coChoPhepBaoVe !== true) {
        return envelope(false, 422, "ERR-GRAD-001", "Chặn nhập điểm Hội đồng: Giảng viên hướng dẫn chưa tích xác nhận Cho phép bảo vệ.");
      }
      const d1 = Number(body?.diemGVHD), d2 = Number(body?.diemGVPB), d3 = Number(body?.diemHD);
      if ([d1, d2, d3].some((v) => isNaN(v) || v < 0 || v > 10)) {
        return envelope(false, 400, "ERR-VAL-001", "Cả 3 đầu điểm Khóa luận phải nằm trong [0.00..10.00].");
      }
      // 30% GVHD + 30% GVPB + 40% Hội đồng = 100%, làm tròn HALF_UP 1 số TP theo BR-14
      const rawTk = (d1 * 30 + d2 * 30 + d3 * 40) / 100;
      const tk = U.roundGradeBR14(rawTk);
      const conv = U.toLetterGrade(tk);
      rec.diemGVHD = d1; rec.diemGVPB = d2; rec.diemHD = d3;
      rec.diemTongKetKL = tk; rec.diemChu = conv.chu; rec.diemHe4 = conv.he4;
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", `Đã cập nhật 3 đầu điểm Khóa luận: Điểm TK = ${tk.toFixed(1)} (${conv.chu} – Hệ 4: ${conv.he4.toFixed(1)}).`, rec);
    }

    // ---------- API-027 / 028: CVHT Advisor Classes (SCR-015 / UC-10) ----------
    if (method === "GET" && path === "/advisors/me/classes") {
      if (!acc.roles.includes("ROLE_CVHT")) {
        return envelope(false, 403, "ERR-RBAC-001", "Tài khoản không có vai trò Cố vấn học tập (ROLE_CVHT).");
      }
      const myClasses = db.advisorClasses.filter((c) => c.maCVHT === maSV);
      return envelope(true, 200, "OK", "Tải danh sách lớp hành chính chủ nhiệm thành công.", myClasses);
    }

    if (method === "GET" && /^\/advisors\/classes\/[^/]+\/students$/.test(path)) {
      const maLopHC = path.split("/")[3];
      const cls = db.advisorClasses.find((c) => c.maLopHC === maLopHC);
      if (!cls || cls.maCVHT !== maSV) {
        return envelope(false, 403, "ERR-RBAC-003", "Bạn không có quyền tra cứu sinh viên lớp không do mình chủ nhiệm.");
      }
      return envelope(true, 200, "OK", "Tải danh sách sinh viên lớp chủ nhiệm thành công.", cls);
    }

    // ---------- API-094: CVHT DRL Level 2 Review (SCR-049 / UC-39 / BR-18) ----------
    if (method === "GET" && path === "/drl/advisor/pending") {
      if (!acc.roles.includes("ROLE_CVHT")) {
        return envelope(false, 403, "ERR-RBAC-001", "Tài khoản không có quyền duyệt ĐRL Cấp 2 (ROLE_CVHT).");
      }
      const list = db.drlForms.filter((f) => f.maCVHT === maSV);
      return envelope(true, 200, "OK", "Tải danh sách phiếu ĐRL lớp chủ nhiệm thành công.", list);
    }

    if (method === "POST" && /^\/drl\/\d+\/cvht-decide$/.test(path)) {
      const maPhieu = Number(path.split("/")[2]);
      const form = db.drlForms.find((f) => f.maPhieuDRL === maPhieu);
      if (!form) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy phiếu Điểm rèn luyện.");
      if (form.maCVHT !== maSV) return envelope(false, 403, "ERR-RBAC-003", "Phiếu ĐRL không thuộc lớp bạn làm Cố vấn học tập.");
      if (form.trangThaiDRL !== "Chờ CVHT duyệt") {
        return envelope(false, 409, "ERR-CTSV-001", `Phiếu đang ở trạng thái "${form.trangThaiDRL}", không thể thao tác duyệt Cấp 2.`);
      }

      const action = body?.action;
      if (action === "RETURN_TO_STUDENT") {
        if (!body?.lyDo || body.lyDo.trim().length < 5) {
          return envelope(false, 400, "ERR-VAL-001", "Vui lòng nhập lý do trả về để sinh viên biết cần chỉnh sửa mục nào (tối thiểu 5 ký tự).");
        }
        form.ghiChuCVHT = body.lyDo.trim();
        form.trangThaiDRL = "Sinh viên đang chấm";
        window.STU.MockDb.save(db);
        return envelope(true, 200, "OK", `Đã trả về phiếu ĐRL #${maPhieu} (${form.hoTen}) cho sinh viên chỉnh sửa lại.`, form);
      }

      if (action === "APPROVE_CLASS") {
        const m1 = Number(body?.m1), m2 = Number(body?.m2), m3 = Number(body?.m3), m4 = Number(body?.m4), m5 = Number(body?.m5);
        if (m1 < 0 || m1 > 20 || m2 < 0 || m2 > 25 || m3 < 0 || m3 > 20 || m4 < 0 || m4 > 25 || m5 < 0 || m5 > 10) {
          return envelope(false, 400, "ERR-VAL-001", "Điểm 5 tiêu chí vượt khung cho phép (M1: 0–20, M2: 0–25, M3: 0–20, M4: 0–25, M5: 0–10 – VAL-07).");
        }
        const tong = Math.max(0, Math.min(100, m1 + m2 + m3 + m4 + m5));
        form.c2 = { m1, m2, m3, m4, m5, tong };
        form.ghiChuCVHT = (body?.lyDo || "CVHT đã đối chiếu minh chứng và duyệt Cấp Lớp.").trim();
        form.trangThaiDRL = "Chờ CTSV chốt";
        window.STU.MockDb.save(db);
        return envelope(true, 200, "OK", `Đã duyệt Cấp Lớp phiếu ĐRL #${maPhieu} (${tong} điểm) và chuyển Phòng CTSV chốt Cấp 3!`, form);
      }

      return envelope(false, 400, "ERR-VAL-001", "Hành động duyệt ĐRL Cấp 2 không hợp lệ.");
    }


    // ---------- API-050 (SV) & API-083: GET /students/me/timetable (FR-SV-03 / UC-21, UC-34) ----------
    if (method === "GET" && path === "/students/me/timetable") {
      const sv = db.students[maSV];
      if (!sv) return envelope(false, 403, "ERR-RBAC-001", "Chỉ tài khoản Sinh viên mới truy cập thời khóa biểu sinh viên.");
      const activeRegs = (db.registrations[maSV] || []).filter((r) => r.trangThaiDK === "Đã đăng ký");
      const classes = activeRegs.map((r) => {
        const sec = db.openSections.find((s) => s.maLHP === r.maLHP);
        return sec ? { ...sec, coPhanLoai: r.coPhanLoai } : null;
      }).filter(Boolean);

      const regLhps = new Set(classes.map((s) => s.maLHP));
      const approvedMakeups = db.makeupRequests.filter((m) => m.trangThai === "Đã duyệt dạy bù" && (regLhps.has(m.maLHP) || m.maLHP === "LHP_CS315_01"));

      const curDebtRaw = (db.debts[maSV] || []).find((d) => d.maHocKy === db.semester.maHocKy);
      const curDebt = curDebtRaw ? calcDebtTotals(curDebtRaw) : { conNo: 0 };
      const hasUnpaidDebt = curDebt.conNo > 0;

      const exams = (db.studentExamSchedules[maSV] || []).map((ex) => ({
        ...ex,
        coCamKetHocPhi: !ex.coCamThi && hasUnpaidDebt
      }));

      return envelope(true, 200, "OK", "Tải thời khóa biểu tuần & lịch thi cuối kỳ thành công.", {
        semester: db.semester,
        conNoHocKy: curDebt.conNo,
        classes,
        approvedMakeups,
        exams
      });
    }

    // ---------- API-090..093: GET /students/me/ctsv (FR-SV-05 / UC-38, UC-39) ----------
    if (method === "GET" && path === "/students/me/ctsv") {
      const sv = db.students[maSV];
      if (!sv) return envelope(false, 403, "ERR-RBAC-001", "Chỉ tài khoản Sinh viên truy cập phân hệ CTSV sinh viên.");
      const residence = db.studentResidences[maSV] || null;
      const activities = db.studentCtsvActivities[maSV] || [];
      const sumM3Raw = activities.reduce((s, a) => s + a.diemCongM3, 0);
      const diemCongMuc3 = Math.min(20, sumM3Raw);
      const ctxhKyNay = activities.reduce((s, a) => s + a.ngayCTXH, 0);
      const drlForm = db.drlForms.find((f) => f.maSV === maSV && f.maHocKy === db.semester.maHocKy) || null;

      return envelope(true, 200, "OK", "Tải dữ liệu Công tác Sinh viên & ĐRL thành công.", {
        semester: db.semester,
        student: sv,
        residence,
        activities,
        diemCongMuc3,
        ctxhKyNay,
        tongNgayCTXH: sv.tongNgayCTXH,
        drlForm,
        hanChamCap1: "2026-12-22"
      });
    }

    // ---------- API-091: POST /students/me/residence (Khai báo nội/ngoại trú + ảnh VNeID <= 5MB) ----------
    if (method === "POST" && path === "/students/me/residence") {
      if (!body?.loaiCuTru || !body?.diaChiCuTru || body.diaChiCuTru.trim().length < 5) {
        return envelope(false, 400, "ERR-VAL-001", "Vui lòng chọn hình thức cư trú và nhập đầy đủ địa chỉ cư trú.");
      }
      if (!body?.anhVNeID) {
        return envelope(false, 400, "ERR-VAL-001", "Bắt buộc tải lên ảnh minh chứng cư trú VNeID (.jpg / .png <= 5MB).");
      }
      const resRec = {
        hanKhaiBao: "2026-12-05",
        loaiCuTru: body.loaiCuTru,
        diaChiCuTru: body.diaChiCuTru.trim(),
        chuNhaHoTen: (body.chuNhaHoTen || "").trim(),
        chuNhaSDT: (body.chuNhaSDT || "").trim(),
        anhVNeID: body.anhVNeID,
        trangThai: "Đạt",
        updatedAt: U.nowIsoVietnam()
      };
      db.studentResidences[maSV] = resRec;

      const drlForm = db.drlForms.find((f) => f.maSV === maSV && f.maHocKy === db.semester.maHocKy);
      if (drlForm && drlForm.trangThaiDRL === "Sinh viên đang chấm") {
        drlForm.trangThaiCuTru = "Đạt";
        drlForm.diemTruMuc2 = (drlForm.kqSHCD ? 0 : 10) + (drlForm.kqKhamSK ? 0 : 5);
        drlForm.c1.m2 = Math.max(0, 25 - drlForm.diemTruMuc2);
        drlForm.c1.tong = Math.max(0, Math.min(100, drlForm.c1.m1 + drlForm.c1.m2 + drlForm.c1.m3 + drlForm.c1.m4 + drlForm.c1.m5));
      }
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", "Đã lưu khai báo cư trú kèm ảnh VNeID (Private Storage). Điểm trừ vi phạm cư trú (-10đ) tại Mục 2 ĐRL đã được gỡ bỏ!", resRec);
    }

    // ---------- API-093: POST /drl/me/submit (SV lưu tạm hoặc gửi Phiếu ĐRL Cấp 1 -> Chờ CVHT duyệt) ----------
    if (method === "POST" && path === "/drl/me/submit") {
      const drlForm = db.drlForms.find((f) => f.maSV === maSV && f.maHocKy === db.semester.maHocKy);
      if (!drlForm) return envelope(false, 404, "ERR-NOTFOUND-001", "Không tìm thấy phiếu Điểm rèn luyện kỳ hiện tại.");
      if (drlForm.trangThaiDRL !== "Sinh viên đang chấm") {
        return envelope(false, 409, "ERR-CTSV-001", `Phiếu ĐRL đang ở trạng thái "${drlForm.trangThaiDRL}", không thể chỉnh sửa Cấp 1.`);
      }

      const maxM2 = Math.max(0, 25 - drlForm.diemTruMuc2);
      const m1 = Number(body?.m1);
      const m2 = Number(body?.m2);
      const m3 = drlForm.diemCongMuc3;
      const m4 = Number(body?.m4);
      const m5 = Number(body?.m5);

      if (isNaN(m1) || m1 < 0 || m1 > 20 || isNaN(m2) || m2 < 0 || m2 > maxM2 || isNaN(m4) || m4 < 0 || m4 > 25 || isNaN(m5) || m5 < 0 || m5 > 10) {
        return envelope(false, 400, "ERR-VAL-001", `Điểm tự chấm vượt khung quy định (M1: 0–20, M2: 0–${maxM2} sau trừ vi phạm, M4: 0–25, M5: 0–10 – VAL-07).`);
      }

      const tong = Math.max(0, Math.min(100, m1 + m2 + m3 + m4 + m5));
      drlForm.c1 = { m1, m2, m3, m4, m5, tong };
      drlForm.c2 = { m1, m2, m3, m4, m5, tong };
      if (body?.minhChungM5 !== undefined) drlForm.minhChungM5 = body.minhChungM5;

      const isDraft = !!body?.isDraft;
      if (!isDraft) {
        drlForm.trangThaiDRL = "Chờ CVHT duyệt";
        drlForm.ghiChuCVHT = "";
      }
      window.STU.MockDb.save(db);
      return envelope(true, 200, "OK", isDraft
        ? `Đã lưu tạm Phiếu ĐRL Cấp 1 (${tong} điểm).`
        : `Đã nộp Phiếu ĐRL Cấp 1 (${tong} điểm) thành công! Phiếu đã chuyển sang hàng đợi "Chờ CVHT duyệt" của CVHT.`, drlForm);
    }

    return envelope(false, 404, "ERR-NOTFOUND-001", `Mock endpoint chưa hỗ trợ: ${method} ${path}`);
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

  function formDataToPlainObject(fd) {
    const obj = {};
    const files = [];
    for (const [k, v] of fd.entries()) {
      if (v instanceof File) {
        obj.fileName = v.name;
        obj[k] = v.name;
        files.push(v.name);
      } else {
        obj[k] = v;
      }
    }
    if (files.length) obj.files = files;
    return obj;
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

  // Unified request method (switches cleanly between Mock Mode and Live Java Core API)
  async function request(method, path, body = null) {
    if (CFG.USE_MOCK) {
      const mockBody = body instanceof FormData ? formDataToPlainObject(body) : body;
      return handleMockRequest(method, path, mockBody);
    }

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
    if (CFG.USE_MOCK) {
      U.showToast(`Chế độ Mock không có tệp nhị phân thật (${fallbackFileName}).`, "info");
      return envelope(true, 200, "OK", "Mock preview");
    }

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
