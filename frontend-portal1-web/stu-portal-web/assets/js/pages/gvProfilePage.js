document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_GIANGVIEN", "ROLE_CVHT"] });
  if (!user) return;
  window.STU.Layout.renderShell("gv-profile", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;

  const res = await API.get("/lecturers/me/profile");
  if (!res.success) { U.showToast(res.message, "danger"); return; }
  const gv = res.data;

  document.getElementById("gvp-name").textContent = gv.hoTen;
  document.getElementById("gvp-sub").innerHTML = `Mã GV: <strong>${U.escapeHtml(gv.maGV)}</strong> • Email trường: <strong class="text-primary">${U.escapeHtml(gv.emailTruong)}</strong> • ${U.escapeHtml(gv.tenKhoa)}`;
  document.getElementById("gvp-status").textContent = gv.trangThaiGV;
  document.getElementById("gvp-roles").innerHTML = (gv.vaiTroHienTai || []).map((r) => `<span class="badge badge-soft-blue me-1">${U.escapeHtml(r)}</span>`).join("");

  document.getElementById("gvp-stat-classes").textContent = gv.stats.soLopGiangDay;
  document.getElementById("gvp-stat-bags").textContent = gv.stats.soTuiChamPhach;
  document.getElementById("gvp-stat-theses").textContent = gv.stats.soSinhVienHuongDanKL;
  document.getElementById("gvp-stat-advisor").textContent = gv.stats.soLopChuNhiem;

  const fields = [
    ["Mã giảng viên", gv.maGV],
    ["Họ và tên", gv.hoTen],
    ["Học hàm / Học vị (Tính thù lao)", gv.hocVi],
    ["Khoa quản lý", `${gv.maKhoa} – ${gv.tenKhoa}`],
    ["Bộ môn chuyên môn", gv.boMon],
    ["Email trường (@stu.edu.vn)", gv.emailTruong],
    ["Số điện thoại liên hệ", gv.dienThoai],
    ["Trạng thái công tác", gv.trangThaiGV]
  ];
  document.getElementById("gvp-info-grid").innerHTML = fields.map(([l, v]) => `
    <div class="col-md-6">
      <div class="readonly-field-box">
        <div class="readonly-field-label">${U.escapeHtml(l)}</div>
        <div class="readonly-field-val">${U.escapeHtml(v)}</div>
      </div>
    </div>`).join("");
});
