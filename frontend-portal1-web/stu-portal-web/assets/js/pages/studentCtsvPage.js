document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_SINHVIEN"] });
  if (!user) return;
  window.STU.Layout.renderShell("student-ctsv", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  let ctsvData = null;

  function classifyDrl(score) {
    if (score >= 90) return { label: "Xuất sắc", cls: "badge-soft-green" };
    if (score >= 80) return { label: "Tốt", cls: "badge-soft-blue" };
    if (score >= 65) return { label: "Khá", cls: "badge-soft-teal" };
    if (score >= 50) return { label: "Trung bình", cls: "badge-soft-warn" };
    if (score >= 35) return { label: "Yếu", cls: "badge-soft-danger" };
    return { label: "Kém", cls: "bg-danger" };
  }

  async function loadCtsv() {
    const res = await API.get("/students/me/ctsv");
    if (!res.success) {
      U.showToast(res.message, "danger");
      return;
    }
    ctsvData = res.data;
    renderKpis();
    renderDrlForm();
    renderComplianceAndResidence();
    renderActivities();
  }

  function renderKpis() {
    const f = ctsvData.drlForm;
    document.getElementById("sv-ctsv-san").textContent = `${f?.diemSan ?? 70}đ`;
    document.getElementById("sv-ctsv-trum2").textContent = f && f.diemTruMuc2 > 0 ? `-${f.diemTruMuc2}đ` : "0đ";
    document.getElementById("sv-ctsv-m3").textContent = `${ctsvData.diemCongMuc3} / 20đ`;
    document.getElementById("sv-ctsv-ctxh").textContent = `${Number(ctsvData.tongNgayCTXH || 0).toFixed(1)} ngày`;
  }

  function renderDrlForm() {
    const f = ctsvData.drlForm;
    if (!f) return;

    const editable = f.trangThaiDRL === "Sinh viên đang chấm";
    const stBadge = document.getElementById("sv-drl-status");
    stBadge.textContent = f.trangThaiDRL;
    stBadge.className = `badge py-2 px-3 ${editable ? "badge-soft-blue" : f.trangThaiDRL === "Chờ CVHT duyệt" ? "badge-soft-warn" : "badge-soft-green"}`;

    const retAlert = document.getElementById("sv-drl-return-alert");
    if (editable && f.ghiChuCVHT) {
      retAlert.classList.remove("d-none");
      document.getElementById("sv-drl-return-msg").textContent = f.ghiChuCVHT;
    } else {
      retAlert.classList.add("d-none");
    }

    const maxM2 = Math.max(0, 25 - f.diemTruMuc2);
    const m2Details = `SHCD: ${f.kqSHCD ? "Đạt (0)" : "Vắng (-10đ)"} • Khám SK: ${f.kqKhamSK ? "Đạt (0)" : "Thiếu (-5đ)"} • Cư trú: ${f.trangThaiCuTru === "Đạt" ? "Đạt (0)" : "Chưa khai báo (-10đ)"}`;

    const c1 = f.c1 || { m1: 15, m2: maxM2, m3: f.diemCongMuc3 || 0, m4: 20, m5: 0, tong: f.diemSan ?? 70 };
    const c2 = f.c2 || null;

    document.getElementById("sv-drl-tbody").innerHTML = `
      <tr>
        <td><strong>Mục 1. Ý thức tham gia học tập</strong><div style="font-size:11.5px;color:var(--stu-muted);">SV tự chấm độc lập GPA (GPA kỳ: ${Number(f.gpaKy ?? 0).toFixed(2)} – KHÔNG quy đổi từ GPA).</div></td>
        <td class="text-center fw-bold">0 – 20</td>
        <td class="text-center"><input type="number" min="0" max="20" class="form-control form-control-sm text-center fw-bold mx-auto sv-drl-inp" id="sv-m1" style="width:74px;" value="${c1.m1 ?? 15}" ${editable ? "" : "disabled"}></td>
        <td class="text-center fw-semibold">${f.trangThaiDRL === "Sinh viên đang chấm" || !c2 ? "—" : (c2.m1 ?? "—")}</td>
      </tr>
      <tr style="background:#FFFBEB;">
        <td><strong>Mục 2. Ý thức chấp hành nội quy, quy chế</strong><div style="font-size:11.5px;color:#92400E;">${m2Details} → Tối đa được chấm: <strong>${maxM2}đ</strong> (đóng trễ HP/BHYT không bị tự trừ).</div></td>
        <td class="text-center fw-bold">0 – ${maxM2}</td>
        <td class="text-center"><input type="number" min="0" max="${maxM2}" class="form-control form-control-sm text-center fw-bold mx-auto sv-drl-inp" id="sv-m2" style="width:74px;" value="${Math.min(c1.m2 ?? maxM2, maxM2)}" ${editable ? "" : "disabled"}></td>
        <td class="text-center fw-semibold">${f.trangThaiDRL === "Sinh viên đang chấm" || !c2 ? "—" : (c2.m2 ?? "—")}</td>
      </tr>
      <tr style="background:#F0FDFA;">
        <td><strong>Mục 3. Hoạt động chính trị, xã hội, văn hóa, thể thao</strong><div style="font-size:11.5px;color:var(--stu-teal);">Cộng tự động từ sự kiện Phòng CTSV (trần tối đa 20đ, khóa chỉnh tay ở Cấp 1).</div></td>
        <td class="text-center fw-bold">0 – 20</td>
        <td class="text-center"><input type="number" class="form-control form-control-sm text-center fw-bold mx-auto bg-light" id="sv-m3" style="width:74px;" value="${f.diemCongMuc3 ?? 0}" readonly></td>
        <td class="text-center fw-semibold">${f.trangThaiDRL === "Sinh viên đang chấm" || !c2 ? "—" : (c2.m3 ?? "—")}</td>
      </tr>
      <tr>
        <td><strong>Mục 4. Ý thức công dân trong quan hệ cộng đồng</strong><div style="font-size:11.5px;color:var(--stu-muted);">Chấp hành pháp luật nơi cư trú và tham gia hoạt động cộng đồng.</div></td>
        <td class="text-center fw-bold">0 – 25</td>
        <td class="text-center"><input type="number" min="0" max="25" class="form-control form-control-sm text-center fw-bold mx-auto sv-drl-inp" id="sv-m4" style="width:74px;" value="${c1.m4 ?? 20}" ${editable ? "" : "disabled"}></td>
        <td class="text-center fw-semibold">${f.trangThaiDRL === "Sinh viên đang chấm" || !c2 ? "—" : (c2.m4 ?? "—")}</td>
      </tr>
      <tr>
        <td><strong>Mục 5. Công tác cán bộ lớp, đoàn thể &amp; thành tích đặc biệt</strong><div style="font-size:11.5px;color:var(--stu-muted);">Hoàn thành nhiệm vụ Ban cán sự lớp, Đoàn – Hội hoặc giấy khen.</div></td>
        <td class="text-center fw-bold">0 – 10</td>
        <td class="text-center"><input type="number" min="0" max="10" class="form-control form-control-sm text-center fw-bold mx-auto sv-drl-inp" id="sv-m5" style="width:74px;" value="${c1.m5 ?? 0}" ${editable ? "" : "disabled"}></td>
        <td class="text-center fw-semibold">${f.trangThaiDRL === "Sinh viên đang chấm" || !c2 ? "—" : (c2.m5 ?? "—")}</td>
      </tr>
      <tr style="background:#EFF6FF;">
        <td class="fw-bold" style="color:var(--stu-navy);">TỔNG ĐIỂM RÈN LUYỆN (Hạn Cấp 1: ${U.formatDateVn(ctsvData.hanChamCap1)})</td>
        <td class="text-center fw-bold">100</td>
        <td class="text-center fw-bold fs-5 text-primary" id="sv-drl-sum">${c1.tong ?? 70}đ</td>
        <td class="text-center fw-bold fs-6">${f.trangThaiDRL === "Sinh viên đang chấm" || !c2 ? "Chờ C2" : `${c2.tong ?? "—"}đ`}</td>
      </tr>`;

    document.getElementById("sv-drl-mc5").value = f.minhChungM5 || "";
    document.getElementById("sv-drl-mc5").disabled = !editable;
    document.getElementById("btn-sv-drl-draft").disabled = !editable;
    document.getElementById("btn-sv-drl-submit").disabled = !editable;

    function recalc() {
      const m1 = Number(document.getElementById("sv-m1").value || 0);
      const m2 = Number(document.getElementById("sv-m2").value || 0);
      const m3 = Number(document.getElementById("sv-m3").value || 0);
      const m4 = Number(document.getElementById("sv-m4").value || 0);
      const m5 = Number(document.getElementById("sv-m5").value || 0);
      const sum = Math.max(0, Math.min(100, m1 + m2 + m3 + m4 + m5));
      document.getElementById("sv-drl-sum").textContent = `${sum}đ`;
      const rk = classifyDrl(sum);
      const rb = document.getElementById("sv-drl-rank");
      rb.className = `badge ${rk.cls}`;
      rb.textContent = `${sum}đ — ${rk.label}`;
    }
    document.querySelectorAll(".sv-drl-inp").forEach((inp) => inp.addEventListener("input", recalc));
    recalc();
  }

  function renderComplianceAndResidence() {
    const f = ctsvData.drlForm;
    const r = ctsvData.residence;
    document.getElementById("sv-compliance-box").innerHTML = `
      <div class="p-2 px-3 rounded-3 d-flex justify-content-between align-items-center" style="background:#F8FAFC;border:1px solid #E2E8F0;">
        <div><div class="fw-bold">1. Tuần Sinh hoạt Công dân (SHCD)</div><div style="font-size:11.5px;color:var(--stu-muted);">Vắng không phép trừ 10đ Mục 2</div></div>
        <span class="badge ${f?.kqSHCD ? "badge-soft-green" : "badge-soft-danger"}">${f?.kqSHCD ? "Đã tham gia" : "Vắng (-10đ)"}</span>
      </div>
      <div class="p-2 px-3 rounded-3 d-flex justify-content-between align-items-center" style="background:#F8FAFC;border:1px solid #E2E8F0;">
        <div><div class="fw-bold">2. Khám sức khỏe định kỳ</div><div style="font-size:11.5px;color:var(--stu-muted);">Không khám trừ 05đ Mục 2</div></div>
        <span class="badge ${f?.kqKhamSK ? "badge-soft-green" : "badge-soft-danger"}">${f?.kqKhamSK ? "Đã khám SK" : "Chưa khám (-5đ)"}</span>
      </div>
      <div class="p-2 px-3 rounded-3 d-flex justify-content-between align-items-center" style="background:#F8FAFC;border:1px solid #E2E8F0;">
        <div><div class="fw-bold">3. Khai báo Nội / Ngoại trú (VNeID)</div><div style="font-size:11.5px;color:var(--stu-muted);">Hạn khai báo: ${U.formatDateVn(r?.hanKhaiBao)} • Thiếu trừ 10đ</div></div>
        <span class="badge ${r?.trangThai === "Đạt" ? "badge-soft-green" : "badge-soft-danger"}">${r?.trangThai === "Đạt" ? "Đã khai báo" : "Chưa khai báo (-10đ)"}</span>
      </div>`;

    if (r) {
      if (r.loaiCuTru) document.getElementById("res-loai").value = r.loaiCuTru;
      document.getElementById("res-status-inp").value = r.trangThai || "";
      document.getElementById("res-diachi").value = r.diaChiCuTru || "";
      document.getElementById("res-chunha").value = r.chuNhaHoTen || "";
      document.getElementById("res-sdt").value = r.chuNhaSDT || "";
      if (r.anhVNeID) {
        document.getElementById("res-file-note").innerHTML = `
          <span class="text-success fw-semibold"><i class="bi bi-check-circle-fill me-1"></i>Đã lưu ảnh VNeID: ${U.escapeHtml(r.anhVNeID)} (Private Storage)</span>
          <button type="button" id="btn-view-vneid" class="btn btn-link btn-sm p-0 ms-2" style="font-size:11.5px;">Xem ảnh đã nộp</button>`;
        document.getElementById("btn-view-vneid")?.addEventListener("click", () => {
          API.downloadFile(`/files/${encodeURIComponent(r.anhVNeID)}`, r.anhVNeID, true);
        });
      }
    }
  }

  function renderActivities() {
    const tbody = document.getElementById("sv-act-tbody");
    const acts = ctsvData.activities || [];
    if (!acts.length) {
      tbody.innerHTML = `<tr><td colspan="6" class="text-center text-muted py-4">Chưa có hoạt động CTSV nào được ghi nhận trong kỳ.</td></tr>`;
      return;
    }
    tbody.innerHTML = acts.map((a) => `
      <tr>
        <td><strong style="color:var(--stu-navy);">${U.escapeHtml(a.maHoatDong)}</strong></td>
        <td class="fw-semibold">${U.escapeHtml(a.tenHoatDong)}</td>
        <td>${U.formatDateVn(a.ngayToChuc)}</td>
        <td class="text-center fw-bold text-success">+${a.diemCongM3 ?? a.diemCongMuc3 ?? 0}đ</td>
        <td class="text-center fw-bold text-primary">+${Number(a.ngayCTXH ?? a.soNgayCTXH ?? 0).toFixed(1)} ngày</td>
        <td class="text-center"><span class="badge badge-soft-green">${U.escapeHtml(a.trangThai || "Đã ghi nhận")}</span></td>
      </tr>`).join("");
  }

  async function saveDrl(isDraft) {
    const payload = {
      isDraft,
      m1: Number(document.getElementById("sv-m1").value),
      m2: Number(document.getElementById("sv-m2").value),
      m4: Number(document.getElementById("sv-m4").value),
      m5: Number(document.getElementById("sv-m5").value),
      minhChungM5: document.getElementById("sv-drl-mc5").value.trim()
    };
    const res = await API.post("/drl/me/submit", payload);
    if (!res.success) {
      U.showToast(res.message, "danger", "Thông báo");
      return;
    }
    U.showToast(res.message, "success", isDraft ? "Lưu tạm Cấp 1" : "Đã nộp phiếu ĐRL");
    await loadCtsv();
  }

  document.getElementById("btn-sv-drl-draft").addEventListener("click", () => saveDrl(true));
  document.getElementById("btn-sv-drl-submit").addEventListener("click", () => saveDrl(false));

  const resForm = document.getElementById("form-sv-residence");
  resForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const file = document.getElementById("res-file").files?.[0];
    if (!file && !window.STU.CONFIG.USE_MOCK && !ctsvData?.residence?.anhVNeID) {
      U.showToast("Vui lòng chọn ảnh chụp màn hình cư trú VNeID (.jpg / .png ≤ 5MB).", "danger");
      return;
    }
    if (file) {
      if (!/\.(jpe?g|png)$/i.test(file.name)) {
        U.showToast("Chỉ chấp nhận ảnh .jpg / .png.", "danger", "Định dạng không hợp lệ");
        return;
      }
      if (file.size > 5 * 1024 * 1024) {
        U.showToast("Dung lượng ảnh VNeID vượt quá 5MB.", "danger", "Vượt dung lượng");
        return;
      }
    }

    const submitBtn = resForm.querySelector('button[type="submit"]');
    if (submitBtn) submitBtn.disabled = true;
    try {
      let res;
      if (window.STU.CONFIG.USE_MOCK) {
        res = await API.post("/students/me/residence", {
          loaiCuTru: document.getElementById("res-loai").value,
          diaChiCuTru: document.getElementById("res-diachi").value,
          chuNhaHoTen: document.getElementById("res-chunha").value,
          chuNhaSDT: document.getElementById("res-sdt").value,
          anhVNeID: file ? file.name : (ctsvData.residence?.anhVNeID || `vneid_${user.maTaiKhoan}.png`)
        });
      } else {
        const fd = new FormData();
        fd.append("loaiCuTru", document.getElementById("res-loai").value);
        fd.append("diaChiCuTru", document.getElementById("res-diachi").value.trim());
        if (ctsvData?.drlForm?.maHocKy) fd.append("maHocKy", ctsvData.drlForm.maHocKy);
        if (file) fd.append("anhVNeID", file);
        res = await API.postForm("/students/me/residence", fd);
      }
      if (!res.success) {
        U.showToast(res.message, "danger");
        return;
      }
      U.showToast(res.message, "success", "Đã lưu khai báo");
      await loadCtsv();
    } finally {
      if (submitBtn) submitBtn.disabled = false;
    }
  });

  await loadCtsv();
});
