document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_GIANGVIEN", "ROLE_CVHT"] });
  if (!user) return;
  window.STU.Layout.renderShell("gv-timetable", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  let tkbData = null;

  async function loadTkb() {
    const res = await API.get("/timetables/me");
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    tkbData = res.data;
    renderTeaching();
    renderProctoring();
    renderMakeupList();
    populateMakeupForm();
  }

  function renderTeaching() {
    const tbody = document.getElementById("gv-teaching-tbody");
    tbody.innerHTML = tkbData.teaching.map((c) => `
      <tr>
        <td><strong style="color:var(--stu-navy);">${U.escapeHtml(c.maLHP)}</strong></td>
        <td><div class="fw-semibold">${U.escapeHtml(c.tenMonHoc)}</div><div style="font-size:11px;color:var(--stu-muted);">${U.escapeHtml(c.maMonHoc)} • ${c.soTinChi} TC</div></td>
        <td><strong>Thứ ${c.thu}</strong> • Tiết ${c.tietBD}–${c.tietBD + c.soTiet - 1}<div style="font-size:11px;color:var(--stu-muted);">Tuần ${U.escapeHtml(c.tuanHoc)}</div></td>
        <td class="text-center"><span class="badge badge-soft-blue">${U.escapeHtml(c.maPhong)}</span></td>
        <td class="text-center fw-semibold">${c.siSoHienTai} SV</td>
        <td class="text-center"><span class="badge ${c.trangThaiLHP === "Đang học" ? "badge-soft-green" : "badge-soft-warn"}">${U.escapeHtml(c.trangThaiLHP)}</span></td>
        <td class="text-center">
          <a href="gv-attendance.html?lhp=${encodeURIComponent(c.maLHP)}" class="btn btn-sm btn-outline-primary py-0 px-2 me-1" style="font-size:11px;">Điểm danh</a>
          <a href="gv-midterm-grades.html?lhp=${encodeURIComponent(c.maLHP)}" class="btn btn-sm btn-outline-secondary py-0 px-2" style="font-size:11px;">Điểm QT/GK</a>
        </td>
      </tr>`).join("");
  }

  function renderProctoring() {
    const box = document.getElementById("gv-proctoring-list");
    if (!tkbData.proctoring.length) {
      box.innerHTML = `<div class="text-muted text-center py-3" style="font-size:12.5px;">Chưa có lịch phân công coi thi trong kỳ.</div>`;
      return;
    }
    box.innerHTML = tkbData.proctoring.map((p) => `
      <div class="tkb-slot-card exam mb-2">
        <div class="d-flex justify-content-between align-items-center mb-1">
          <strong style="color:#92400E;">${U.escapeHtml(p.maCaThi)} • ${U.escapeHtml(p.tenMonThi)}</strong>
          <span class="badge badge-soft-warn">${U.escapeHtml(p.maPhong)}</span>
        </div>
        <div style="font-size:12px;color:#78350F;"><i class="bi bi-calendar-event me-1"></i>Ngày ${U.formatDateVn(p.ngayThi)} (Thứ ${p.thu}) • Tiết ${p.tietBD}–${p.tietBD + p.soTiet - 1} • ${U.escapeHtml(p.vaiTro)}</div>
      </div>`).join("");
  }

  function renderMakeupList() {
    const tbody = document.getElementById("gv-makeup-tbody");
    if (!tkbData.makeups.length) {
      tbody.innerHTML = `<tr><td colspan="6" class="text-center text-muted py-3">Chưa lập phiếu Báo nghỉ – Dạy bù nào.</td></tr>`;
      return;
    }
    tbody.innerHTML = tkbData.makeups.map((m) => `
      <tr>
        <td><strong>#${m.maPhieuDayBu}</strong></td>
        <td><strong style="color:var(--stu-navy);">${U.escapeHtml(m.maLHP)}</strong><div style="font-size:11px;color:var(--stu-muted);">${U.escapeHtml(m.tenMonHoc)}</div></td>
        <td>${U.formatDateVn(m.buoiNghi)}</td>
        <td><strong>${U.formatDateVn(m.ngayDayBu)}</strong> • Tiết ${m.tietBD}–${m.tietBD + m.soTiet - 1} • Phòng <span class="badge badge-soft-teal">${U.escapeHtml(m.maPhongBu)}</span></td>
        <td style="font-size:12px;">${U.escapeHtml(m.lyDo)}</td>
        <td class="text-center"><span class="badge ${m.trangThai === "Đã duyệt dạy bù" ? "badge-soft-green" : m.trangThai === "Từ chối" ? "badge-soft-danger" : "badge-soft-warn"}">${U.escapeHtml(m.trangThai)}</span></td>
      </tr>`).join("");
  }

  function populateMakeupForm() {
    const activeClasses = tkbData.teaching.filter((c) => c.trangThaiLHP === "Đang học");
    const selLhp = document.getElementById("mk-lhp");
    selLhp.innerHTML = activeClasses.length
      ? activeClasses.map((c) => `<option value="${c.maLHP}">${c.maLHP} – ${c.tenMonHoc} (${c.soTiet} tiết/buổi)</option>`).join("")
      : `<option value="">Không có lớp đang ở trạng thái Đang học</option>`;

    const selRoom = document.getElementById("mk-room");
    selRoom.innerHTML = tkbData.rooms.map((r) => `<option value="${r.maPhong}">${r.maPhong} – ${r.tenPhong} (Sức chứa: ${r.sucChuaToiDa})</option>`).join("");
  }

  document.getElementById("form-makeup").addEventListener("submit", async (e) => {
    e.preventDefault();
    const payload = {
      maLHP: document.getElementById("mk-lhp").value,
      buoiNghi: document.getElementById("mk-buoi-nghi").value,
      ngayDayBu: document.getElementById("mk-ngay-bu").value,
      tietBD: Number(document.getElementById("mk-tiet-bd").value),
      soTiet: Number(document.getElementById("mk-so-tiet").value),
      maPhongBu: document.getElementById("mk-room").value,
      lyDo: document.getElementById("mk-lydo").value
    };
    const res = await API.post("/makeup-classes", payload);
    if (!res.success) {
      U.showToast(res.message, "danger", "Không thể lập phiếu");
      return;
    }
    U.showToast(res.message, "success", "Đã gửi phiếu dạy bù");
    document.getElementById("mk-lydo").value = "";
    await loadTkb();
  });

  await loadTkb();
});
