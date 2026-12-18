document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_GIANGVIEN", "ROLE_CVHT"] });
  if (!user) return;
  window.STU.Layout.renderShell("gv-timetable", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  const AMIS = window.STU.AmisTimetable;
  let tkbData = null;
  let selectedSemester = null;

  const gridController = AMIS.createController({
    container: document.getElementById("gv-amis-tkb-container"),
    mode: "lecturer",
    onSemesterChange: async (maHocKy) => {
      selectedSemester = maHocKy;
      await loadTkb(maHocKy, true);
    }
  });

  async function loadTkb(maHocKy = selectedSemester, resetWeek = true) {
    const query = maHocKy ? `?maHocKy=${encodeURIComponent(maHocKy)}` : "";
    const res = await API.get(`/timetables/me${query}`);
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    tkbData = res.data || {};
    const sem = tkbData.semester || { maHocKy: tkbData.maHocKy || "HK1_2627", tenHocKy: tkbData.tenHocKy || "" };
    selectedSemester = sem.maHocKy;

    const semBadge = document.getElementById("gv-tkb-sem-badge");
    if (semBadge) {
      semBadge.textContent = sem.tenHocKy ? `${sem.maHocKy} • ${sem.tenHocKy}` : sem.maHocKy;
    }
    const heading = document.getElementById("gv-teaching-heading");
    if (heading) {
      heading.textContent = `Danh sách Lớp học phần Giảng dạy ${sem.maHocKy}`;
    }

    gridController.setData(tkbData, resetWeek);
    renderTeaching();
    renderProctoring();
    renderMakeupList();
    populateMakeupForm();
  }

  function renderTeaching() {
    const tbody = document.getElementById("gv-teaching-tbody");
    const list = tkbData.teaching || [];
    if (!list.length) {
      tbody.innerHTML = `<tr><td colspan="7" class="text-center text-muted py-4">Không có lớp học phần được phân công trong học kỳ này.</td></tr>`;
      return;
    }
    tbody.innerHTML = list.map((c) => {
      const thu = Number(c.thuTrongTuan ?? c.thu ?? 2);
      const thuLabel = thu === 8 ? "Chủ Nhật" : `Thứ ${thu}`;
      const startP = Number(c.tietBatDau ?? c.tietBD ?? 1);
      const countP = Number(c.soTiet ?? 1);
      const timeRange = AMIS.getPeriodTimeRange(startP, countP);
      const roomText = c.tenPhong && c.tenPhong !== c.maPhong ? `${c.maPhong} (${c.sucChua ?? c.sucChuaPhong ?? ""})` : c.maPhong;
      return `
        <tr>
          <td>
            <strong style="color:var(--stu-navy);">${U.escapeHtml(c.maLHP)}</strong>
            ${c.nhom ? `<div style="font-size:11px;color:var(--stu-muted);">Nhóm ${U.escapeHtml(c.nhom)}</div>` : ""}
          </td>
          <td><div class="fw-semibold">${U.escapeHtml(c.tenMonHoc)}</div><div style="font-size:11px;color:var(--stu-muted);">${U.escapeHtml(c.maMonHoc)} • ${c.soTinChi} TC</div></td>
          <td><strong>${thuLabel}</strong> • Tiết ${startP}–${startP + countP - 1}<div style="font-size:11px;color:var(--stu-muted);">${U.escapeHtml(timeRange)} • Tuần ${U.escapeHtml(c.tuanHoc)}</div></td>
          <td class="text-center"><span class="badge badge-soft-blue" title="${U.escapeHtml(c.tenPhong || c.maPhong)}">${U.escapeHtml(roomText)}</span></td>
          <td class="text-center fw-semibold">${c.siSoHienTai}${c.siSoToiDa ? `/${c.siSoToiDa}` : ""} SV</td>
          <td class="text-center"><span class="badge ${c.trangThaiLHP === "Đang học" ? "badge-soft-green" : "badge-soft-warn"}">${U.escapeHtml(c.trangThaiLHP)}</span></td>
          <td class="text-center">
            <a href="gv-attendance.html?lhp=${encodeURIComponent(c.maLHP)}" class="btn btn-sm btn-outline-primary py-0 px-2 me-1" style="font-size:11px;">Điểm danh</a>
            <a href="gv-midterm-grades.html?lhp=${encodeURIComponent(c.maLHP)}" class="btn btn-sm btn-outline-secondary py-0 px-2" style="font-size:11px;">Điểm QT/GK</a>
          </td>
        </tr>`;
    }).join("");
  }

  function renderProctoring() {
    const box = document.getElementById("gv-proctoring-list");
    const list = tkbData.proctoring || [];
    if (!list.length) {
      box.innerHTML = `<div class="text-muted text-center py-3" style="font-size:12.5px;">Chưa có lịch phân công coi thi trong kỳ.</div>`;
      return;
    }
    box.innerHTML = list.map((p) => {
      const thuLabel = Number(p.thu) === 8 ? "Chủ Nhật" : `Thứ ${p.thu}`;
      return `
        <div class="tkb-slot-card exam mb-2">
          <div class="d-flex justify-content-between align-items-center mb-1">
            <strong style="color:#92400E;">${U.escapeHtml(p.maCaThi)} • ${U.escapeHtml(p.tenMonThi)}</strong>
            <span class="badge badge-soft-warn">${U.escapeHtml(p.maPhong)}</span>
          </div>
          <div style="font-size:12px;color:#78350F;"><i class="bi bi-calendar-event me-1"></i>Ngày ${U.formatDateVn(p.ngayThi)} (${thuLabel}) • Tiết ${p.tietBD}–${p.tietBD + p.soTiet - 1} • ${U.escapeHtml(p.vaiTro)}</div>
        </div>`;
    }).join("");
  }

  function renderMakeupList() {
    const tbody = document.getElementById("gv-makeup-tbody");
    const list = tkbData.makeups || [];
    if (!list.length) {
      tbody.innerHTML = `<tr><td colspan="6" class="text-center text-muted py-3">Chưa lập phiếu Báo nghỉ – Dạy bù nào trong học kỳ này.</td></tr>`;
      return;
    }
    tbody.innerHTML = list.map((m) => {
      const startP = Number(m.tietBatDauBu ?? m.tietBD ?? 1);
      const countP = Number(m.soTietBu ?? m.soTiet ?? 1);
      const timeRange = AMIS.getPeriodTimeRange(startP, countP);
      return `
        <tr>
          <td><strong>#${m.maPhieuDayBu}</strong></td>
          <td><strong style="color:var(--stu-navy);">${U.escapeHtml(m.maLHP)}</strong><div style="font-size:11px;color:var(--stu-muted);">${U.escapeHtml(m.tenMonHoc)}</div></td>
          <td>${U.formatDateVn(m.ngayNghi || m.buoiNghi)}</td>
          <td><strong>${U.formatDateVn(m.ngayDayBu)}</strong> • Tiết ${startP}–${startP + countP - 1} <span class="text-muted">(${U.escapeHtml(timeRange)})</span> • Phòng <span class="badge badge-soft-teal">${U.escapeHtml(m.maPhongBu)}</span></td>
          <td style="font-size:12px;">${U.escapeHtml(m.lyDo)}</td>
          <td class="text-center"><span class="badge ${m.trangThai === "Đã duyệt dạy bù" ? "badge-soft-green" : m.trangThai === "Từ chối" ? "badge-soft-danger" : "badge-soft-warn"}">${U.escapeHtml(m.trangThai)}</span></td>
        </tr>`;
    }).join("");
  }

  function populateMakeupForm() {
    const activeClasses = (tkbData.teaching || []).filter((c) => c.trangThaiLHP === "Đang học");
    const selLhp = document.getElementById("mk-lhp");
    selLhp.innerHTML = activeClasses.length
      ? activeClasses.map((c) => `<option value="${U.escapeHtml(c.maLHP)}">${U.escapeHtml(c.maLHP)} – ${U.escapeHtml(c.tenMonHoc)} (${c.soTiet} tiết/buổi)</option>`).join("")
      : `<option value="">Không có lớp đang ở trạng thái Đang học</option>`;

    const selRoom = document.getElementById("mk-room");
    selRoom.innerHTML = (tkbData.rooms || []).map((r) => `<option value="${U.escapeHtml(r.maPhong)}">${U.escapeHtml(r.maPhong)} – ${U.escapeHtml(r.tenPhong)} (Sức chứa: ${r.sucChuaToiDa})</option>`).join("");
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
    await loadTkb(selectedSemester, false);
  });

  await loadTkb();
});
