document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_CVHT"] });
  if (!user) return;
  window.STU.Layout.renderShell("cvht-portal", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  let advClasses = [];
  let drlForms = [];
  let selectedDrl = null;

  let classStudentsMap = {};

  async function loadAdvisorData() {
    const [clsRes, drlRes] = await Promise.all([
      API.get("/advisors/me/classes"),
      API.get("/drl/advisor/pending")
    ]);
    if (clsRes.success) {
      advClasses = clsRes.data || [];
      await renderClassTab();
    }
    if (drlRes.success) {
      drlForms = drlRes.data || [];
      renderDrlList();
    }
  }

  // Tab 1: Lớp chủ nhiệm (API-027 + API-028)
  async function renderClassTab() {
    const sel = document.getElementById("cvht-class-select");
    const prev = sel.value;
    sel.innerHTML = advClasses.map((c) => `<option value="${U.escapeHtml(c.maLopHC)}">${U.escapeHtml(c.maLopHC)} – ${U.escapeHtml(c.tenLopHC)} (${U.escapeHtml(c.nienKhoa)})</option>`).join("");
    if (prev && advClasses.some((c) => c.maLopHC === prev)) sel.value = prev;
    await loadStudentsForSelectedClass();
  }

  async function loadStudentsForSelectedClass() {
    const maLop = document.getElementById("cvht-class-select").value;
    const cls = advClasses.find((c) => c.maLopHC === maLop);
    if (!cls) {
      document.getElementById("cvht-students-tbody").innerHTML = `<tr><td colspan="8" class="text-center text-muted py-3">Chưa được phân công lớp chủ nhiệm.</td></tr>`;
      return;
    }
    if (!Array.isArray(cls.students) && !window.STU.CONFIG.USE_MOCK) {
      const res = await API.get(`/advisors/classes/${encodeURIComponent(maLop)}/students`);
      if (res.success && res.data) {
        const rows = Array.isArray(res.data) ? res.data : (res.data.students || []);
        classStudentsMap[maLop] = rows;
      } else {
        classStudentsMap[maLop] = [];
        if (!res.success) U.showToast(res.message, "danger");
      }
    } else {
      classStudentsMap[maLop] = cls.students || [];
    }
    renderStudentTable();
  }

  function renderStudentTable() {
    const maLop = document.getElementById("cvht-class-select").value;
    const statusFilter = document.getElementById("cvht-status-filter").value;
    const kw = (document.getElementById("cvht-search").value || "").trim().toLowerCase();
    const cls = advClasses.find((c) => c.maLopHC === maLop);
    if (!cls) return;

    const rawStudents = classStudentsMap[maLop] || cls.students || [];
    const list = rawStudents.filter((s) => {
      if (statusFilter !== "ALL" && s.trangThaiHocVu !== statusFilter) return false;
      if (kw && !(s.maSV || "").toLowerCase().includes(kw) && !(s.hoTen || "").toLowerCase().includes(kw)) return false;
      return true;
    });

    const tbody = document.getElementById("cvht-students-tbody");
    if (!list.length) {
      tbody.innerHTML = `<tr><td colspan="8" class="text-center text-muted py-3">Không có sinh viên phù hợp bộ lọc.</td></tr>`;
      return;
    }
    tbody.innerHTML = list.map((s) => {
      const isWarn = s.trangThaiHocVu === "Cảnh báo học vụ";
      const cpaVal = Number(s.cpaToanKhoa ?? s.cpa ?? 0);
      const ctxhVal = Number(s.tongNgayCTXH ?? 0);
      const tcKy = s.tinChiDangKyKyNay ?? s.tcKyNay ?? 0;
      const tcChuan = cls.tongTinChiChuan ?? s.tongTinChiChuan ?? 135;
      const soMonNo = Number(s.soMonNo ?? 0);
      return `
        <tr ${isWarn ? 'style="background:#FFFBEB;"' : ""}>
          <td><strong style="color:var(--stu-navy);">${U.escapeHtml(s.maSV)}</strong></td>
          <td class="fw-semibold">${U.escapeHtml(s.hoTen)}</td>
          <td class="text-center fw-semibold">${s.tinChiTichLuy ?? 0} / ${tcChuan}</td>
          <td class="text-center fw-bold ${cpaVal < 2.0 ? "text-danger" : "text-success"}">${cpaVal.toFixed(2)}</td>
          <td class="text-center">${soMonNo > 0 ? `<span class="badge badge-soft-danger">${soMonNo} môn</span>` : '<span class="text-success">0</span>'}</td>
          <td class="text-center fw-semibold">${ctxhVal.toFixed(1)} ngày</td>
          <td class="text-center">${tcKy} TC</td>
          <td class="text-center"><span class="badge ${U.statusBadgeClass(s.trangThaiHocVu)}">${U.escapeHtml(s.trangThaiHocVu)}</span></td>
        </tr>`;
    }).join("");
  }

  // Tab 2: Duyệt ĐRL Cấp 2
  function classifyDrl(score) {
    if (score >= 90) return { label: "Xuất sắc", cls: "badge-soft-green" };
    if (score >= 80) return { label: "Tốt", cls: "badge-soft-blue" };
    if (score >= 65) return { label: "Khá", cls: "badge-soft-teal" };
    if (score >= 50) return { label: "Trung bình", cls: "badge-soft-warn" };
    if (score >= 35) return { label: "Yếu", cls: "badge-soft-danger" };
    return { label: "Kém", cls: "bg-danger" };
  }

  function renderDrlList(keepId = null) {
    const pendingCnt = drlForms.filter((f) => f.trangThaiDRL === "Chờ CVHT duyệt").length;
    document.getElementById("drl-pending-badge").textContent = pendingCnt;

    const listBox = document.getElementById("drl-list-box");
    const targetId = keepId || selectedDrl?.maPhieuDRL || drlForms[0]?.maPhieuDRL;

    listBox.innerHTML = drlForms.map((f) => {
      const isSel = f.maPhieuDRL === targetId;
      const stCls = f.trangThaiDRL === "Chờ CVHT duyệt" ? "badge-soft-warn" : f.trangThaiDRL === "Chờ CTSV chốt" ? "badge-soft-green" : "badge-soft-danger";
      const c1Tong = f.c1?.tong ?? 0;
      const c2Tong = f.c2?.tong ?? c1Tong;
      return `
        <div class="p-2 px-3 rounded-3 mb-2" style="cursor:pointer;background:${isSel ? "#EFF6FF" : "#FFFFFF"};border:${isSel ? "2px solid var(--stu-blue)" : "1px solid #E2E8F0"};" data-select-drl="${f.maPhieuDRL}">
          <div class="d-flex justify-content-between align-items-center">
            <strong style="color:var(--stu-navy);font-size:13px;">${U.escapeHtml(f.maSV)} • ${U.escapeHtml(f.hoTen)}</strong>
            <span class="badge ${stCls}" style="font-size:10px;">${U.escapeHtml(f.trangThaiDRL)}</span>
          </div>
          <div style="font-size:11.5px;color:var(--stu-muted);">Cấp 1 SV: <strong>${c1Tong}đ</strong> • Cấp 2 CVHT: <strong class="text-primary">${c2Tong}đ</strong> • Trừ M2: -${f.diemTruMuc2 ?? 0}đ</div>
        </div>`;
    }).join("");

    listBox.querySelectorAll("[data-select-drl]").forEach((el) => {
      el.addEventListener("click", () => {
        selectedDrl = drlForms.find((f) => f.maPhieuDRL === Number(el.dataset.selectDrl));
        renderDrlList(selectedDrl.maPhieuDRL);
      });
    });

    selectedDrl = drlForms.find((f) => f.maPhieuDRL === targetId) || drlForms[0];
    if (selectedDrl) renderDrlDetail();
  }

  function renderDrlDetail() {
    const f = selectedDrl;
    const editable = f.trangThaiDRL === "Chờ CVHT duyệt";
    const c1 = f.c1 || { m1: 0, m2: 0, m3: 0, m4: 0, m5: 0, tong: 0 };
    const c2 = f.c2 || c1;
    document.getElementById("drl-detail-header").innerHTML = `
      <div>
        <span class="badge badge-soft-blue me-2">#${f.maPhieuDRL}</span>
        <strong style="color:var(--stu-navy);">${U.escapeHtml(f.hoTen)} (${U.escapeHtml(f.maSV)})</strong>
        <span class="badge badge-soft-slate ms-2">GPA kỳ: ${Number(f.gpaKy ?? 0).toFixed(2)}</span>
      </div>
      <span class="badge ${editable ? "badge-soft-warn" : "badge-soft-green"} py-2 px-3">${U.escapeHtml(f.trangThaiDRL)}</span>`;

    const m2Details = `SHCD: ${f.kqSHCD ? "Đạt (0)" : "Vắng (-10đ)"} • Khám SK: ${f.kqKhamSK ? "Đạt (0)" : "Thiếu (-5đ)"} • Cư trú: ${f.trangThaiCuTru === "Đạt" ? "Đạt (0)" : "Thiếu (-10đ)"}`;

    document.getElementById("drl-5-tbody").innerHTML = `
      <tr>
        <td><strong>Mục 1. Ý thức tham gia học tập</strong><div style="font-size:11px;color:var(--stu-muted);">SV tự chấm – tuyệt đối KHÔNG quy đổi từ GPA.</div></td>
        <td class="text-center fw-bold">0–20</td>
        <td class="text-center fw-bold">${c1.m1 ?? 0}</td>
        <td class="text-center"><input type="number" min="0" max="20" class="form-control form-control-sm text-center fw-bold mx-auto drl-c2" id="c2-m1" style="width:68px;" value="${c2.m1 ?? c1.m1 ?? 0}" ${editable ? "" : "disabled"}></td>
      </tr>
      <tr style="background:#FFFBEB;">
        <td><strong>Mục 2. Ý thức chấp hành nội quy, quy chế</strong><div style="font-size:11px;color:#92400E;">${m2Details} (Không tự trừ trễ HP/BHYT).</div></td>
        <td class="text-center fw-bold">0–25</td>
        <td class="text-center fw-bold">${c1.m2 ?? 0}</td>
        <td class="text-center"><input type="number" min="0" max="25" class="form-control form-control-sm text-center fw-bold mx-auto drl-c2" id="c2-m2" style="width:68px;" value="${c2.m2 ?? c1.m2 ?? 0}" ${editable ? "" : "disabled"}></td>
      </tr>
      <tr style="background:#F0FDFA;">
        <td><strong>Mục 3. Hoạt động CT–XH, văn hóa, thể thao</strong><div style="font-size:11px;color:var(--stu-teal);">Cộng tự động từ sự kiện CTSV (trần tối đa 20đ).</div></td>
        <td class="text-center fw-bold">0–20</td>
        <td class="text-center fw-bold text-success">${c1.m3 ?? 0}</td>
        <td class="text-center"><input type="number" min="0" max="20" class="form-control form-control-sm text-center fw-bold mx-auto bg-light drl-c2" id="c2-m3" style="width:68px;" value="${c2.m3 ?? c1.m3 ?? 0}" readonly></td>
      </tr>
      <tr>
        <td><strong>Mục 4. Ý thức công dân trong quan hệ cộng đồng</strong></td>
        <td class="text-center fw-bold">0–25</td>
        <td class="text-center fw-bold">${c1.m4 ?? 0}</td>
        <td class="text-center"><input type="number" min="0" max="25" class="form-control form-control-sm text-center fw-bold mx-auto drl-c2" id="c2-m4" style="width:68px;" value="${c2.m4 ?? c1.m4 ?? 0}" ${editable ? "" : "disabled"}></td>
      </tr>
      <tr>
        <td><strong>Mục 5. Công tác cán bộ lớp, đoàn thể &amp; thành tích</strong><div style="font-size:11px;color:var(--stu-muted);">Minh chứng: ${f.minhChungM5 ? `<span class="text-primary fw-semibold">${U.escapeHtml(f.minhChungM5)}</span>` : "Không đính kèm"}</div></td>
        <td class="text-center fw-bold">0–10</td>
        <td class="text-center fw-bold">${c1.m5 ?? 0}</td>
        <td class="text-center"><input type="number" min="0" max="10" class="form-control form-control-sm text-center fw-bold mx-auto drl-c2" id="c2-m5" style="width:68px;" value="${c2.m5 ?? c1.m5 ?? 0}" ${editable ? "" : "disabled"}></td>
      </tr>
      <tr style="background:#EFF6FF;">
        <td class="fw-bold" style="color:var(--stu-navy);">TỔNG ĐIỂM RÈN LUYỆN &amp; DỰ KIẾN XẾP LOẠI (6 MỨC)</td>
        <td class="text-center fw-bold">100</td>
        <td class="text-center fw-bold fs-6">${c1.tong ?? 0}đ</td>
        <td class="text-center"><strong class="fs-5 text-primary" id="c2-total-val">${c2.tong ?? c1.tong ?? 0}đ</strong> <span id="c2-rank-badge" class="badge ms-1"></span></td>
      </tr>`;

    document.getElementById("drl-cvht-note").value = f.ghiChuCVHT || "";
    document.getElementById("drl-cvht-note").disabled = !editable;
    document.getElementById("btn-drl-return").disabled = !editable;
    document.getElementById("btn-drl-approve").disabled = !editable;

    function recalcTotal() {
      const vals = ["c2-m1", "c2-m2", "c2-m3", "c2-m4", "c2-m5"].map((id) => Number(document.getElementById(id).value || 0));
      const sum = Math.max(0, Math.min(100, vals.reduce((a, b) => a + b, 0)));
      const rk = classifyDrl(sum);
      document.getElementById("c2-total-val").textContent = `${sum}đ`;
      const rb = document.getElementById("c2-rank-badge");
      rb.className = `badge ${rk.cls} ms-1`;
      rb.textContent = rk.label;
    }
    document.querySelectorAll(".drl-c2").forEach((inp) => inp.addEventListener("input", recalcTotal));
    recalcTotal();
  }

  async function submitDrlDecision(action) {
    if (!selectedDrl) return;
    const payload = {
      action,
      m1: Number(document.getElementById("c2-m1").value),
      m2: Number(document.getElementById("c2-m2").value),
      m3: Number(document.getElementById("c2-m3").value),
      m4: Number(document.getElementById("c2-m4").value),
      m5: Number(document.getElementById("c2-m5").value),
      lyDo: document.getElementById("drl-cvht-note").value
    };
    const res = await API.post(`/drl/${selectedDrl.maPhieuDRL}/cvht-decide`, payload);
    if (!res.success) { U.showToast(res.message, "danger", "Thông báo"); return; }
    U.showToast(res.message, action === "APPROVE_CLASS" ? "success" : "warn", "Đã cập nhật");
    await loadAdvisorData();
  }

  document.getElementById("btn-drl-return").addEventListener("click", () => submitDrlDecision("RETURN_TO_STUDENT"));
  document.getElementById("btn-drl-approve").addEventListener("click", () => submitDrlDecision("APPROVE_CLASS"));
  document.getElementById("cvht-class-select").addEventListener("change", loadStudentsForSelectedClass);
  document.getElementById("cvht-status-filter").addEventListener("change", renderStudentTable);
  document.getElementById("cvht-search").addEventListener("input", renderStudentTable);

  await loadAdvisorData();
});
