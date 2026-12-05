document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_SINHVIEN"] });
  if (!user) return;
  window.STU.Layout.renderShell("timetable", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;

  const res = await API.get("/students/me/timetable");
  if (!res.success) {
    U.showToast(res.message, "danger");
    return;
  }
  const d = res.data;
  document.getElementById("tkb-sem-badge").textContent = `${d.semester.maHocKy} • ${d.semester.tenHocKy}`;

  // 1. Render Weekly Grid
  const slots = [
    { label: "Sáng\n(Tiết 1–5)", min: 1, max: 5 },
    { label: "Chiều\n(Tiết 6–10)", min: 6, max: 10 },
    { label: "Tối\n(Tiết 11–15)", min: 11, max: 15 }
  ];
  const days = [2, 3, 4, 5, 6, 7];

  const allItems = [
    ...(d.classes || []).map((c) => ({ ...c, isMakeup: false })),
    ...(d.approvedMakeups || []).map((m) => {
      const jsDay = new Date(m.ngayDayBu + "T08:00:00").getDay();
      return {
        maLHP: m.maLHP, tenMonHoc: m.tenMonHoc, thu: jsDay === 0 ? 8 : jsDay + 1,
        tietBD: m.tietBD, soTiet: m.soTiet, maPhong: m.maPhongBu,
        giangVien: `Dạy bù ngày ${U.formatDateVn(m.ngayDayBu)}`, isMakeup: true
      };
    })
  ];

  document.getElementById("sv-tkb-grid-body").innerHTML = slots.map((slot) => {
    const cells = days.map((day) => {
      const hits = allItems.filter((it) => Number(it.thu) === day && Number(it.tietBD) >= slot.min && Number(it.tietBD) <= slot.max);
      if (!hits.length) return `<td class="text-center text-muted bg-light">—</td>`;
      return `<td class="p-1 align-top">${hits.map((it) => `
        <div class="tkb-slot-card ${it.isMakeup ? "makeup" : ""} mb-1">
          <div class="fw-bold" style="color:var(--stu-navy);font-size:12px;">${U.escapeHtml(it.tenMonHoc)}</div>
          <div style="font-size:11px;color:var(--stu-muted);">${U.escapeHtml(it.maLHP)} • Tiết ${it.tietBD}–${it.tietBD + it.soTiet - 1}</div>
          <div style="font-size:11px;"><i class="bi bi-geo-alt-fill text-primary me-1"></i><strong>${U.escapeHtml(it.maPhong)}</strong> • ${U.escapeHtml(it.giangVien)}</div>
        </div>`).join("")}</td>`;
    }).join("");
    return `<tr><td class="text-center fw-bold bg-light" style="color:var(--stu-navy);white-space:pre-line;">${slot.label}</td>${cells}</tr>`;
  }).join("");

  // 2. Render Approved Makeup List
  const mkBody = document.getElementById("sv-makeup-tbody");
  if (!d.approvedMakeups || !d.approvedMakeups.length) {
    mkBody.innerHTML = `<tr><td colspan="6" class="text-center text-muted py-3">Chưa có lịch dạy bù nào được duyệt trong tuần.</td></tr>`;
  } else {
    mkBody.innerHTML = d.approvedMakeups.map((m) => `
      <tr>
        <td><strong style="color:var(--stu-navy);">${U.escapeHtml(m.maLHP)}</strong></td>
        <td class="fw-semibold">${U.escapeHtml(m.tenMonHoc)}</td>
        <td>${U.formatDateVn(m.buoiNghi)}</td>
        <td><strong>${U.formatDateVn(m.ngayDayBu)}</strong> • Tiết ${m.tietBD}–${m.tietBD + m.soTiet - 1}</td>
        <td><span class="badge badge-soft-teal">${U.escapeHtml(m.maPhongBu)}</span></td>
        <td><span class="badge badge-soft-green">${U.escapeHtml(m.trangThai)}</span></td>
      </tr>`).join("");
  }

  // 3. Render Exam Schedules
  const exams = d.exams || [];
  document.getElementById("sv-exam-count").textContent = exams.length;
  if (d.conNoHocKy > 0 && exams.some((e) => e.coCamKetHocPhi)) {
    document.getElementById("sv-exam-debt-alert").classList.remove("d-none");
    document.getElementById("sv-exam-debt-val").textContent = U.formatVnd(d.conNoHocKy);
  }

  const exBody = document.getElementById("sv-exam-tbody");
  if (!exams.length) {
    exBody.innerHTML = `<tr><td colspan="7" class="text-center text-muted py-4">Chưa có lịch thi cuối kỳ được công bố.</td></tr>`;
  } else {
    exBody.innerHTML = exams.map((ex) => {
      const stHtml = ex.coCamThi
        ? `<span class="badge bg-danger">Cấm thi (0.0 / F)</span><div class="text-danger mt-1" style="font-size:11px;">${U.escapeHtml(ex.lyDoCamThi)}</div>`
        : `<span class="badge badge-soft-green">Đủ ĐK dự thi</span>${ex.coCamKetHocPhi ? '<div class="mt-1"><span class="badge bg-warning text-dark fw-bold">CẦN LÀM BẢN CAM KẾT HỌC PHÍ</span></div>' : ""}`;
      return `
        <tr ${ex.coCamThi ? 'style="background:#FEF2F2;"' : ""}>
          <td><strong style="color:var(--stu-navy);">${U.escapeHtml(ex.maLHP)}</strong></td>
          <td class="fw-semibold">${U.escapeHtml(ex.tenMonHoc)}</td>
          <td>${ex.coCamThi ? "—" : `<strong>${U.formatDateVn(ex.ngayThi)}</strong><div style="font-size:11px;color:var(--stu-muted);">${U.escapeHtml(ex.caThi)}</div>`}</td>
          <td class="text-center">${ex.coCamThi ? "—" : `<span class="badge badge-soft-blue">${U.escapeHtml(ex.phongThi)}</span>`}</td>
          <td class="text-center fw-bold" style="color:var(--stu-navy);">${ex.coCamThi ? "Không lập SBD" : U.escapeHtml(ex.soBaoDanh)}</td>
          <td class="text-center ${Number(ex.tyLeVangKP ?? 0) > 20 ? "text-danger fw-bold" : ""}">${Number(ex.tyLeVangKP ?? 0).toFixed(1)}%</td>
          <td>${stHtml}</td>
        </tr>`;
    }).join("");
  }
});
