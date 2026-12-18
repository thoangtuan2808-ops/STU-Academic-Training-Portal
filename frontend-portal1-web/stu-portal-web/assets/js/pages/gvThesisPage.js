document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_GIANGVIEN", "ROLE_CVHT"] });
  if (!user) return;
  window.STU.Layout.renderShell("gv-thesis", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  let theses = [];

  async function loadTheses() {
    const res = await API.get("/theses/supervisions/me");
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    theses = res.data || [];
    renderBatchFilterOptions();
    renderTable();
  }

  function renderBatchFilterOptions() {
    const sel = document.getElementById("th-batch-filter");
    const prev = sel.value || "ALL";
    const batchMap = new Map();
    theses.forEach((t) => {
      if (t.namToChuc == null || t.dotSo == null) return;
      const key = `${t.namToChuc}-${t.dotSo}`;
      if (!batchMap.has(key)) {
        batchMap.set(key, t.dotMoKhoaLuan || t.tenDot || `Đợt ${t.dotSo}/${t.namToChuc}`);
      }
    });
    const sorted = Array.from(batchMap.entries()).sort((a, b) => b[0].localeCompare(a[0]));
    sel.innerHTML = `<option value="ALL">Tất cả các đợt Khóa luận</option>`
      + sorted.map(([k, label]) => `<option value="${U.escapeHtml(k)}">${U.escapeHtml(label)}</option>`).join("");
    sel.value = batchMap.has(prev) ? prev : "ALL";
  }

  function renderTable() {
    const batchFilter = document.getElementById("th-batch-filter").value;
    const list = theses.filter((t) => batchFilter === "ALL" || `${t.namToChuc}-${t.dotSo}` === batchFilter);

    const tbody = document.getElementById("gv-thesis-tbody");
    if (!list.length) {
      tbody.innerHTML = `<tr><td colspan="7" class="text-center text-muted py-4">Không có sinh viên hướng dẫn Khóa luận trong đợt đã chọn.</td></tr>`;
      return;
    }

    tbody.innerHTML = list.map((t) => {
      const locked = t.trangThaiKhoaLuan === "Đã khóa điểm bảo vệ";
      const allowed = t.coChoPhepBaoVe === true;
      const denied = t.coChoPhepBaoVe === false;
      const canEditScore = allowed && !locked;
      const batchLabel = t.dotMoKhoaLuan || t.tenDot || `Đợt ${t.dotSo ?? ""}/${t.namToChuc ?? ""}`;
      const eligBadge = allowed
        ? `<span class="badge bg-success"><i class="bi bi-check-lg me-1"></i>Đồng ý BV (1)</span>`
        : denied
          ? `<span class="badge bg-danger"><i class="bi bi-x-lg me-1"></i>Không ĐY (0 → 0.0/F)</span>`
          : `<span class="badge badge-soft-warn">Chờ GVHD duyệt BV</span>`;

      const tkHtml = (t.diemTongKetKL != null && t.diemHe4 != null)
        ? `<div class="fw-bold ${Number(t.diemHe4) >= 1 ? "text-success" : "text-danger"} fs-6">${Number(t.diemTongKetKL).toFixed(1)}</div><span class="badge ${Number(t.diemHe4) >= 1 ? "badge-soft-green" : "bg-danger"}">${U.escapeHtml(t.diemChu || "")} (${Number(t.diemHe4).toFixed(1)})</span>`
        : `<span class="text-muted">—</span>`;
      const hdVal = t.diemHD ?? t.diemHoiDong ?? "";

      return `
        <tr ${denied ? 'style="background:#FEF2F2;"' : allowed ? 'style="background:#F0FDF4;"' : ""}>
          <td>
            <strong style="color:var(--stu-navy);">${U.escapeHtml(t.maSV)}</strong>
            <div class="fw-semibold">${U.escapeHtml(t.hoTenSV)}</div>
            <div style="font-size:11px;color:var(--stu-muted);">${U.escapeHtml(t.maLopHC || "")} • ${U.escapeHtml(batchLabel)}</div>
          </td>
          <td>
            <div class="fw-bold" style="font-size:12.5px;">${U.escapeHtml(t.tenDeTai)}</div>
            <div style="font-size:11px;color:var(--stu-muted);">PB: ${U.escapeHtml(t.gvPhanBien || "—")} • ${U.escapeHtml(t.hoiDong || "—")}</div>
            <div style="font-size:11px;color:var(--stu-navy);margin-top:2px;"><em>Nhận xét: ${U.escapeHtml(t.nhanXetTienDo || "Chưa có")}</em></div>
          </td>
          <td class="text-center">
            ${eligBadge}
            <div class="mt-1">
              ${locked
                ? `<span class="badge badge-soft-green"><i class="bi bi-lock-fill me-1"></i>Đã khóa sổ</span>`
                : `<button class="btn btn-sm btn-outline-primary py-0 px-2" style="font-size:11px;" data-open-elig="${t.id}">Xác nhận bảo vệ</button>`}
            </div>
          </td>
          <td class="text-center">
            <input type="number" step="0.1" min="0" max="10" class="form-control form-control-sm text-center fw-bold mx-auto th-gvhd" style="width:66px;" data-id="${t.id}" value="${t.diemGVHD ?? ""}" ${!canEditScore ? "disabled" : ""}>
          </td>
          <td class="text-center">
            <input type="number" step="0.1" min="0" max="10" class="form-control form-control-sm text-center fw-bold mx-auto th-gvpb" style="width:66px;" data-id="${t.id}" value="${t.diemGVPB ?? ""}" ${!canEditScore ? "disabled" : ""}>
          </td>
          <td class="text-center">
            <input type="number" step="0.1" min="0" max="10" class="form-control form-control-sm text-center fw-bold mx-auto th-hd" style="width:66px;" data-id="${t.id}" value="${hdVal}" ${!canEditScore ? "disabled" : ""}>
          </td>
          <td class="text-center">
            ${tkHtml}
            <div class="mt-1">
              ${locked
                ? `<span class="text-muted small"><i class="bi bi-lock-fill"></i> Đã khóa</span>`
                : `<button class="btn btn-sm ${allowed ? "btn-stu-blue" : "btn-outline-secondary"} py-0 px-2" style="font-size:11px;" data-save-grade="${t.id}">Lưu 3 điểm</button>`}
            </div>
          </td>
        </tr>`;
    }).join("");

    // Bind Eligibility modal
    tbody.querySelectorAll("[data-open-elig]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const rec = theses.find((x) => x.id === Number(btn.dataset.openElig));
        if (!rec) return;
        document.getElementById("el-id").value = rec.id;
        document.getElementById("el-sv-info").textContent = `${rec.maSV} – ${rec.hoTenSV} • ${rec.tenDeTai}`;
        document.getElementById("el-note").value = rec.nhanXetTienDo || "";
        document.getElementById("el-allow").checked = rec.coChoPhepBaoVe !== false;
        document.getElementById("el-deny").checked = rec.coChoPhepBaoVe === false;
        new bootstrap.Modal(document.getElementById("eligModal")).show();
      });
    });

    // Bind Save 3 Grades
    tbody.querySelectorAll("[data-save-grade]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const id = Number(btn.dataset.saveGrade);
        const raw1 = (document.querySelector(`.th-gvhd[data-id="${id}"]`).value ?? "").trim();
        const raw2 = (document.querySelector(`.th-gvpb[data-id="${id}"]`).value ?? "").trim();
        const raw3 = (document.querySelector(`.th-hd[data-id="${id}"]`).value ?? "").trim();
        const diemGVHD = raw1 === "" ? null : Number(raw1);
        const diemGVPB = raw2 === "" ? null : Number(raw2);
        const diemHoiDong = raw3 === "" ? null : Number(raw3);
        const res = await API.request("PUT", `/theses/registrations/${id}/grades`, { diemGVHD, diemGVPB, diemHD: diemHoiDong, diemHoiDong });
        if (!res.success) { U.showToast(res.message, "danger", "Thông báo"); return; }
        U.showToast(res.message, "success", "Đã lưu điểm");
        await loadTheses();
      });
    });
  }

  document.getElementById("form-elig").addEventListener("submit", async (e) => {
    e.preventDefault();
    const id = Number(document.getElementById("el-id").value);
    const coChoPhepBaoVe = document.getElementById("el-allow").checked;
    const nhanXetTienDo = document.getElementById("el-note").value;
    const res = await API.patch(`/theses/registrations/${id}/defense-eligibility`, { coChoPhepBaoVe, nhanXetTienDo });
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    U.showToast(res.message, coChoPhepBaoVe ? "success" : "warn", "Đã cập nhật");
    bootstrap.Modal.getInstance(document.getElementById("eligModal"))?.hide();
    await loadTheses();
  });

  document.getElementById("th-batch-filter").addEventListener("change", renderTable);
  await loadTheses();
});
