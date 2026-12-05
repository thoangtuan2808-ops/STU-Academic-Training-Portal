document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_SINHVIEN"] });
  if (!user) return;
  window.STU.Layout.renderShell("profile", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;

  const res = await API.get("/students/me/profile");
  if (!res.success) {
    U.showToast(res.message, "danger");
    return;
  }
  const sv = res.data || {};

  document.getElementById("pf-name").textContent = sv.hoTen || "";
  document.getElementById("pf-sub").innerHTML = `MSSV: <strong class="text-dark">${U.escapeHtml(sv.maSV)}</strong> &nbsp;•&nbsp; Email: <strong style="color:var(--stu-blue);">${U.escapeHtml(sv.emailTruong)}</strong> &nbsp;•&nbsp; Lớp: <strong class="text-dark">${U.escapeHtml(sv.maLopHC)}</strong>`;
  const badge = document.getElementById("pf-status-badge");
  badge.className = `badge ${U.statusBadgeClass(sv.trangThaiHocVu)} px-2 py-1`;
  badge.innerHTML = `<i class="bi bi-check-circle-fill me-1"></i>${U.escapeHtml(sv.trangThaiHocVu)}`;

  document.getElementById("pf-tc").innerHTML = `${sv.tinChiTichLuy ?? 0} <span class="text-muted" style="font-size:13px;">/ ${sv.tongTinChiChuan ?? 135}</span>`;
  document.getElementById("pf-cpa").innerHTML = `${Number(sv.cpaToanKhoa ?? 0).toFixed(2)} <span style="font-size:12px;">/ 4.0</span>`;
  document.getElementById("pf-ctxh").innerHTML = `${Number(sv.tongNgayCTXH ?? 0).toFixed(1)} <span style="font-size:12px;">ngày</span>`;

  const personalFields = [
    ["Ngày sinh", U.formatDateVn(sv.ngaySinh)],
    ["Độ tuổi", `${sv.doTuoi} tuổi`, true],
    ["Giới tính", sv.gioiTinh],
    ["Số CCCD (12 chữ số)", sv.soCCCD],
    ["Số điện thoại", sv.dienThoai],
    ["Nơi sinh", sv.noiSinh],
    ["Dân tộc / Tôn giáo", `${sv.danToc} / ${sv.tonGiao}`],
    ["Quốc tịch", sv.quocTich],
    ["Email trường (@stu.edu.vn)", sv.emailTruong],
    ["Địa chỉ thường trú", sv.diaChiThuongTru, false, "col-12"],
    ["Địa chỉ tạm trú hiện nay", sv.diaChiTamTru, false, "col-12"]
  ];

  document.getElementById("pf-personal-grid").innerHTML = personalFields.map(([lbl, val, hi, col]) => `
    <div class="${col || "col-md-4 col-6"}">
      <div class="readonly-field-box" ${hi ? 'style="background:#EFF6FF;border-color:#BFDBFE;"' : ""}>
        <div class="readonly-field-label">${U.escapeHtml(lbl)}</div>
        <div class="readonly-field-val" ${hi ? 'style="color:var(--stu-navy);"' : ""}>${U.escapeHtml(val)}</div>
      </div>
    </div>`).join("");

  const courseFields = [
    ["Mã lớp hành chính", sv.maLopHC, "col-6"],
    ["Niên khóa", sv.nienKhoaHienThi, "col-6"],
    ["Tên Khoa quản lý", sv.tenKhoa, "col-12"],
    ["Tên Ngành đào tạo", sv.tenNganh, "col-12"],
    ["Bậc / Hệ đào tạo", sv.bacHeDaoTao, "col-6"],
    ["Chương trình khung", sv.maCTK, "col-6", true],
    ["Cố vấn học tập chủ nhiệm", sv.cvhtHoTen, "col-12"],
    ["Cờ Đạt tiền tốt nghiệp", sv.coDatTienTN ? "Đã đạt (Mở ĐK Khóa luận T5/T11)" : "Chưa đạt tiền tốt nghiệp", "col-12"]
  ];

  document.getElementById("pf-course-grid").innerHTML = courseFields.map(([lbl, val, col, hi]) => `
    <div class="${col}">
      <div class="readonly-field-box" ${hi ? 'style="background:#F0FDFA;border-color:#99F6E4;"' : ""}>
        <div class="readonly-field-label">${U.escapeHtml(lbl)}</div>
        <div class="readonly-field-val" ${hi ? 'style="color:var(--stu-teal);"' : ""}>${U.escapeHtml(val)}</div>
      </div>
    </div>`).join("");
});
