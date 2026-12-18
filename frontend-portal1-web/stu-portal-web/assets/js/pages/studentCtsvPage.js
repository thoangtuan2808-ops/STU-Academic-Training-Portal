document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_SINHVIEN"] });
  if (!user) return;
  window.STU.Layout.renderShell("student-ctsv", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  const EDITABLE_LEVEL1_STATUSES = new Set([
    "Khởi tạo sàn 70đ",
    "SV đang chấm",
    "Sinh viên đang chấm"
  ]);

  let ctsvData = null;
  let selectedFilter = "ALL";
  let activeEditableForm = null;

  function classifyDrl(score) {
    const s = Number(score);
    if (Number.isNaN(s)) return { label: "Chưa xếp loại", cls: "badge-soft-slate" };
    if (s >= 90) return { label: "Xuất sắc", cls: "badge-soft-green" };
    if (s >= 80) return { label: "Tốt", cls: "badge-soft-blue" };
    if (s >= 65) return { label: "Khá", cls: "badge-soft-teal" };
    if (s >= 50) return { label: "Trung bình", cls: "badge-soft-warn" };
    if (s >= 35) return { label: "Yếu", cls: "badge-soft-danger" };
    return { label: "Kém", cls: "bg-danger text-white" };
  }

  function rankBadgeClass(rank) {
    switch (rank) {
      case "Xuất sắc": return "badge-soft-green";
      case "Tốt": return "badge-soft-blue";
      case "Khá": return "badge-soft-teal";
      case "Trung bình": return "badge-soft-warn";
      case "Yếu": return "badge-soft-danger";
      case "Kém": return "bg-danger text-white";
      default: return "badge-soft-slate";
    }
  }

  function drlStatusBadgeClass(status) {
    if (status === "Đã chốt cấp Trường") return "badge-soft-green";
    if (status === "Chờ CTSV chốt") return "badge-soft-teal";
    if (status === "Chờ CVHT duyệt") return "badge-soft-warn";
    if (EDITABLE_LEVEL1_STATUSES.has(status)) return "badge-soft-blue";
    return "badge-soft-slate";
  }

  function isEditableLevel1(form) {
    return !!(form && EDITABLE_LEVEL1_STATUSES.has(form.trangThaiDRL));
  }

  function getHistoryList() {
    if (Array.isArray(ctsvData?.drlHistory) && ctsvData.drlHistory.length) {
      return ctsvData.drlHistory;
    }
    const single = ctsvData?.currentDrl || ctsvData?.drlForm || ctsvData?.drl;
    return single ? [single] : [];
  }

  function getSummaryObject(history) {
    if (ctsvData?.drlSummary) return ctsvData.drlSummary;
    const locked = history.filter((h) => h.trangThaiDRL === "Đã chốt cấp Trường");
    const avg = locked.length
      ? locked.reduce((acc, h) => acc + Number(h.tongDiem ?? h.diemCap3_CTSV ?? 0), 0) / locked.length
      : 0;
    return {
      totalSemesters: history.length,
      lockedSemesters: locked.length,
      averageDrl: locked.length ? Number(avg.toFixed(2)) : 0,
      overallRank: locked.length ? classifyDrl(avg).label : "Chưa xếp loại",
      totalCtxhDays: Number(ctsvData?.tongNgayCTXH || 0)
    };
  }

  async function loadCtsv(maHocKyParam = null) {
    const query = maHocKyParam ? `?maHocKy=${encodeURIComponent(maHocKyParam)}` : "";
    const res = await API.get(`/students/me/ctsv${query}`);
    if (!res.success) {
      U.showToast(res.message, "danger");
      return;
    }
    ctsvData = res.data || {};
    populateSemesterFilter();
    renderTopSummaryKpis();
    renderDrlArea();
    renderComplianceAndResidence();
    renderActivities();
  }

  function populateSemesterFilter() {
    const history = getHistoryList();
    const sel = document.getElementById("drl-sem-filter");
    const options = [
      `<option value="ALL">Tất cả học kỳ (Cả khóa — ${history.length} kỳ)</option>`,
      ...history.map((h) => {
        const label = `${h.maHocKy}${h.namHoc ? ` (${h.namHoc})` : ""} — ${h.trangThaiDRL || ""}`;
        return `<option value="${U.escapeHtml(h.maHocKy)}">${U.escapeHtml(label)}</option>`;
      })
    ];
    sel.innerHTML = options.join("");
    if (selectedFilter !== "ALL" && !history.some((h) => h.maHocKy === selectedFilter)) {
      selectedFilter = "ALL";
    }
    sel.value = selectedFilter;
  }

  function renderTopSummaryKpis() {
    const history = getHistoryList();
    const summary = getSummaryObject(history);
    const avgVal = Number(summary.averageDrl || 0);
    const rank = summary.overallRank || "Chưa xếp loại";

    document.getElementById("sv-kpi-avg-drl").textContent = `${avgVal.toFixed(2)}đ`;
    document.getElementById("sv-kpi-overall-rank").innerHTML =
      `<span class="badge ${rankBadgeClass(rank)} px-3 py-2" style="font-size:13.5px;">${U.escapeHtml(rank)}</span>`;
    document.getElementById("sv-kpi-locked-sems").textContent =
      `${summary.lockedSemesters ?? 0} / ${summary.totalSemesters ?? history.length} kỳ`;
    document.getElementById("sv-ctsv-ctxh").textContent =
      `${Number(summary.totalCtxhDays ?? ctsvData.tongNgayCTXH ?? 0).toFixed(1)} ngày`;
  }

  function renderDrlArea() {
    const history = getHistoryList();
    const allView = document.getElementById("sv-drl-all-view");
    const roView = document.getElementById("sv-drl-readonly-view");
    const editCard = document.getElementById("sv-drl-editable-card");
    const backBtn = document.getElementById("btn-drl-back-all");
    const jumpOpenBtn = document.getElementById("btn-drl-jump-open");

    const openLevel1Item = history.find((h) => isEditableLevel1(h))
      || (isEditableLevel1(ctsvData.drlForm) ? ctsvData.drlForm : null);

    if (selectedFilter === "ALL") {
      allView.classList.remove("d-none");
      roView.classList.add("d-none");
      backBtn.classList.add("d-none");
      renderHistoryTable(history);

      if (openLevel1Item) {
        jumpOpenBtn.classList.remove("d-none");
        jumpOpenBtn.dataset.maHk = openLevel1Item.maHocKy;
        // Also display the active semester's Level 1 self-scoring form directly underneath
        const formToEdit = (ctsvData.drlForm && ctsvData.drlForm.maHocKy === openLevel1Item.maHocKy)
          ? ctsvData.drlForm
          : openLevel1Item;
        activeEditableForm = formToEdit;
        editCard.classList.remove("d-none");
        renderEditableDrlForm(formToEdit);
      } else {
        jumpOpenBtn.classList.add("d-none");
        activeEditableForm = null;
        editCard.classList.add("d-none");
      }
      return;
    }

    // Specific semester selected
    allView.classList.add("d-none");
    backBtn.classList.remove("d-none");
    jumpOpenBtn.classList.add("d-none");

    const form = (ctsvData.drlForm && ctsvData.drlForm.maHocKy === selectedFilter)
      ? ctsvData.drlForm
      : history.find((h) => h.maHocKy === selectedFilter);

    if (!form) {
      roView.classList.remove("d-none");
      editCard.classList.add("d-none");
      document.getElementById("sv-ro-title").textContent = `Học kỳ ${selectedFilter}`;
      document.getElementById("sv-ro-subtitle").textContent = "Chưa có phiếu Điểm rèn luyện trong học kỳ này.";
      document.getElementById("sv-ro-tbody").innerHTML =
        `<tr><td colspan="5" class="text-center text-muted py-4">Không tìm thấy dữ liệu phiếu ĐRL.</td></tr>`;
      return;
    }

    if (isEditableLevel1(form)) {
      roView.classList.add("d-none");
      editCard.classList.remove("d-none");
      activeEditableForm = form;
      renderEditableDrlForm(form);
    } else {
      roView.classList.remove("d-none");
      editCard.classList.add("d-none");
      activeEditableForm = null;
      renderReadOnlyDrlDetail(form);
    }
  }

  function renderHistoryTable(history) {
    const tbody = document.getElementById("sv-drl-history-tbody");
    if (!history.length) {
      tbody.innerHTML = `<tr><td colspan="8" class="text-center text-muted py-4">Chưa có phiếu Điểm rèn luyện nào được khởi tạo.</td></tr>`;
      return;
    }
    tbody.innerHTML = history.map((h) => {
      const tong = h.tongDiem ?? h.diemCap3_CTSV ?? h.diemCap2_CVHT ?? h.diemCap1_SV ?? h.diemSan ?? 70;
      const locked = h.trangThaiDRL === "Đã chốt cấp Trường";
      const editable = isEditableLevel1(h);
      const rankLabel = (h.xepLoai && h.xepLoai !== "—")
        ? h.xepLoai
        : (locked ? classifyDrl(tong).label : "Chưa chốt");
      const truM2 = Number(h.diemTruMuc2 || 0);
      const congM3 = Number(h.diemCongMuc3 || 0);
      const btnLabel = editable ? "Tự chấm C1" : "Xem chi tiết";
      const btnCls = editable ? "btn-stu-navy" : "btn-outline-primary";
      return `
        <tr>
          <td>
            <strong style="color:var(--stu-navy);">${U.escapeHtml(h.maHocKy)}</strong>
            <div style="font-size:11px;color:var(--stu-muted);">${U.escapeHtml(h.tenHocKy || h.namHoc || "")}</div>
          </td>
          <td class="text-center fw-semibold">${Number(h.diemSan ?? 70)}đ</td>
          <td class="text-center ${truM2 > 0 ? "text-danger fw-bold" : "text-muted"}">${truM2 > 0 ? `-${truM2}đ` : "0đ"}</td>
          <td class="text-center ${congM3 > 0 ? "text-success fw-bold" : "text-muted"}">${congM3 > 0 ? `+${congM3}đ` : "0đ"}</td>
          <td class="text-center fw-bold fs-6" style="color:var(--stu-navy);">${tong}đ</td>
          <td class="text-center"><span class="badge ${rankBadgeClass(rankLabel)}">${U.escapeHtml(rankLabel)}</span></td>
          <td class="text-center">
            <span class="badge ${drlStatusBadgeClass(h.trangThaiDRL)}">${U.escapeHtml(h.trangThaiDRL || "—")}</span>
            ${h.ngayChot ? `<div style="font-size:10.5px;color:var(--stu-muted);">Chốt: ${U.formatDateVn(h.ngayChot)}</div>` : ""}
          </td>
          <td class="text-center">
            <button type="button" class="btn btn-sm ${btnCls} py-1 px-2 fw-semibold" style="font-size:11.5px;" data-drl-detail="${U.escapeHtml(h.maHocKy)}">
              <i class="bi ${editable ? "bi-pencil-square" : "bi-eye"} me-1"></i>${btnLabel}
            </button>
          </td>
        </tr>`;
    }).join("");

    tbody.querySelectorAll("[data-drl-detail]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        selectedFilter = btn.dataset.drlDetail;
        await loadCtsv(selectedFilter);
      });
    });
  }

  function renderReadOnlyDrlDetail(f) {
    const tong = f.tongDiem ?? f.diemCap3_CTSV ?? f.diemCap2_CVHT ?? f.diemCap1_SV ?? f.diemSan ?? 70;
    const rankLabel = (f.xepLoai && f.xepLoai !== "—")
      ? f.xepLoai
      : (f.trangThaiDRL === "Đã chốt cấp Trường" ? classifyDrl(tong).label : `${classifyDrl(tong).label} (dự kiến)`);

    document.getElementById("sv-ro-title").textContent =
      `Phiếu Điểm rèn luyện ${f.maHocKy}${f.tenHocKy ? ` — ${f.tenHocKy}` : ""}`;
    document.getElementById("sv-ro-subtitle").textContent = f.ngayChot
      ? `Ngày chốt cấp Trường: ${U.formatDateVn(f.ngayChot)} • Chế độ xem chỉ đọc`
      : `Trạng thái xử lý: ${f.trangThaiDRL} • Phiếu đang khóa chỉnh sửa ở Cấp 1`;

    const badge = document.getElementById("sv-ro-status-badge");
    badge.textContent = f.trangThaiDRL || "—";
    badge.className = `badge py-2 px-3 ${drlStatusBadgeClass(f.trangThaiDRL)}`;

    document.getElementById("sv-ro-san").textContent = `${f.diemSan ?? 70}đ`;
    const truM2 = Number(f.diemTruMuc2 || 0);
    document.getElementById("sv-ro-trum2").textContent = truM2 > 0 ? `-${truM2}đ` : "0đ";
    document.getElementById("sv-ro-congm3").textContent = `${Number(f.diemCongMuc3 || 0)} / 20đ`;
    document.getElementById("sv-ro-total").innerHTML =
      `<span style="color:var(--stu-navy);">${tong}đ</span> <span class="badge ${rankBadgeClass(rankLabel)} ms-1">${U.escapeHtml(rankLabel)}</span>`;

    const hasBreakdown = f.hasCriteriaBreakdown !== false && (
      f.muc1 != null || (f.chiTietDiem && (f.chiTietDiem.c1 || f.chiTietDiem.c2 || f.chiTietDiem.c3))
    );
    document.getElementById("sv-ro-migrated-note").classList.toggle("d-none", hasBreakdown);

    const noteBox = document.getElementById("sv-ro-note-box");
    if (f.ghiChuCVHT) {
      noteBox.classList.remove("d-none");
      document.getElementById("sv-ro-note-text").textContent = f.ghiChuCVHT;
    } else {
      noteBox.classList.add("d-none");
    }

    const c1 = hasBreakdown ? (f.chiTietDiem?.c1 || f.c1 || null) : null;
    const c2 = hasBreakdown ? (f.chiTietDiem?.c2 || f.c2 || null) : null;
    const c3 = hasBreakdown ? (f.chiTietDiem?.c3 || f.c3 || null) : null;
    const valOrDash = (obj, key) => (obj && obj[key] != null ? `${obj[key]}đ` : "—");
    const maxM2 = Math.max(0, 25 - truM2);
    const m2Details = `SHCD: ${f.kqSHCD ? "Đạt (0)" : "Vắng (-10đ)"} • Khám SK: ${f.kqKhamSK ? "Đạt (0)" : "Thiếu (-5đ)"} • Cư trú: ${f.trangThaiCuTru === "Đạt" ? "Đạt (0)" : "Chưa khai báo"}`;

    const criteriaRows = [
      { title: "Mục 1. Ý thức tham gia học tập", sub: "Tự đánh giá độc lập GPA", range: "0 – 20", key: "m1" },
      { title: "Mục 2. Ý thức chấp hành nội quy, quy chế", sub: m2Details, range: `0 – ${maxM2}`, key: "m2" },
      { title: "Mục 3. Hoạt động chính trị, xã hội, văn hóa, thể thao", sub: `Điểm cộng hoạt động CTSV: +${Number(f.diemCongMuc3 || 0)}đ`, range: "0 – 20", key: "m3" },
      { title: "Mục 4. Ý thức công dân trong quan hệ cộng đồng", sub: "Chấp hành pháp luật và đóng góp cộng đồng", range: "0 – 25", key: "m4" },
      { title: "Mục 5. Công tác cán bộ lớp, đoàn thể & thành tích đặc biệt", sub: f.minhChungM5 ? `Minh chứng: ${f.minhChungM5}` : "Ban cán sự, Đoàn – Hội hoặc khen thưởng", range: "0 – 10", key: "m5" }
    ];

    document.getElementById("sv-ro-tbody").innerHTML = criteriaRows.map((r) => `
      <tr>
        <td>
          <strong>${r.title}</strong>
          <div style="font-size:11.5px;color:var(--stu-muted);">${U.escapeHtml(r.sub)}</div>
        </td>
        <td class="text-center fw-semibold">${r.range}</td>
        <td class="text-center fw-semibold">${valOrDash(c1, r.key)}</td>
        <td class="text-center fw-semibold">${valOrDash(c2, r.key)}</td>
        <td class="text-center fw-semibold">${valOrDash(c3, r.key)}</td>
      </tr>`).join("") + `
      <tr style="background:#EFF6FF;">
        <td class="fw-bold" style="color:var(--stu-navy);">TỔNG ĐIỂM RÈN LUYỆN HỌC KỲ ${U.escapeHtml(f.maHocKy)}</td>
        <td class="text-center fw-bold">100</td>
        <td class="text-center fw-bold text-primary">${f.diemCap1_SV != null ? `${f.diemCap1_SV}đ` : "—"}</td>
        <td class="text-center fw-bold text-teal">${f.diemCap2_CVHT != null ? `${f.diemCap2_CVHT}đ` : "—"}</td>
        <td class="text-center fw-bold fs-5 text-success">${f.diemCap3_CTSV != null ? `${f.diemCap3_CTSV}đ` : "Chưa chốt"}</td>
      </tr>`;
  }

  function renderEditableDrlForm(f) {
    if (!f) return;
    const editable = isEditableLevel1(f);
    document.getElementById("sv-edit-card-title").textContent =
      `Phiếu Tự đánh giá Điểm rèn luyện Cấp 1 — Học kỳ ${f.maHocKy}`;
    document.getElementById("sv-edit-card-sub").textContent =
      `${f.tenHocKy || ""} • Hạn tự chấm Cấp 1: ${U.formatDateVn(ctsvData.hanChamCap1)}`;

    document.getElementById("sv-ctsv-san").textContent = `${f.diemSan ?? 70}đ`;
    document.getElementById("sv-ctsv-trum2").textContent = f.diemTruMuc2 > 0 ? `-${f.diemTruMuc2}đ` : "0đ";
    const m3Val = Number(f.diemCongMuc3 ?? ctsvData.diemCongMuc3 ?? 0);
    document.getElementById("sv-ctsv-m3").textContent = `${m3Val} / 20đ`;

    const stBadge = document.getElementById("sv-drl-status");
    stBadge.textContent = f.trangThaiDRL;
    stBadge.className = `badge py-2 px-3 ${drlStatusBadgeClass(f.trangThaiDRL)}`;

    const retAlert = document.getElementById("sv-drl-return-alert");
    if (editable && f.ghiChuCVHT) {
      retAlert.classList.remove("d-none");
      document.getElementById("sv-drl-return-msg").textContent = f.ghiChuCVHT;
    } else {
      retAlert.classList.add("d-none");
    }

    const truM2 = Number(f.diemTruMuc2 || 0);
    const maxM2 = Math.max(0, 25 - truM2);
    const m2Details = `SHCD: ${f.kqSHCD ? "Đạt (0)" : "Vắng (-10đ)"} • Khám SK: ${f.kqKhamSK ? "Đạt (0)" : "Thiếu (-5đ)"} • Cư trú: ${f.trangThaiCuTru === "Đạt" ? "Đạt (0)" : "Chưa khai báo (-10đ nếu quá hạn)"}`;

    const c1 = f.c1 || { m1: 15, m2: maxM2, m3: m3Val, m4: 20, m5: 0, tong: f.diemSan ?? 70 };
    const c2 = f.c2 || null;

    document.getElementById("sv-drl-tbody").innerHTML = `
      <tr>
        <td><strong>Mục 1. Ý thức tham gia học tập</strong><div style="font-size:11.5px;color:var(--stu-muted);">SV tự chấm độc lập GPA (CPA hiện tại: ${Number(f.gpaKy ?? 0).toFixed(2)} – KHÔNG quy đổi từ GPA).</div></td>
        <td class="text-center fw-bold">0 – 20</td>
        <td class="text-center"><input type="number" min="0" max="20" class="form-control form-control-sm text-center fw-bold mx-auto sv-drl-inp" id="sv-m1" style="width:74px;" value="${c1.m1 ?? 15}" ${editable ? "" : "disabled"}></td>
        <td class="text-center fw-semibold">${!c2 ? "—" : (c2.m1 ?? "—")}</td>
      </tr>
      <tr style="background:#FFFBEB;">
        <td><strong>Mục 2. Ý thức chấp hành nội quy, quy chế</strong><div style="font-size:11.5px;color:#92400E;">${m2Details} → Tối đa được chấm: <strong>${maxM2}đ</strong> (đóng trễ HP/BHYT không bị tự trừ).</div></td>
        <td class="text-center fw-bold">0 – ${maxM2}</td>
        <td class="text-center"><input type="number" min="0" max="${maxM2}" class="form-control form-control-sm text-center fw-bold mx-auto sv-drl-inp" id="sv-m2" style="width:74px;" value="${Math.min(c1.m2 ?? maxM2, maxM2)}" ${editable ? "" : "disabled"}></td>
        <td class="text-center fw-semibold">${!c2 ? "—" : (c2.m2 ?? "—")}</td>
      </tr>
      <tr style="background:#F0FDFA;">
        <td><strong>Mục 3. Hoạt động chính trị, xã hội, văn hóa, thể thao</strong><div style="font-size:11.5px;color:var(--stu-teal);">Cộng tự động từ sự kiện Phòng CTSV (trần tối đa 20đ, khóa chỉnh tay ở Cấp 1).</div></td>
        <td class="text-center fw-bold">0 – 20</td>
        <td class="text-center"><input type="number" class="form-control form-control-sm text-center fw-bold mx-auto bg-light" id="sv-m3" style="width:74px;" value="${m3Val}" readonly></td>
        <td class="text-center fw-semibold">${!c2 ? "—" : (c2.m3 ?? "—")}</td>
      </tr>
      <tr>
        <td><strong>Mục 4. Ý thức công dân trong quan hệ cộng đồng</strong><div style="font-size:11.5px;color:var(--stu-muted);">Chấp hành pháp luật nơi cư trú và tham gia hoạt động cộng đồng.</div></td>
        <td class="text-center fw-bold">0 – 25</td>
        <td class="text-center"><input type="number" min="0" max="25" class="form-control form-control-sm text-center fw-bold mx-auto sv-drl-inp" id="sv-m4" style="width:74px;" value="${c1.m4 ?? 20}" ${editable ? "" : "disabled"}></td>
        <td class="text-center fw-semibold">${!c2 ? "—" : (c2.m4 ?? "—")}</td>
      </tr>
      <tr>
        <td><strong>Mục 5. Công tác cán bộ lớp, đoàn thể &amp; thành tích đặc biệt</strong><div style="font-size:11.5px;color:var(--stu-muted);">Hoàn thành nhiệm vụ Ban cán sự lớp, Đoàn – Hội hoặc giấy khen.</div></td>
        <td class="text-center fw-bold">0 – 10</td>
        <td class="text-center"><input type="number" min="0" max="10" class="form-control form-control-sm text-center fw-bold mx-auto sv-drl-inp" id="sv-m5" style="width:74px;" value="${c1.m5 ?? 0}" ${editable ? "" : "disabled"}></td>
        <td class="text-center fw-semibold">${!c2 ? "—" : (c2.m5 ?? "—")}</td>
      </tr>
      <tr style="background:#EFF6FF;">
        <td class="fw-bold" style="color:var(--stu-navy);">TỔNG ĐIỂM RÈN LUYỆN (Hạn Cấp 1: ${U.formatDateVn(ctsvData.hanChamCap1)})</td>
        <td class="text-center fw-bold">100</td>
        <td class="text-center fw-bold fs-5 text-primary" id="sv-drl-sum">${c1.tong ?? 70}đ</td>
        <td class="text-center fw-bold fs-6">${!c2 ? "Chờ C2" : `${c2.tong ?? "—"}đ`}</td>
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
    const semCode = ctsvData.maHocKy || f?.maHocKy || "—";
    const semBadge = document.getElementById("sv-compliance-sem-badge");
    if (semBadge) semBadge.textContent = semCode;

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
        <div><div class="fw-bold">3. Khai báo Nội / Ngoại trú (VNeID)</div><div style="font-size:11.5px;color:var(--stu-muted);">Hạn khai báo: ${U.formatDateVn(r?.hanKhaiBao || ctsvData.periodConfig?.hanCuTru)} • Thiếu trừ 10đ</div></div>
        <span class="badge ${r?.trangThai === "Đạt" || f?.trangThaiCuTru === "Đạt" ? "badge-soft-green" : "badge-soft-danger"}">${r?.trangThai === "Đạt" || f?.trangThaiCuTru === "Đạt" ? "Đã khai báo" : "Chưa khai báo (-10đ)"}</span>
      </div>`;

    if (r) {
      if (r.loaiCuTru) document.getElementById("res-loai").value = r.loaiCuTru;
      document.getElementById("res-status-inp").value = r.trangThai || "";
      document.getElementById("res-diachi").value = r.diaChiCuTru || "";
      if (r.anhVNeID) {
        document.getElementById("res-file-note").innerHTML = `
          <span class="text-success fw-semibold"><i class="bi bi-check-circle-fill me-1"></i>Đã lưu ảnh VNeID: ${U.escapeHtml(r.anhVNeID)} (Private Storage)</span>
          <button type="button" id="btn-view-vneid" class="btn btn-link btn-sm p-0 ms-2" style="font-size:11.5px;">Xem ảnh đã nộp</button>`;
        document.getElementById("btn-view-vneid")?.addEventListener("click", () => {
          API.downloadFile(`/files/${encodeURIComponent(r.anhVNeID)}`, r.anhVNeID, true);
        });
      }
    } else {
      document.getElementById("res-status-inp").value = f?.trangThaiCuTru || "Chưa khai báo";
      document.getElementById("res-diachi").value = f?.diaChiCuTru || "";
      document.getElementById("res-file-note").textContent = "Ảnh minh chứng được lưu trữ bảo mật, chỉ sinh viên và Phòng CTSV được xem.";
    }
  }

  function renderActivities() {
    const tbody = document.getElementById("sv-act-tbody");
    const acts = selectedFilter === "ALL" && Array.isArray(ctsvData.allActivities)
      ? ctsvData.allActivities
      : (ctsvData.activities || []);
    const scopeBadge = document.getElementById("sv-act-scope-badge");
    if (scopeBadge) {
      scopeBadge.textContent = selectedFilter === "ALL"
        ? `Toàn khóa (${acts.length} hoạt động)`
        : `Học kỳ ${selectedFilter} (${acts.length} hoạt động)`;
    }
    if (!acts.length) {
      tbody.innerHTML = `<tr><td colspan="7" class="text-center text-muted py-4">Chưa có hoạt động CTSV nào được ghi nhận.</td></tr>`;
      return;
    }
    tbody.innerHTML = acts.map((a) => `
      <tr>
        <td><span class="badge badge-soft-slate">${U.escapeHtml(a.maHocKy || ctsvData.maHocKy || "—")}</span></td>
        <td><strong style="color:var(--stu-navy);">${U.escapeHtml(a.maHoatDong)}</strong></td>
        <td class="fw-semibold">${U.escapeHtml(a.tenHoatDong)}</td>
        <td>${U.formatDateVn(a.ngayToChuc)}</td>
        <td class="text-center fw-bold text-success">+${a.diemCongM3 ?? a.diemCongMuc3 ?? 0}đ</td>
        <td class="text-center fw-bold text-primary">+${Number(a.ngayCTXH ?? a.soNgayCTXH ?? 0).toFixed(1)} ngày</td>
        <td class="text-center"><span class="badge badge-soft-green">${U.escapeHtml(a.trangThai || "Đã ghi nhận")}</span></td>
      </tr>`).join("");
  }

  async function saveDrl(isDraft) {
    const targetMaHk = activeEditableForm?.maHocKy || ctsvData?.maHocKy || null;
    const payload = {
      maHocKy: targetMaHk,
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
    await loadCtsv(selectedFilter === "ALL" ? null : selectedFilter);
  }

  document.getElementById("btn-sv-drl-draft").addEventListener("click", () => saveDrl(true));
  document.getElementById("btn-sv-drl-submit").addEventListener("click", () => saveDrl(false));

  document.getElementById("drl-sem-filter").addEventListener("change", async (e) => {
    selectedFilter = e.target.value;
    await loadCtsv(selectedFilter === "ALL" ? null : selectedFilter);
  });

  document.getElementById("btn-drl-back-all").addEventListener("click", async () => {
    selectedFilter = "ALL";
    await loadCtsv(null);
  });

  document.getElementById("btn-drl-jump-open").addEventListener("click", () => {
    const editCard = document.getElementById("sv-drl-editable-card");
    if (editCard && !editCard.classList.contains("d-none")) {
      editCard.scrollIntoView({ behavior: "smooth", block: "start" });
    }
  });

  const resForm = document.getElementById("form-sv-residence");
  resForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const file = document.getElementById("res-file").files?.[0];
    if (!file && !ctsvData?.residence?.anhVNeID) {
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
      const fd = new FormData();
      fd.append("loaiCuTru", document.getElementById("res-loai").value);
      fd.append("diaChiCuTru", document.getElementById("res-diachi").value.trim());
      const targetHk = ctsvData?.drlForm?.maHocKy || ctsvData?.maHocKy;
      if (targetHk) fd.append("maHocKy", targetHk);
      if (file) fd.append("anhVNeID", file);
      const res = await API.postForm("/students/me/residence", fd);
      if (!res.success) {
        U.showToast(res.message, "danger");
        return;
      }
      U.showToast(res.message, "success", "Đã lưu khai báo");
      await loadCtsv(selectedFilter === "ALL" ? null : selectedFilter);
    } finally {
      if (submitBtn) submitBtn.disabled = false;
    }
  });

  await loadCtsv(null);
});
