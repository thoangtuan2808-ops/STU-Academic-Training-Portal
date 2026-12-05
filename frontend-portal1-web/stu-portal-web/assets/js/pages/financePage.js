document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ allowWhenFeeLocked: true, requiredAnyRoles: ["ROLE_SINHVIEN"] });
  if (!user) return;
  window.STU.Layout.renderShell("finance", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  let finData = null;

  async function loadFinance() {
    const res = await API.get("/finance/me/debts");
    if (!res.success) {
      U.showToast(res.message, "danger");
      return;
    }
    finData = res.data;
    // Đồng bộ trạng thái mở khóa cổng học phí (BR-23) từ backend về session localStorage
    const sess = API.getSession();
    if (sess?.user && typeof finData.feeLocked === "boolean" && !!sess.user.feeLocked !== finData.feeLocked) {
      sess.user.feeLocked = finData.feeLocked;
      sess.user.scope = finData.feeLocked ? "FINANCE_ONLY" : "FULL";
      API.setSession(sess.token, sess.user);
      window.STU.Layout.renderShell("finance", sess.user);
    }
    renderBanner();
    renderCurrentDebt();
    renderVietQrPanel();
    renderHistory();
  }

  function renderBanner() {
    const banner = document.getElementById("fee-lock-banner");
    if (finData.feeLocked) banner.classList.remove("d-none");
    else banner.classList.add("d-none");
  }

  function renderCurrentDebt() {
    const cur = finData.debts[0];
    if (!cur) return;
    document.getElementById("fin-hk-title").textContent = `Bảng kê công nợ học kỳ ${cur.maHocKy}`;
    document.getElementById("fin-deadline").textContent = `Hạn chót thanh toán: 23:59:59 ngày ${U.formatDateVn(cur.ngayHanChot)}`;
    const st = document.getElementById("fin-status-badge");
    st.className = `badge ${U.statusBadgeClass(cur.trangThaiCongNo)} py-2 px-3`;
    st.textContent = cur.trangThaiCongNo;

    const bhytBadge = cur.coMienThuBHYT
      ? `<span class="badge badge-soft-green">${U.escapeHtml(cur.trangThaiBHYT)}</span>`
      : `<span class="badge badge-soft-warn">${U.escapeHtml(cur.trangThaiBHYT)}</span> <button class="btn btn-sm btn-link p-0 ms-1" style="font-size:11.5px;" data-bs-toggle="modal" data-bs-target="#bhytModal">Kê khai thẻ BHYT</button>`;

    const hasPending = finData.transactions.some((t) => t.maCongNo === cur.maCongNo && t.trangThai === "Chờ đối soát");
    const canToggleBhtn = cur.trangThaiCongNo === "Chờ thanh toán" && !hasPending;
    const bhtnRate = cur.mucPhiBHTN || 150000;

    document.getElementById("fin-debt-tbody").innerHTML = `
      <tr>
        <td class="fw-semibold">1. Học phí tín chỉ học kỳ</td>
        <td class="text-muted">Tính theo biểu phí học kỳ hiện hành</td>
        <td class="text-end fw-semibold">${U.formatVnd(cur.hocPhiTC)}</td>
      </tr>
      <tr>
        <td class="fw-semibold">2. Bảo hiểm y tế (BHYT)</td>
        <td>${bhytBadge}</td>
        <td class="text-end fw-semibold ${cur.phiBHYT === 0 ? "text-success" : ""}">${U.formatVnd(cur.phiBHYT)}</td>
      </tr>
      <tr>
        <td class="fw-semibold">3. Bảo hiểm tai nạn (Tự nguyện)</td>
        <td>
          <div class="form-check form-switch mb-0">
            <input class="form-check-input" type="checkbox" id="chk-bhtn" ${cur.coDangKyBHTN ? "checked" : ""} ${canToggleBhtn ? "" : "disabled"}>
            <label class="form-check-label" for="chk-bhtn" style="font-size:12px;">
              ${cur.coDangKyBHTN ? `Đã đăng ký (+${U.formatVnd(bhtnRate)})` : `Đăng ký theo nhu cầu (+${U.formatVnd(bhtnRate)})`}
            </label>
          </div>
        </td>
        <td class="text-end fw-semibold ${cur.phiBHTN === 0 ? "text-muted" : ""}">${U.formatVnd(cur.phiBHTN)}</td>
      </tr>
      <tr>
        <td class="fw-semibold">4. Miễn giảm / Khấu trừ kỳ trước</td>
        <td class="text-muted">Chính sách miễn giảm &amp; số dư chuyển kỳ</td>
        <td class="text-end fw-semibold text-success">- ${U.formatVnd(cur.tienMienGiam + cur.khauTruKyTruoc)}</td>
      </tr>
      <tr style="background:#EFF6FF;">
        <td colspan="2" class="fw-bold" style="color:var(--stu-navy);">TỔNG PHẢI THU</td>
        <td class="text-end fw-bold" style="color:var(--stu-navy);font-size:14.5px;">${U.formatVnd(cur.tongPhaiThu)}</td>
      </tr>
      <tr>
        <td colspan="2" class="text-muted fw-semibold">Đã thanh toán</td>
        <td class="text-end fw-semibold text-success">${U.formatVnd(cur.daThanhToan)}</td>
      </tr>
      <tr style="background:${cur.conNo > 0 ? "#FEF2F2" : "#F0FDF4"};">
        <td colspan="2" class="fw-bold ${cur.conNo > 0 ? "text-danger" : "text-success"}">SỐ TIỀN CÒN NỢ</td>
        <td class="text-end fw-bold ${cur.conNo > 0 ? "text-danger" : "text-success"}" style="font-size:17px;">${U.formatVnd(cur.conNo)}</td>
      </tr>`;

    document.getElementById("chk-bhtn")?.addEventListener("change", async (e) => {
      const res = await API.put(`/finance/me/debts/${cur.maCongNo}/bhtn`, { coDangKyBHTN: e.target.checked });
      if (!res.success) {
        U.showToast(res.message, "danger");
        await loadFinance();
        return;
      }
      U.showToast(res.message, "info");
      await loadFinance();
    });
  }

  function renderVietQrPanel() {
    const cur = finData.debts[0];
    const panel = document.getElementById("vietqr-panel-body");
    if (!cur || cur.conNo <= 0) {
      panel.innerHTML = `
        <div class="text-center py-4">
          <i class="bi bi-check-circle-fill text-success" style="font-size:48px;"></i>
          <h6 class="fw-bold text-success mt-2">Đã hoàn tất nghĩa vụ học phí ${U.escapeHtml(cur?.maHocKy || "")}</h6>
          <p class="text-muted mb-3" style="font-size:12.5px;">Bạn có thể xem hoặc tải Biên lai điện tử ngay tại đây.</p>
          <button class="btn btn-sm btn-stu-teal px-3" data-open-receipt="${cur?.maCongNo}"><i class="bi bi-file-pdf-fill me-1"></i>Xem &amp; Tải Biên lai PDF</button>
        </div>`;
      bindReceiptButtons();
      return;
    }

    const pendingTx = finData.transactions.find((t) => t.trangThai === "Chờ đối soát");
    const initTx = finData.transactions.find((t) => t.trangThai === "Khởi tạo mã QR");

    if (pendingTx) {
      panel.innerHTML = `
        <div class="p-3 rounded-3 mb-3" style="background:#FFFBEB;border:1.5px solid #F59E0B;color:#92400E;">
          <div class="fw-bold mb-1"><i class="bi bi-hourglass-split me-1"></i>Giao dịch đang chờ Phòng Kế toán đối soát</div>
          <div style="font-size:12.5px;">Mã tham chiếu: <code><strong>${U.escapeHtml(pendingTx.maThamChieuQR)}</strong></code> • Số tiền: <strong>${U.formatVnd(pendingTx.soTien)}</strong></div>
          <div style="font-size:12px;">Thời điểm gửi: ${U.formatDateTimeVn(pendingTx.createdAt)} • Ảnh biên lai: <strong>${U.escapeHtml(pendingTx.anhBienLai)}</strong></div>
          <div style="font-size:11.5px;margin-top:6px;">Phòng Kế toán sẽ đối chiếu sao kê và xác nhận gạch nợ trong vòng <strong>24 giờ làm việc hành chính</strong>.</div>
        </div>
        ${window.STU.CONFIG.USE_MOCK ? `
          <details class="mt-2" style="font-size:12px;">
            <summary class="text-muted" style="cursor:pointer;">Thao tác mô phỏng xác nhận gạch nợ</summary>
            <div class="mt-2 p-2 rounded-3 bg-light border text-center">
              <button id="btn-sim-kt-confirm" class="btn btn-sm btn-stu-teal px-3"><i class="bi bi-check2-all me-1"></i>Xác nhận gạch nợ 100% &amp; Xuất biên lai</button>
            </div>
          </details>` : ""}`;

      document.getElementById("btn-sim-kt-confirm")?.addEventListener("click", async () => {
        const res = await API.post("/mock/accountant-confirm");
        if (!res.success) { U.showToast(res.message, "danger"); return; }
        U.showToast(res.message, "success");
        const updatedSession = API.getSession();
        if (updatedSession?.user) window.STU.Layout.renderShell("finance", updatedSession.user);
        await loadFinance();
      });
      return;
    }

    if (!initTx) {
      panel.innerHTML = `
        <div class="text-center py-4">
          <i class="bi bi-qr-code-scan text-primary" style="font-size:52px;"></i>
          <h6 class="fw-bold mt-2" style="color:var(--stu-navy);">Thanh toán trực tuyến qua VietQR</h6>
          <p class="text-muted mb-3" style="font-size:12.5px;">Hệ thống tự động tạo mã QR kèm nội dung chuyển khoản định danh riêng cho số tiền còn nợ <strong>${U.formatVnd(cur.conNo)}</strong>.</p>
          <button id="btn-generate-qr" class="btn btn-stu-navy px-4 py-2"><i class="bi bi-qr-code me-2"></i>Tạo mã VietQR thanh toán</button>
        </div>`;
      document.getElementById("btn-generate-qr").addEventListener("click", async () => {
        const res = await API.post("/vietqr-transactions/generate", { maCongNo: cur.maCongNo });
        if (!res.success) { U.showToast(res.message, "danger"); return; }
        U.showToast(res.message, "success");
        await loadFinance();
      });
      return;
    }

    const qrVisualHtml = initTx.vietQrImageUrl
      ? `<img src="${U.escapeHtml(initTx.vietQrImageUrl)}" alt="Mã VietQR ${U.escapeHtml(initTx.maThamChieuQR)}" style="width:154px;height:154px;object-fit:contain;background:#FFF;border-radius:10px;border:1px solid #CBD5E1;" id="vietqr-img-el"><div id="vietqr-svg-fallback" class="d-none">${U.buildVietQrSvg(initTx.maThamChieuQR, 148)}</div>`
      : U.buildVietQrSvg(initTx.maThamChieuQR, 148);

    panel.innerHTML = `
      <div class="d-flex flex-column flex-sm-row gap-3 align-items-center p-3 rounded-3 mb-3" style="background:#EFF6FF;border:1px solid #BFDBFE;">
        <div>${qrVisualHtml}</div>
        <div style="font-size:12.5px;">
          <div class="fw-bold" style="color:var(--stu-navy);">${U.escapeHtml(initTx.bankName || "Ngân hàng Vietcombank (Napas247)")}</div>
          <div class="text-muted">Chủ TK: <strong>${U.escapeHtml(initTx.accountName || "TRƯỜNG ĐH CÔNG NGHỆ SÀI GÒN")}</strong></div>
          <div class="mt-1">Số tài khoản: <strong>${U.escapeHtml(initTx.accountNo || "0071001234567")}</strong></div>
          <div>Số tiền: <strong class="text-danger fs-6">${U.formatVnd(initTx.soTien)}</strong></div>
          <div class="mt-1 p-1 px-2 rounded bg-white border d-flex align-items-center justify-content-between gap-2">
            <code class="fw-bold" style="color:var(--stu-navy);">${U.escapeHtml(initTx.maThamChieuQR)}</code>
            <button type="button" class="btn btn-sm btn-outline-primary py-0 px-2" style="font-size:11px;" id="btn-copy-ref"><i class="bi bi-clipboard"></i> Chép</button>
          </div>
        </div>
      </div>
      <form id="form-submit-receipt">
        <div class="fw-bold mb-2" style="font-size:12.5px;color:var(--stu-navy);">Xác nhận đã chuyển khoản</div>
        <div class="row g-2 mb-2">
          <div class="col-6">
            <label for="rcp-amount" class="form-label mb-1 fw-semibold" style="font-size:11.5px;">Số tiền đã chuyển (VNĐ)</label>
            <input type="number" class="form-control form-control-sm fw-bold" id="rcp-amount" value="${initTx.soTien}" min="1000" max="${cur.conNo}" required>
          </div>
          <div class="col-6">
            <label for="rcp-date" class="form-label mb-1 fw-semibold" style="font-size:11.5px;">Ngày chuyển khoản</label>
            <input type="date" class="form-control form-control-sm" id="rcp-date" value="${U.nowIsoVietnam().substring(0, 10)}" required>
          </div>
        </div>
        <div class="mb-3">
          <label for="rcp-file" class="form-label mb-1 fw-semibold" style="font-size:11.5px;">Ảnh chụp biên lai (.jpg / .png ≤ 5MB) <span class="text-danger">*</span></label>
          <input type="file" class="form-control form-control-sm" id="rcp-file" name="anhBienLai" accept=".jpg,.jpeg,.png" ${window.STU.CONFIG.USE_MOCK ? "" : "required"}>
        </div>
        <button type="submit" class="btn btn-stu-navy w-100 py-2" style="font-size:13px;">
          <i class="bi bi-send-check me-2"></i>Gửi xác nhận chuyển khoản
        </button>
      </form>`;

    const qrImg = document.getElementById("vietqr-img-el");
    if (qrImg) {
      qrImg.addEventListener("error", () => {
        qrImg.classList.add("d-none");
        document.getElementById("vietqr-svg-fallback")?.classList.remove("d-none");
      });
    }

    document.getElementById("btn-copy-ref").addEventListener("click", () => {
      navigator.clipboard?.writeText(initTx.maThamChieuQR);
      U.showToast(`Đã sao chép nội dung chuyển khoản: ${initTx.maThamChieuQR}`, "info");
    });

    const receiptForm = document.getElementById("form-submit-receipt");
    receiptForm.addEventListener("submit", async (e) => {
      e.preventDefault();
      const file = document.getElementById("rcp-file").files?.[0];
      if (!file && !window.STU.CONFIG.USE_MOCK) {
        U.showToast("Vui lòng chọn ảnh chụp biên lai chuyển khoản (.jpg / .png ≤ 5MB).", "danger");
        return;
      }
      if (file) {
        if (!/\.(jpe?g|png)$/i.test(file.name)) {
          U.showToast("Chỉ chấp nhận tệp ảnh định dạng .jpg hoặc .png.", "danger");
          return;
        }
        if (file.size > 5 * 1024 * 1024) {
          U.showToast("Dung lượng ảnh biên lai không được vượt quá 5MB.", "danger");
          return;
        }
      }

      const submitBtn = receiptForm.querySelector('button[type="submit"]');
      if (submitBtn) submitBtn.disabled = true;
      try {
        let res;
        if (window.STU.CONFIG.USE_MOCK) {
          res = await API.post(`/vietqr-transactions/${initTx.maGiaoDichQR}/receipt`, {
            soTienChuyen: document.getElementById("rcp-amount").value,
            ngayChuyenKhoan: document.getElementById("rcp-date").value,
            fileName: file ? file.name : `bienlai_${initTx.maThamChieuQR}.png`
          });
        } else {
          const fd = new FormData();
          fd.append("soTienChuyen", document.getElementById("rcp-amount").value);
          fd.append("ngayChuyenKhoan", document.getElementById("rcp-date").value);
          fd.append("anhBienLai", file);
          res = await API.postForm(`/vietqr-transactions/${initTx.maGiaoDichQR}/receipt`, fd);
        }
        if (!res.success) { U.showToast(res.message, "danger"); return; }
        U.showToast(res.message, "success");
        await loadFinance();
      } finally {
        if (submitBtn) submitBtn.disabled = false;
      }
    });
  }

  function renderHistory() {
    const tbody = document.getElementById("fin-history-tbody");
    const paidDebts = finData.debts;
    const txRows = finData.transactions;

    if (txRows.length === 0) {
      tbody.innerHTML = `<tr><td colspan="6" class="text-center text-muted py-3">Chưa phát sinh giao dịch thanh toán.</td></tr>`;
      return;
    }

    tbody.innerHTML = txRows.map((t) => {
      const debt = paidDebts.find((d) => d.maCongNo === t.maCongNo);
      const canDownload = t.trangThai === "Đã xác nhận" && debt && (debt.soBienLai || Number(debt.conNo) <= 0);
      return `
        <tr>
          <td><strong>${U.escapeHtml(t.maHocKy)}</strong></td>
          <td><code>${U.escapeHtml(t.maThamChieuQR)}</code></td>
          <td class="text-end fw-semibold">${U.formatVnd(t.soTien)}</td>
          <td style="font-size:12px;">${U.formatDateTimeVn(t.createdAt)}</td>
          <td class="text-center"><span class="badge ${U.statusBadgeClass(t.trangThai)}">${U.escapeHtml(t.trangThai)}</span></td>
          <td class="text-center">
            ${canDownload
              ? `<button class="btn btn-sm btn-outline-danger py-0 px-2" style="font-size:11.5px;" data-open-receipt="${debt.maCongNo}"><i class="bi bi-file-pdf-fill me-1"></i>Tải BM-FIN-01.pdf</button>`
              : '<span class="text-muted" style="font-size:11.5px;">Chưa phát hành</span>'}
          </td>
        </tr>`;
    }).join("");
    bindReceiptButtons();
  }

  function bindReceiptButtons() {
    document.querySelectorAll("[data-open-receipt]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const debt = finData.debts.find((d) => d.maCongNo === Number(btn.dataset.openReceipt));
        if (!debt) return;
        if (!window.STU.CONFIG.USE_MOCK) {
          await API.downloadFile(`/finance/debts/${debt.maCongNo}/receipt-pdf`, `BM-FIN-01_${debt.maHocKy || debt.maCongNo}.pdf`, true);
          return;
        }
        const sv = API.getSession().user;
        document.getElementById("bm-fin-content").innerHTML = `
          <div class="receipt-paper">
            <div class="d-flex justify-content-between align-items-start border-bottom pb-3 mb-3">
              <div>
                <div class="fw-bold" style="color:var(--stu-navy);font-size:14px;">TRƯỜNG ĐẠI HỌC CÔNG NGHỆ SÀI GÒN (STU)</div>
                <div style="font-size:11.5px;color:var(--stu-muted);">Phòng Kế toán – Tài chính • 180 Cao Lỗ, Q.8, TP.HCM</div>
              </div>
              <div class="text-end">
                <div class="fw-bold text-danger" style="font-size:15px;">BIÊN LAI ĐIỆN TỬ</div>
                <div style="font-size:12px;">Số biên lai: <strong>${U.escapeHtml(debt.soBienLai)}</strong></div>
                <div style="font-size:11px;color:var(--stu-muted);">Ngày thu: ${U.formatDateTimeVn(debt.ngayThu)}</div>
              </div>
            </div>
            <div class="row g-2 mb-3" style="font-size:12.5px;">
              <div class="col-6">Họ tên sinh viên: <strong>${U.escapeHtml(sv.hoTen)}</strong></div>
              <div class="col-6">MSSV / Lớp: <strong>${U.escapeHtml(sv.maTaiKhoan)} – ${U.escapeHtml(sv.maLopHC)}</strong></div>
              <div class="col-6">Học kỳ thu: <strong>${U.escapeHtml(debt.maHocKy)}</strong></div>
              <div class="col-6">Mã GD Ngân hàng: <code><strong>${U.escapeHtml(debt.maGDNganHang)}</strong></code></div>
            </div>
            <table class="table table-sm table-bordered mb-3" style="font-size:12.5px;">
              <thead class="table-light"><tr><th>Nội dung khoản thu</th><th class="text-end">Số tiền (VNĐ)</th></tr></thead>
              <tbody>
                <tr><td>Học phí tín chỉ ${U.escapeHtml(debt.maHocKy)}</td><td class="text-end">${U.formatVnd(debt.hocPhiTC)}</td></tr>
                <tr><td>Bảo hiểm y tế (BHYT)</td><td class="text-end">${U.formatVnd(debt.phiBHYT)}</td></tr>
                <tr><td>Bảo hiểm tai nạn tự nguyện (BHTN)</td><td class="text-end">${U.formatVnd(debt.phiBHTN)}</td></tr>
                <tr><td>Giảm trừ / Khấu trừ kỳ trước</td><td class="text-end">- ${U.formatVnd(debt.tienMienGiam + debt.khauTruKyTruoc)}</td></tr>
                <tr class="table-primary fw-bold"><td>TỔNG THỰC THU (Đã thanh toán đủ • Còn nợ: 0 đ)</td><td class="text-end">${U.formatVnd(debt.daThanhToan)}</td></tr>
              </tbody>
            </table>
            <div class="d-flex justify-content-between align-items-center" style="font-size:12px;">
              <div>
                <div>Người lập biên lai: <strong>${U.escapeHtml(debt.nguoiDoiSoat)}</strong></div>
                <div class="text-muted" style="font-size:11px;">Biên lai điện tử hợp lệ được lưu trữ trên hệ thống nhà trường.</div>
              </div>
              <div>${U.buildVietQrSvg(debt.soBienLai, 74)}</div>
            </div>
          </div>`;
        new bootstrap.Modal(document.getElementById("receiptPdfModal")).show();
      });
    });
  }

  const bhytForm = document.getElementById("form-bhyt");
  bhytForm?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const maSoBHXH = document.getElementById("bhyt-code").value.trim();
    const file = document.getElementById("bhyt-file")?.files?.[0];
    if (!file && !window.STU.CONFIG.USE_MOCK) {
      U.showToast("Vui lòng đính kèm ảnh chụp thẻ BHYT (.jpg / .png ≤ 5MB).", "danger");
      return;
    }
    if (file) {
      if (!/\.(jpe?g|png)$/i.test(file.name)) {
        U.showToast("Chỉ chấp nhận ảnh thẻ BHYT định dạng .jpg hoặc .png.", "danger");
        return;
      }
      if (file.size > 5 * 1024 * 1024) {
        U.showToast("Dung lượng ảnh thẻ BHYT vượt quá 5MB.", "danger");
        return;
      }
    }
    const submitBtn = bhytForm.querySelector('button[type="submit"]');
    if (submitBtn) submitBtn.disabled = true;
    try {
      let res;
      if (window.STU.CONFIG.USE_MOCK) {
        res = await API.post("/health-insurance/me", { maSoBHXH });
      } else {
        const fd = new FormData();
        fd.append("maSoBHXH", maSoBHXH);
        if (finData?.debts?.[0]?.maHocKy) fd.append("maHocKy", finData.debts[0].maHocKy);
        fd.append("anhTheBHYT", file);
        res = await API.postForm("/health-insurance/me", fd);
      }
      if (!res.success) { U.showToast(res.message, "danger"); return; }
      U.showToast(res.message, "success");
      bhytForm.reset();
      bootstrap.Modal.getInstance(document.getElementById("bhytModal"))?.hide();
      await loadFinance();
    } finally {
      if (submitBtn) submitBtn.disabled = false;
    }
  });

  await loadFinance();
});
