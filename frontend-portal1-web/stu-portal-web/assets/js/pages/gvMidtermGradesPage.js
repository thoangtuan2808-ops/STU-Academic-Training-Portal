document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_GIANGVIEN", "ROLE_CVHT"] });
  if (!user) return;
  window.STU.Layout.renderShell("gv-midterm-grades", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  let classes = [];
  let currentClass = null;

  async function loadAll(keepLHP = null) {
    const res = await API.get("/lecturer/classes");
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    classes = res.data || [];
    const sel = document.getElementById("qt-lhp-select");
    const urlLhp = new URLSearchParams(window.location.search).get("lhp");
    const target = keepLHP || urlLhp || classes[0]?.maLHP;

    sel.innerHTML = classes.map((c) => `<option value="${c.maLHP}">${c.maLHP} – ${c.tenMonHoc} (${c.coKhoaDiemQTGK ? "Đã khóa QT/GK" : "Đang nhập"})</option>`).join("");
    if (target && classes.some((c) => c.maLHP === target)) sel.value = target;
    selectClass(sel.value);
    await loadMyUnlockRequests();
  }

  function selectClass(maLHP) {
    currentClass = classes.find((c) => c.maLHP === maLHP);
    if (!currentClass) return;
    const locked = !!currentClass.coKhoaDiemQTGK;

    document.getElementById("qt-weights").textContent = `Tỷ trọng Đề cương (=100%): QT ${currentClass.tyTrongQT}% • GK ${currentClass.tyTrongGK}% • CK ${currentClass.tyTrongCK}%`;
    const badge = document.getElementById("qt-lock-badge");
    badge.className = `badge ${locked ? "badge-soft-warn" : "badge-soft-green"} py-2 px-3`;
    badge.innerHTML = locked ? '<i class="bi bi-lock-fill me-1"></i>Đã khóa điểm QT/GK (Công bố trên cổng SV)' : '<i class="bi bi-pencil-fill me-1"></i>Đang mở nhập điểm QT/GK';

    document.getElementById("btn-qt-save").disabled = locked;
    document.getElementById("btn-qt-lock").disabled = locked;

    const tbody = document.getElementById("qt-tbody");
    tbody.innerHTML = currentClass.roster.map((r, idx) => `
      <tr>
        <td class="text-center fw-bold">${idx + 1}</td>
        <td><strong style="color:var(--stu-navy);">${U.escapeHtml(r.maSV)}</strong></td>
        <td class="fw-semibold">${U.escapeHtml(r.hoTen)}</td>
        <td>${U.escapeHtml(r.maLopHC)}</td>
        <td class="text-center">
          <input type="number" step="0.1" min="0" max="10" class="form-control form-control-sm text-center fw-bold mx-auto qt-input"
                 style="width:88px;" data-field="diemQT" data-madk="${r.maDK_KQHT}" value="${r.diemQT ?? ""}" ${locked ? "disabled" : ""}>
        </td>
        <td class="text-center">
          <input type="number" step="0.1" min="0" max="10" class="form-control form-control-sm text-center fw-bold mx-auto qt-input"
                 style="width:88px;" data-field="diemGK" data-madk="${r.maDK_KQHT}" value="${r.diemGK ?? ""}" ${locked ? "disabled" : ""}>
        </td>
        <td class="text-center">
          ${locked
            ? `<button class="btn btn-sm btn-outline-warning py-0 px-2" style="font-size:11.5px;color:#92400E;" data-unlock-row="${r.maDK_KQHT}"><i class="bi bi-unlock me-1"></i>Đề nghị sửa điểm</button>`
            : '<span class="badge badge-soft-slate">Có thể sửa</span>'}
        </td>
      </tr>`).join("");

    tbody.querySelectorAll("[data-unlock-row]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const row = currentClass.roster.find((r) => r.maDK_KQHT === Number(btn.dataset.unlockRow));
        if (!row) return;
        document.getElementById("ul-madk").value = row.maDK_KQHT;
        document.getElementById("ul-masv").value = row.maSV;
        document.getElementById("ul-sv-label").textContent = `${row.maSV} – ${row.hoTen} • Lớp ${currentClass.maLHP} (QT: ${row.diemQT}, GK: ${row.diemGK})`;
        document.getElementById("ul-old-val").value = row.diemGK;
        document.getElementById("ul-type").value = "GK";
        document.getElementById("ul-new-val").value = "";
        document.getElementById("ul-reason").value = "";
        new bootstrap.Modal(document.getElementById("unlockModal")).show();
      });
    });
  }

  function collectGrades() {
    const map = {};
    document.querySelectorAll(".qt-input").forEach((inp) => {
      const id = Number(inp.dataset.madk);
      if (!map[id]) map[id] = { maDK_KQHT: id };
      const raw = (inp.value ?? "").trim();
      map[id][inp.dataset.field] = raw === "" ? null : Number(raw);
    });
    return Object.values(map);
  }

  async function loadMyUnlockRequests() {
    const res = await API.get("/grade-appeals/unlock-requests/me");
    const tbody = document.getElementById("ul-history-tbody");
    const list = res.data || [];
    if (!list.length) {
      tbody.innerHTML = `<tr><td colspan="6" class="text-center text-muted py-3">Chưa có tờ trình xin mở khóa sửa điểm nào.</td></tr>`;
      return;
    }
    tbody.innerHTML = list.map((u) => {
      const filesArr = u.minhChungFiles || u.files || [];
      return `
        <tr>
          <td><strong>#${u.maToTrinh}</strong></td>
          <td><strong>${U.escapeHtml(u.maSV || u.doiTuong || "")}</strong>${u.maLHP ? ` • ${U.escapeHtml(u.maLHP)}` : ""}</td>
          <td class="text-center"><span class="badge badge-soft-blue">${U.escapeHtml(u.loaiDiemSua || "ĐIỂM")}</span>: ${U.escapeHtml(u.diemCu ?? u.chiTietCu ?? "—")} → <strong class="text-primary">${U.escapeHtml(u.diemDeXuat ?? u.chiTietDeXuat ?? "—")}</strong></td>
          <td style="font-size:12px;">${U.escapeHtml(u.lyDo || u.lyDoSuaDiem || "")}</td>
          <td style="font-size:11.5px;"><i class="bi bi-paperclip me-1"></i>${filesArr.length} tệp minh chứng</td>
          <td class="text-center"><span class="badge badge-soft-warn">${U.escapeHtml(u.trangThai || "")}</span></td>
        </tr>`;
    }).join("");
  }

  document.getElementById("qt-lhp-select").addEventListener("change", (e) => selectClass(e.target.value));

  document.getElementById("btn-qt-save").addEventListener("click", async () => {
    const res = await API.put(`/course-sections/${currentClass.maLHP}/grades/midterm`, { grades: collectGrades() });
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    U.showToast(res.message, "success", "Đã lưu tạm");
    await loadAll(currentClass.maLHP);
  });

  document.getElementById("btn-qt-lock").addEventListener("click", async () => {
    if (!confirm(`Xác nhận KHÓA ĐIỂM QUÁ TRÌNH & GIỮA KỲ lớp ${currentClass.maLHP}? Điểm sẽ hiển thị ngay cho sinh viên và khóa sửa trực tiếp.`)) return;
    const saveRes = await API.put(`/course-sections/${currentClass.maLHP}/grades/midterm`, { grades: collectGrades() });
    if (!saveRes.success) { U.showToast(saveRes.message, "danger", saveRes.code); return; }
    const res = await API.post(`/course-sections/${currentClass.maLHP}/grades/midterm/lock`);
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    U.showToast(res.message, "success", "Đã khóa điểm");
    await loadAll(currentClass.maLHP);
  });

  document.getElementById("ul-type").addEventListener("change", (e) => {
    const row = currentClass?.roster.find((r) => r.maDK_KQHT === Number(document.getElementById("ul-madk").value));
    if (row) document.getElementById("ul-old-val").value = e.target.value === "QT" ? row.diemQT : row.diemGK;
  });

  const unlockForm = document.getElementById("form-unlock-request");
  unlockForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const filesInput = document.getElementById("ul-files");
    const selectedFiles = filesInput.files ? Array.from(filesInput.files) : [];
    if (selectedFiles.length > 5) {
      U.showToast("Chỉ được đính kèm tối đa 05 tệp minh chứng (≤ 5MB/tệp).", "danger");
      return;
    }
    for (const f of selectedFiles) {
      if (!/\.(jpe?g|png|pdf)$/i.test(f.name)) {
        U.showToast(`Tệp "${f.name}" không đúng định dạng .jpg / .png / .pdf.`, "danger");
        return;
      }
      if (f.size > 5 * 1024 * 1024) {
        U.showToast(`Tệp "${f.name}" vượt quá giới hạn 5MB.`, "danger");
        return;
      }
    }

    const submitBtn = unlockForm.querySelector('button[type="submit"]');
    if (submitBtn) submitBtn.disabled = true;
    try {
      let res;
      if (window.STU.CONFIG.USE_MOCK) {
        res = await API.post("/grade-appeals/unlock-requests", {
          maDK_KQHT: Number(document.getElementById("ul-madk").value),
          maLHP: currentClass.maLHP,
          maSV: document.getElementById("ul-masv").value,
          loaiDiemSua: document.getElementById("ul-type").value,
          diemCu: Number(document.getElementById("ul-old-val").value),
          diemDeXuat: Number(document.getElementById("ul-new-val").value),
          lyDoSuaDiem: document.getElementById("ul-reason").value,
          files: selectedFiles.length ? selectedFiles.map((f) => f.name) : ["minhchung_baithi_1.jpg"]
        });
      } else {
        const fd = new FormData();
        fd.append("maDK_KQHT", document.getElementById("ul-madk").value);
        fd.append("maLHP", currentClass.maLHP);
        fd.append("maSV", document.getElementById("ul-masv").value);
        fd.append("loaiDiemSua", document.getElementById("ul-type").value);
        fd.append("diemDeXuat", document.getElementById("ul-new-val").value);
        fd.append("lyDoSuaDiem", document.getElementById("ul-reason").value.trim());
        selectedFiles.forEach((f) => fd.append("files", f));
        res = await API.postForm("/grade-appeals/unlock-requests", fd);
      }
      if (!res.success) { U.showToast(res.message, "danger"); return; }
      U.showToast(res.message, "success", "Đã gửi tờ trình");
      unlockForm.reset();
      bootstrap.Modal.getInstance(document.getElementById("unlockModal"))?.hide();
      await loadMyUnlockRequests();
    } finally {
      if (submitBtn) submitBtn.disabled = false;
    }
  });

  await loadAll();
});
