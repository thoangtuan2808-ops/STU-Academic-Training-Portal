document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_SINHVIEN"] });
  if (!user) return;
  window.STU.Layout.renderShell("timetable", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  const AMIS = window.STU.AmisTimetable;

  const gridController = AMIS.createController({
    container: document.getElementById("sv-amis-tkb-container"),
    mode: "student",
    onSemesterChange: async (maHocKy) => {
      await loadTimetable(maHocKy);
    }
  });

  async function loadTimetable(maHocKy = null) {
    const query = maHocKy ? `?maHocKy=${encodeURIComponent(maHocKy)}` : "";
    const res = await API.get(`/timetables/me${query}`);
    if (!res.success) {
      U.showToast(res.message, "danger");
      return;
    }
    const d = res.data || {};
    const sem = d.semester || { maHocKy: d.maHocKy || "HK1_2627", tenHocKy: d.tenHocKy || "" };
    document.getElementById("tkb-sem-badge").textContent = sem.tenHocKy
      ? `${sem.maHocKy} • ${sem.tenHocKy}`
      : sem.maHocKy;

    // 1. Render AMIS 15-period x 7-day Weekly Grid
    gridController.setData(d, true);

    // 2. Render Approved Makeup Summary Table
    const makeups = d.makeupClasses || d.approvedMakeups || [];
    const mkBody = document.getElementById("sv-makeup-tbody");
    if (!makeups.length) {
      mkBody.innerHTML = `<tr><td colspan="6" class="text-center text-muted py-3">Chưa có lịch dạy bù nào được duyệt trong học kỳ này.</td></tr>`;
    } else {
      mkBody.innerHTML = makeups.map((m) => {
        const startP = Number(m.tietBatDauBu ?? m.tietBD ?? 1);
        const countP = Number(m.soTietBu ?? m.soTiet ?? 1);
        const endP = startP + countP - 1;
        const timeRange = AMIS.getPeriodTimeRange(startP, countP);
        const roomLabel = m.tenPhongBu && m.tenPhongBu !== m.maPhongBu
          ? `${m.maPhongBu} – ${m.tenPhongBu}`
          : m.maPhongBu;
        return `
          <tr>
            <td><strong style="color:var(--stu-navy);">${U.escapeHtml(m.maLHP)}</strong></td>
            <td class="fw-semibold">${U.escapeHtml(m.tenMonHoc)}</td>
            <td>${U.formatDateVn(m.ngayNghi || m.buoiNghi)}</td>
            <td><strong>${U.formatDateVn(m.ngayDayBu)}</strong> • Tiết ${startP}–${endP} <span class="text-muted">(${U.escapeHtml(timeRange)})</span></td>
            <td><span class="badge badge-soft-teal">${U.escapeHtml(roomLabel)}</span></td>
            <td><span class="badge badge-soft-green">${U.escapeHtml(m.trangThai)}</span></td>
          </tr>`;
      }).join("");
    }

    // 3. Render Exam Schedules
    const exams = d.exams || [];
    document.getElementById("sv-exam-count").textContent = exams.length;
    const debtAlert = document.getElementById("sv-exam-debt-alert");
    if (Number(d.conNoHocKy || 0) > 0 && exams.some((e) => e.coCamKetHocPhi)) {
      debtAlert.classList.remove("d-none");
      document.getElementById("sv-exam-debt-val").textContent = U.formatVnd(d.conNoHocKy);
    } else {
      debtAlert.classList.add("d-none");
    }

    const exBody = document.getElementById("sv-exam-tbody");
    if (!exams.length) {
      exBody.innerHTML = `<tr><td colspan="7" class="text-center text-muted py-4">Chưa có lịch thi cuối kỳ được công bố cho học kỳ này.</td></tr>`;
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
  }

  await loadTimetable();
});
