document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_SINHVIEN"] });
  if (!user) return;
  window.STU.Layout.renderShell("grades", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  let data = null;

  async function loadGrades() {
    const res = await API.get("/students/me/transcript");
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    data = res.data || { student: {}, rows: [] };
    data.rows = data.rows || [];

    // Populate semester dropdown
    const sems = [...new Set(data.rows.map((r) => r.maHocKy))].reverse();
    const sel = document.getElementById("grades-sem-filter");
    const curVal = sel.value || "ALL";
    sel.innerHTML = `<option value="ALL">Tất cả học kỳ (${sems.length} kỳ)</option>` + sems.map((s) => `<option value="${U.escapeHtml(s)}">${U.escapeHtml(s)}</option>`).join("");
    sel.value = curVal;

    renderSummary();
    renderTable();
  }

  function renderSummary() {
    document.getElementById("gr-cpa").textContent = Number(data.student?.cpaToanKhoa ?? 0).toFixed(2);
    document.getElementById("gr-tc").textContent = data.student?.tinChiTichLuy ?? 0;
    const appealsCnt = data.rows.filter((r) => r.appeal).length;
    document.getElementById("gr-appeals").textContent = appealsCnt;
  }

  function renderTable() {
    const sem = document.getElementById("grades-sem-filter").value;
    const rows = data.rows.filter((r) => sem === "ALL" || r.maHocKy === sem);

    // Tính GPA chỉ trên các học phần đã công bố điểm tổng kết (coKhoaDiem = true), ưu tiên GPA chuẩn từ BE
    const semSummary = sem !== "ALL" ? (data.semesters || []).find((s) => s.maHocKy === sem) : null;
    let gpa;
    if (semSummary && semSummary.gpaHocKy != null) {
      gpa = Number(semSummary.gpaHocKy).toFixed(2);
    } else {
      const finalizedRows = rows.filter((r) => r.coKhoaDiem && r.diemHe4 != null);
      const totalTc = finalizedRows.reduce((s, r) => s + Number(r.soTinChi || 0), 0);
      const weighted = finalizedRows.reduce((s, r) => s + Number(r.diemHe4) * Number(r.soTinChi || 0), 0);
      gpa = totalTc > 0 ? (weighted / totalTc).toFixed(2) : "0.00";
    }
    document.getElementById("gr-gpa-term").textContent = gpa;

    const fmt = (v) => (v == null || Number.isNaN(Number(v))) ? "—" : Number(v).toFixed(1);

    const tbody = document.getElementById("grades-tbody");
    tbody.innerHTML = rows.map((r) => {
      const isPublished = Boolean(r.coKhoaDiem && r.ngayCongBo);
      const diffDays = isPublished ? Math.floor((Date.now() - new Date(r.ngayCongBo).getTime()) / 86400000) : 999;
      const letterCls = !r.coKhoaDiem || !r.diemChu
        ? "badge-soft-slate"
        : r.diemChu === "A" ? "badge-soft-green"
        : r.diemChu === "B" ? "badge-soft-blue"
        : r.diemChu === "C" ? "badge-soft-teal"
        : r.diemChu === "D" ? "badge-soft-warn"
        : "badge-soft-danger";

      let appealCell = "";
      if (r.appeal) {
        appealCell = `<span class="badge badge-soft-warn" title="${U.escapeHtml(r.appeal.lyDo || "")}"><i class="bi bi-hourglass-split me-1"></i>${U.escapeHtml(r.appeal.trangThai || "")}</span>`;
      } else if (!isPublished) {
        appealCell = `<span class="badge badge-soft-slate">Chưa công bố</span>`;
      } else if (r.canAppeal || diffDays <= 7) {
        appealCell = `<button class="btn btn-sm btn-outline-primary py-0 px-2" style="font-size:11.5px;" data-open-appeal="${r.maDK_KQHT}"><i class="bi bi-envelope-paper me-1"></i>Phúc khảo (còn ${Math.max(0, 7 - diffDays)} ngày)</button>`;
      } else {
        appealCell = `<span class="badge badge-soft-slate" title="Đã quá thời hạn 7 ngày kể từ ngày công bố điểm">Quá hạn 7 ngày</span>`;
      }

      const rawAttempt = r.lanHoc ?? r.coPhanLoai;
      let attemptBadge = "";
      if (typeof rawAttempt === "string" && rawAttempt.trim() && rawAttempt.trim() !== "Học mới") {
        attemptBadge = `<span class="badge badge-soft-warn ms-1">${U.escapeHtml(rawAttempt.trim())}</span>`;
      } else if (Number(rawAttempt) > 1) {
        attemptBadge = `<span class="badge badge-soft-warn ms-1">Lần ${Number(rawAttempt)}</span>`;
      }

      return `
        <tr>
          <td><strong>${U.escapeHtml(r.maHocKy)}</strong></td>
          <td><strong style="color:var(--stu-navy);">${U.escapeHtml(r.maMonHoc)}</strong></td>
          <td>${U.escapeHtml(r.tenMonHoc)} ${attemptBadge}</td>
          <td class="text-center fw-semibold">${r.soTinChi}</td>
          <td class="text-center">${fmt(r.diemQT)}</td>
          <td class="text-center">${fmt(r.diemGK)}</td>
          <td class="text-center fw-semibold">${fmt(r.diemCK)}</td>
          <td class="text-center fw-bold" style="color:var(--stu-navy);">${fmt(r.diemTK)}</td>
          <td class="text-center"><span class="badge ${letterCls} px-2">${r.coKhoaDiem && r.diemChu ? `${U.escapeHtml(r.diemChu)} (${fmt(r.diemHe4)})` : "Chờ CK"}</span></td>
          <td class="text-center" style="font-size:11.5px;">${isPublished ? U.formatDateVn(r.ngayCongBo) : "—"}</td>
          <td class="text-center">${appealCell}</td>
        </tr>`;
    }).join("");

    tbody.querySelectorAll("[data-open-appeal]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const row = data.rows.find((r) => r.maDK_KQHT === Number(btn.dataset.openAppeal));
        if (!row) return;
        document.getElementById("ap-madk").value = row.maDK_KQHT;
        document.getElementById("ap-course-info").textContent = `${row.maMonHoc} – ${row.tenMonHoc} (${row.maHocKy}) • Điểm CK: ${row.diemCK} • Công bố: ${U.formatDateVn(row.ngayCongBo)}`;
        document.getElementById("ap-reason").value = "";
        new bootstrap.Modal(document.getElementById("appealModal")).show();
      });
    });
  }

  document.getElementById("form-appeal").addEventListener("submit", async (e) => {
    e.preventDefault();
    const maDK_KQHT = Number(document.getElementById("ap-madk").value);
    const lyDo = document.getElementById("ap-reason").value;
    const res = await API.post("/grade-appeals", { maDK_KQHT, lyDo });
    if (!res.success) {
      U.showToast(res.message, "danger", "Thông báo");
      return;
    }
    U.showToast(res.message, "success", "Đã gửi đơn phúc khảo");
    bootstrap.Modal.getInstance(document.getElementById("appealModal"))?.hide();
    await loadGrades();
  });

  document.getElementById("grades-sem-filter").addEventListener("change", renderTable);
  await loadGrades();
});
