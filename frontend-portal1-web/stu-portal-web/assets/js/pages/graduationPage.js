document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_SINHVIEN"] });
  if (!user) return;
  window.STU.Layout.renderShell("graduation", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  let gradData = null;

  async function loadGraduation() {
    const res = await API.get("/students/me/graduation-progress");
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    gradData = res.data;
    renderProgress();
    renderTheses();
    renderCertModalOptions();
  }

  function renderProgress() {
    const d = gradData;
    const sv = d.student || {};
    const ctk = d.ctk || {};

    document.getElementById("grad-ctk-banner").innerHTML = `
      <div>
        <div class="fw-bold" style="color:var(--stu-navy);font-size:15px;">Phiên bản áp dụng: ${U.escapeHtml(ctk.maCTK || "")} (Niên khóa ${U.escapeHtml(ctk.nienKhoaApDung || "")})</div>
        <div style="font-size:12.5px;color:var(--stu-muted);">Đợt xét tốt nghiệp chạy độc lập với Học kỳ. Toàn bộ 4 điều kiện được đối chiếu động theo phiên bản CTK &amp; Danh mục chứng chỉ của khóa bạn.</div>
      </div>
      <div class="text-end">
        <span class="badge ${(d.ketLuanTamThoi || "").startsWith("Đủ") ? "bg-success" : "bg-danger"} py-2 px-3 fs-6">${U.escapeHtml(d.ketLuanTamThoi || "")}</span>
        <div style="font-size:11px;color:var(--stu-muted);margin-top:3px;">Cờ Đạt tiền tốt nghiệp: <strong>${sv.coDatTienTN ? "Đã đạt" : "Chưa đạt"}</strong></div>
      </div>`;

    const dk1Pct = Math.min(100, Math.round((Number(d.dk1_TinChi?.hienTai || 0) / Math.max(1, Number(d.dk1_TinChi?.yeuCau || 1))) * 100));
    const dk3Pct = Math.min(100, Math.round((Number(d.dk3_CTXH?.hienTai || 0) / Math.max(1, Number(d.dk3_CTXH?.yeuCau || 1))) * 100));
    const certs = d.dk4_ChungChi?.chiTiet || [];
    const certPassed = certs.filter((c) => c.dat).length;
    const certTotal = Math.max(1, certs.length);
    const dk4Pct = Math.round((certPassed / certTotal) * 100);

    document.getElementById("grad-4dk-grid").innerHTML = `
      <div class="col-md-6">
        <div class="stu-card p-3 h-100" style="border-left:5px solid ${d.dk1_TinChi?.dat ? "#16A34A" : "#DC2626"};">
          <div class="d-flex justify-content-between align-items-center mb-2">
            <strong>ĐK 1: Tín chỉ tích lũy (100% CTK)</strong>
            <span class="badge ${d.dk1_TinChi?.dat ? "badge-soft-green" : "badge-soft-danger"}">${d.dk1_TinChi?.hienTai ?? 0} / ${d.dk1_TinChi?.yeuCau ?? 0} TC</span>
          </div>
          <div class="progress mb-2" style="height:10px;"><div class="progress-bar ${d.dk1_TinChi?.dat ? "bg-success" : "bg-danger"}" style="width:${dk1Pct}%;"></div></div>
          <div style="font-size:12px;color:var(--stu-muted);">Đối chiếu theo tổng tín chỉ chuẩn của khóa ${U.escapeHtml(ctk.nienKhoaApDung || "")}.</div>
        </div>
      </div>

      <div class="col-md-6">
        <div class="stu-card p-3 h-100" style="border-left:5px solid ${d.dk2_MonVaCPA?.dat ? "#16A34A" : "#DC2626"};">
          <div class="d-flex justify-content-between align-items-center mb-2">
            <strong>ĐK 2: Môn Bắt buộc (gồm KL) &amp; CPA</strong>
            <span class="badge ${d.dk2_MonVaCPA?.dat ? "badge-soft-green" : "badge-soft-danger"}">CPA ${Number(d.dk2_MonVaCPA?.cpaToanKhoa ?? 0).toFixed(2)} / ≥ ${Number(d.dk2_MonVaCPA?.yeuCauCPA ?? 2.0).toFixed(2)}</span>
          </div>
          <div class="progress mb-2" style="height:10px;"><div class="progress-bar ${d.dk2_MonVaCPA?.dat ? "bg-success" : "bg-danger"}" style="width:${d.dk2_MonVaCPA?.dat ? 100 : 60}%;"></div></div>
          <div style="font-size:12px;color:var(--stu-muted);">Số môn bắt buộc / Khóa luận chưa hoàn thành: <strong>${d.dk2_MonVaCPA?.soMonBatBuocNo ?? 0}</strong> (Ngưỡng CPA khóa ${U.escapeHtml(ctk.nienKhoaApDung || "")}: ≥ ${Number(d.dk2_MonVaCPA?.yeuCauCPA ?? 2.0).toFixed(2)}).</div>
        </div>
      </div>

      <div class="col-md-6">
        <div class="stu-card p-3 h-100" style="border-left:5px solid ${d.dk3_CTXH?.dat ? "#16A34A" : "#DC2626"};">
          <div class="d-flex justify-content-between align-items-center mb-2">
            <strong>ĐK 3: Quỹ ngày Công tác xã hội</strong>
            <span class="badge ${d.dk3_CTXH?.dat ? "badge-soft-green" : "badge-soft-danger"}">${Number(d.dk3_CTXH?.hienTai ?? 0).toFixed(1)} / ≥ ${Number(d.dk3_CTXH?.yeuCau ?? 10.0).toFixed(1)} ngày</span>
          </div>
          <div class="progress mb-2" style="height:10px;"><div class="progress-bar ${d.dk3_CTXH?.dat ? "bg-success" : "bg-danger"}" style="width:${dk3Pct}%;"></div></div>
          <div style="font-size:12px;color:var(--stu-muted);">Tích lũy cộng dồn toàn khóa theo quy định của chương trình đào tạo.</div>
        </div>
      </div>

      <div class="col-md-6">
        <div class="stu-card p-3 h-100" style="border-left:5px solid ${d.dk4_ChungChi?.dat ? "#16A34A" : "#DC2626"};">
          <div class="d-flex justify-content-between align-items-center mb-2">
            <strong>ĐK 4: Chứng chỉ chuẩn đầu ra (${U.escapeHtml(ctk.nienKhoaApDung || "")})</strong>
            <span class="badge ${d.dk4_ChungChi?.dat ? "badge-soft-green" : "badge-soft-danger"}">${certPassed} / ${certTotal} Đạt</span>
          </div>
          <div class="progress mb-2" style="height:10px;"><div class="progress-bar ${d.dk4_ChungChi?.dat ? "bg-success" : "bg-danger"}" style="width:${dk4Pct}%;"></div></div>
          <div class="d-flex flex-column gap-1 mt-2" style="font-size:12px;">
            ${certs.map((c) => `
              <div class="d-flex justify-content-between align-items-center">
                <span>${c.dat ? '<i class="bi bi-check-circle-fill text-success me-1"></i>' : '<i class="bi bi-x-circle-fill text-danger me-1"></i>'}${U.escapeHtml(c.tenChungChi)}</span>
                <span class="badge ${U.statusBadgeClass(c.trangThai)}">${U.escapeHtml(c.trangThai)}</span>
              </div>`).join("")}
          </div>
        </div>
      </div>`;

    const reasonEl = document.getElementById("grad-reasons");
    if (d.lyDoChuaDat) {
      reasonEl.classList.remove("d-none");
      reasonEl.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-1"></i><strong>Các điều kiện cần hoàn thiện:</strong> ${U.escapeHtml(d.lyDoChuaDat)}`;
    } else {
      reasonEl.classList.add("d-none");
    }
  }

  function renderTheses() {
    const tbody = document.getElementById("thesis-tbody");
    if (!gradData.theses || gradData.theses.length === 0) {
      tbody.innerHTML = `<tr><td colspan="6" class="text-center text-muted py-3">Chưa có lịch sử đăng ký Khóa luận Tốt nghiệp (02 đợt cố định hằng năm: Tháng 5 &amp; Tháng 11).</td></tr>`;
      return;
    }
    tbody.innerHTML = gradData.theses.map((t) => {
      const dHd = t.diemHD ?? t.diemHoiDong ?? "—";
      const tkCell = t.diemTongKetKL != null
        ? `<strong class="text-success fs-6">${Number(t.diemTongKetKL).toFixed(1)}</strong> <span class="badge badge-soft-green">${U.escapeHtml(t.diemChu || "")} (${Number(t.diemHe4 ?? 0).toFixed(1)})</span>`
        : `<span class="text-muted">—</span>`;
      const bvBadge = t.coChoPhepBaoVe === true
        ? `<span class="badge badge-soft-green">Đồng ý bảo vệ</span>`
        : t.coChoPhepBaoVe === false
          ? `<span class="badge badge-soft-danger">Không được BV</span>`
          : `<span class="badge badge-soft-warn">Chờ duyệt BV</span>`;
      return `
        <tr>
          <td><strong style="color:var(--stu-navy);">${U.escapeHtml(t.dotMoKhoaLuan || t.tenDot || "")}</strong><div style="font-size:11px;color:var(--stu-muted);">Năm ${t.namToChuc ?? ""} • Đợt ${t.dotSo ?? ""}</div></td>
          <td><div class="fw-semibold">${U.escapeHtml(t.tenDeTai)}</div><div style="font-size:11px;color:var(--stu-muted);">HD: ${U.escapeHtml(t.gvHuongDan || "")} • PB: ${U.escapeHtml(t.gvPhanBien || "")} • ${U.escapeHtml(t.hoiDong || "")}</div></td>
          <td class="text-center">${bvBadge}</td>
          <td class="text-center" style="font-size:12px;">${t.diemGVHD ?? "—"} / ${t.diemGVPB ?? "—"} / ${dHd}</td>
          <td class="text-center">${tkCell}</td>
          <td class="text-center"><span class="badge badge-soft-teal">${U.escapeHtml(t.trangThaiKhoaLuan || "")}</span></td>
        </tr>`;
    }).join("");
  }

  function renderCertModalOptions() {
    const sel = document.getElementById("cert-type-select");
    const intl = (gradData.dk4_ChungChi?.chiTiet || []).filter((c) => c.loaiCapPhat === "Quốc tế");
    sel.innerHTML = intl.map((c) => `<option value="${U.escapeHtml(c.maLoaiCC)}">${U.escapeHtml(c.tenChungChi)}</option>`).join("");
  }

  const certForm = document.getElementById("form-submit-cert");
  certForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const sel = document.getElementById("cert-type-select");
    const maLoaiCC = sel.value;
    const tenChungChi = sel.options[sel.selectedIndex]?.text || maLoaiCC;
    const soHieu = document.getElementById("cert-sohieu").value.trim();
    const ngayCap = document.getElementById("cert-ngaycap").value;
    const ketQua = document.getElementById("cert-ketqua").value.trim();
    const file = document.getElementById("cert-file").files?.[0];

    if (!file && !window.STU.CONFIG.USE_MOCK) {
      U.showToast("Vui lòng đính kèm tệp bản scan chứng chỉ (.jpg / .png / .pdf ≤ 5MB).", "danger");
      return;
    }
    if (file) {
      if (!/\.(jpe?g|png|pdf)$/i.test(file.name)) {
        U.showToast("Chỉ chấp nhận tệp định dạng .jpg, .png hoặc .pdf.", "danger");
        return;
      }
      if (file.size > 5 * 1024 * 1024) {
        U.showToast("Dung lượng tệp chứng chỉ vượt quá 5MB.", "danger");
        return;
      }
    }

    const submitBtn = certForm.querySelector('button[type="submit"]');
    if (submitBtn) submitBtn.disabled = true;
    try {
      let res;
      if (window.STU.CONFIG.USE_MOCK) {
        res = await API.post("/certificates/me", { maLoaiCC, tenChungChi, soHieu, ngayCap, ketQua, fileName: file?.name || "chungchi_scan.pdf" });
      } else {
        const fd = new FormData();
        fd.append("maLoaiCC", maLoaiCC);
        fd.append("soHieuChungChi", soHieu);
        fd.append("ngayCap", ngayCap);
        fd.append("ketQuaDiemSo", ketQua);
        fd.append("fileScan", file);
        res = await API.postForm("/certificates/me", fd);
      }
      if (!res.success) { U.showToast(res.message, "danger"); return; }
      U.showToast(res.message, "success", "Đã nộp minh chứng");
      certForm.reset();
      bootstrap.Modal.getInstance(document.getElementById("certModal"))?.hide();
      await loadGraduation();
    } finally {
      if (submitBtn) submitBtn.disabled = false;
    }
  });

  await loadGraduation();
});
