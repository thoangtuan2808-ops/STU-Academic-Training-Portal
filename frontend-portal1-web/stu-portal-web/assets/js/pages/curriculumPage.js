document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_SINHVIEN"] });
  if (!user) return;
  window.STU.Layout.renderShell("curriculum", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;

  const res = await API.get("/students/me/curriculum");
  if (!res.success) {
    U.showToast(res.message, "danger");
    return;
  }
  const ctk = res.data;
  const tcChuan = Number(ctk.tongTinChiChuan || 135);
  const tcTichLuy = Number(ctk.tinChiTichLuy || 0);

  document.getElementById("ctk-code").textContent = `${ctk.maCTK} (${ctk.phienBan || "v1"} • Khóa ${ctk.nienKhoaApDung || ""})`;
  const pct = Math.min(100, Math.round((tcTichLuy / Math.max(1, tcChuan)) * 100));
  document.getElementById("ctk-progress-text").textContent = `${tcTichLuy} / ${tcChuan} TC (${pct}%)`;
  document.getElementById("ctk-progress-bar").style.width = `${pct}%`;

  // Render graduation thresholds
  document.getElementById("ctk-thresholds").innerHTML = `
    <div class="col-6 col-md"><div class="readonly-field-box text-center"><div class="readonly-field-label">Tỷ lệ TC Tiền TN</div><div class="readonly-field-val text-primary">≥ ${ctk.tyLeTinChiTienTN ?? 80}% (${Math.ceil(tcChuan * (ctk.tyLeTinChiTienTN ?? 80) / 100)} TC)</div></div></div>
    <div class="col-6 col-md"><div class="readonly-field-box text-center"><div class="readonly-field-label">TC nợ tối đa Tiền TN</div><div class="readonly-field-val text-primary">≤ ${ctk.soTinChiNoToiDaTienTN ?? 8} TC</div></div></div>
    <div class="col-6 col-md"><div class="readonly-field-box text-center"><div class="readonly-field-label">CPA Tiền TN</div><div class="readonly-field-val text-primary">≥ ${Number(ctk.cpaToiThieuTienTN ?? 2.0).toFixed(2)}</div></div></div>
    <div class="col-6 col-md"><div class="readonly-field-box text-center" style="background:#F0FDFA;border-color:#99F6E4;"><div class="readonly-field-label">CPA Tốt nghiệp</div><div class="readonly-field-val" style="color:var(--stu-teal);">≥ ${Number(ctk.cpaToiThieuTN ?? 2.0).toFixed(2)}</div></div></div>
    <div class="col-12 col-md"><div class="readonly-field-box text-center" style="background:#F0FDFA;border-color:#99F6E4;"><div class="readonly-field-label">Ngày CTXH tối thiểu</div><div class="readonly-field-val" style="color:var(--stu-teal);">≥ ${Number(ctk.soNgayCTXHToiThieu ?? 10.0).toFixed(1)} ngày</div></div></div>`;

  function renderTable() {
    const statusFilter = document.getElementById("ctk-filter-status").value;
    const kw = (document.getElementById("ctk-search").value || "").trim().toLowerCase();
    const list = (ctk.courses || []).filter((c) => {
      if (statusFilter !== "ALL" && c.trangThaiSV !== statusFilter) return false;
      if (kw && !(c.maMonHoc || "").toLowerCase().includes(kw) && !(c.tenMonHoc || "").toLowerCase().includes(kw)) return false;
      return true;
    });

    const tbody = document.getElementById("ctk-tbody");
    tbody.innerHTML = list.map((c) => {
      const syllabusFile = c.fileDeCuongPDF || c.fileDeCuong || "";
      const stBadge = c.trangThaiSV === "Đã đạt"
        ? `<span class="badge badge-soft-green"><i class="bi bi-check-circle-fill me-1"></i>Đã đạt (${U.escapeHtml(c.diemChu || "")} • ${c.diemTK ?? ""})</span>`
        : (c.trangThaiSV || "").startsWith("Chưa đạt")
          ? `<span class="badge badge-soft-danger">${U.escapeHtml(c.trangThaiSV)}</span>`
          : c.trangThaiSV === "Đang đăng ký" || c.trangThaiSV === "Đang thực hiện"
            ? `<span class="badge badge-soft-warn">${U.escapeHtml(c.trangThaiSV)}</span>`
            : `<span class="badge badge-soft-slate">Chưa học</span>`;
      return `
        <tr>
          <td class="text-center fw-semibold">HK ${c.hocKyDuKien}</td>
          <td><strong style="color:var(--stu-navy);">${U.escapeHtml(c.maMonHoc)}</strong></td>
          <td>
            <div class="fw-semibold">${U.escapeHtml(c.tenMonHoc)}</div>
            <div style="font-size:11px;color:var(--stu-muted);">Tỷ trọng QT–GK–CK: ${U.escapeHtml(c.tyTrong || c.tyTrongQT_GK_CK || "20-30-50")} (=100%)</div>
          </td>
          <td class="text-center fw-bold">${c.soTinChi}</td>
          <td class="text-center"><span class="badge ${c.loaiHocPhan === "Bắt buộc" ? "badge-soft-blue" : "badge-soft-slate"}">${U.escapeHtml(c.loaiHocPhan)}</span></td>
          <td class="text-center">
            ${c.coTienQuyetKL ? '<span class="badge badge-soft-teal" title="Tiên quyết Khóa luận">TQ Khóa luận</span>' : ""}
            ${c.coMonThayTheTN ? '<span class="badge badge-soft-warn" title="Môn thay thế TN">Thay thế TN</span>' : ""}
            ${!c.coTienQuyetKL && !c.coMonThayTheTN ? '<span class="text-muted">—</span>' : ""}
          </td>
          <td class="text-center">${stBadge}</td>
          <td class="text-center">
            ${syllabusFile
              ? `<button class="btn btn-sm btn-outline-danger py-0 px-2" style="font-size:11px;" data-syllabus="${U.escapeHtml(syllabusFile)}" data-course="${U.escapeHtml(c.tenMonHoc)}"><i class="bi bi-file-pdf me-1"></i>Đề cương</button>`
              : '<span class="text-muted" style="font-size:11px;">Chưa có PDF</span>'}
          </td>
        </tr>`;
    }).join("");

    tbody.querySelectorAll("[data-syllabus]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const guid = btn.dataset.syllabus;
        if (!window.STU.CONFIG.USE_MOCK && guid) {
          await API.downloadFile(`/files/${encodeURIComponent(guid)}`, guid, true);
          return;
        }
        U.showToast(`Đang mở tệp Đề cương học phần ${guid} (${btn.dataset.course}) bằng Built-in PDF Viewer.`, "info", "Đề cương học phần");
      });
    });
  }

  document.getElementById("ctk-filter-status").addEventListener("change", renderTable);
  document.getElementById("ctk-search").addEventListener("input", renderTable);
  renderTable();
});
