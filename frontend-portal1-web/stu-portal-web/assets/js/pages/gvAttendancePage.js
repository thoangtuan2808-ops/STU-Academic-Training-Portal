document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_GIANGVIEN", "ROLE_CVHT"] });
  if (!user) return;
  window.STU.Layout.renderShell("gv-attendance", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  let classes = [];
  let currentClass = null;

  async function loadClasses(keepMaLHP = null) {
    const res = await API.get("/lecturer/classes");
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    classes = res.data || [];
    const sel = document.getElementById("att-lhp-select");
    const urlLhp = new URLSearchParams(window.location.search).get("lhp");
    const target = keepMaLHP || urlLhp || classes[0]?.maLHP;

    sel.innerHTML = classes.map((c) => `<option value="${c.maLHP}">${c.maLHP} – ${c.tenMonHoc} (${c.trangThaiLHP})</option>`).join("");
    if (target && classes.some((c) => c.maLHP === target)) sel.value = target;
    selectClass(sel.value);
  }

  function calcStats(row, cls) {
    const totalLate = row.priorLate + (row.currentStatus === "Đi trễ" ? 1 : 0);
    const convertedSessions = Math.floor(totalLate / 2); // 02 trễ = 01 vắng KP
    const currentAbsentTiet = row.currentStatus === "Vắng không phép" ? cls.soTietBuoi : 0;
    const totalAbsentTiet = row.priorAbsentUnexcusedTiet + currentAbsentTiet + (convertedSessions * cls.soTietBuoi);
    const pct = (totalAbsentTiet / Math.max(1, cls.tongSoTiet || 45)) * 100;
    return { totalLate, convertedSessions, totalAbsentTiet, pct, isBanWarning: pct > 20.0 };
  }

  function selectClass(maLHP) {
    currentClass = classes.find((c) => c.maLHP === maLHP);
    if (!currentClass) return;

    const locked = currentClass.coKhoaDiemDanhCuoi || currentClass.trangThaiLHP !== "Đang học";
    document.getElementById("att-meta-tiet").value = `${currentClass.soTietBuoi} tiết / tổng ${currentClass.tongSoTiet} tiết`;
    document.getElementById("att-state-badge").className = `badge ${locked ? "badge-soft-warn" : "badge-soft-green"} py-2 px-3`;
    document.getElementById("att-state-badge").innerHTML = locked
      ? `<i class="bi bi-lock-fill me-1"></i>Đã khóa điểm danh (${U.escapeHtml(currentClass.trangThaiLHP)})`
      : `<i class="bi bi-unlock-fill me-1"></i>Đang học (Mở điểm danh)`;

    document.getElementById("btn-att-save").disabled = locked;
    document.getElementById("btn-att-lock").disabled = locked;
    renderRoster();
  }

  function renderRoster() {
    const cls = currentClass;
    const locked = cls.coKhoaDiemDanhCuoi || cls.trangThaiLHP !== "Đang học";
    const statuses = [
      { val: "Có mặt",          lbl: "Có mặt",  activeCls: "active-present" },
      { val: "Đi trễ",          lbl: "Đi trễ",  activeCls: "active-late" },
      { val: "Vắng có phép",    lbl: "Vắng CP", activeCls: "active-excused" },
      { val: "Vắng không phép", lbl: "Vắng KP", activeCls: "active-absent" }
    ];

    let cntPresent = 0, cntLate = 0, cntExc = 0, cntAbs = 0, cntWarn = 0;

    // Desktop table
    const tbody = document.getElementById("att-tbody");
    // Mobile cards
    const mobBox = document.getElementById("att-mobile-cards");

    let tableHtml = "";
    let mobHtml = "";

    cls.roster.forEach((row, idx) => {
      if (row.currentStatus === "Có mặt") cntPresent++;
      else if (row.currentStatus === "Đi trễ") cntLate++;
      else if (row.currentStatus === "Vắng có phép") cntExc++;
      else cntAbs++;

      const st = calcStats(row, cls);
      if (st.isBanWarning) cntWarn++;

      const pillsHtml = statuses.map((opt) => `
        <button type="button" class="att-pill ${row.currentStatus === opt.val ? opt.activeCls : ""}"
                data-madk="${row.maDK_KQHT}" data-status="${opt.val}" ${locked ? "disabled" : ""}>
          ${opt.lbl}
        </button>`).join(" ");

      const pctBadge = st.isBanWarning
        ? `<span class="badge bg-danger">${st.pct.toFixed(1)}% – CẢNH BÁO CẤM THI</span>`
        : st.pct >= 18.0
          ? `<span class="badge badge-soft-warn">${st.pct.toFixed(1)}% (Sát biên)</span>`
          : `<span class="badge badge-soft-green">${st.pct.toFixed(1)}%</span>`;

      tableHtml += `
        <tr ${st.isBanWarning ? 'style="background:#FEF2F2;"' : ""}>
          <td class="text-center fw-bold ${st.isBanWarning ? "text-danger" : ""}">${idx + 1}</td>
          <td><strong class="${st.isBanWarning ? "text-danger" : ""}" style="${st.isBanWarning ? "" : "color:var(--stu-navy);"}">${U.escapeHtml(row.maSV)}</strong></td>
          <td class="fw-semibold ${st.isBanWarning ? "text-danger" : ""}">${U.escapeHtml(row.hoTen)}<div style="font-size:11px;color:var(--stu-muted);">${U.escapeHtml(row.maLopHC)}</div></td>
          <td class="text-center"><div class="d-flex justify-content-center flex-wrap gap-1">${pillsHtml}</div></td>
          <td class="text-center">${st.totalLate} lần <span class="text-muted">(+${st.convertedSessions} buổi KP)</span></td>
          <td class="text-center fw-semibold ${st.isBanWarning ? "text-danger" : ""}">${st.totalAbsentTiet} / ${cls.tongSoTiet}</td>
          <td class="text-center">${pctBadge}</td>
        </tr>`;

      mobHtml += `
        <div class="stu-card p-3 mb-2" style="${st.isBanWarning ? "background:#FEF2F2;border:1.5px solid #DC2626;" : ""}">
          <div class="d-flex justify-content-between align-items-start mb-2">
            <div>
              <strong class="${st.isBanWarning ? "text-danger" : ""}" style="${st.isBanWarning ? "" : "color:var(--stu-navy);"}">${idx + 1}. ${U.escapeHtml(row.hoTen)}</strong>
              <div style="font-size:11.5px;color:var(--stu-muted);">${U.escapeHtml(row.maSV)} • Trễ: ${st.totalLate} (+${st.convertedSessions} KP) • Vắng: ${st.totalAbsentTiet}/${cls.tongSoTiet}t</div>
            </div>
            ${pctBadge}
          </div>
          <div class="d-flex gap-1">${pillsHtml.replaceAll('class="att-pill', 'class="att-pill flex-fill text-center')}</div>
        </div>`;
    });

    tbody.innerHTML = tableHtml;
    mobBox.innerHTML = mobHtml;

    document.getElementById("att-counters").innerHTML = `
      <span class="badge badge-soft-green">Có mặt: ${cntPresent}</span>
      <span class="badge badge-soft-warn">Đi trễ: ${cntLate}</span>
      <span class="badge badge-soft-blue">Vắng CP: ${cntExc}</span>
      <span class="badge badge-soft-danger">Vắng KP: ${cntAbs} (${cntWarn} SV &gt; 20%)</span>`;

    document.querySelectorAll(".att-pill[data-madk]").forEach((btn) => {
      btn.addEventListener("click", () => {
        if (locked) return;
        const row = cls.roster.find((r) => r.maDK_KQHT === Number(btn.dataset.madk));
        if (row) {
          row.currentStatus = btn.dataset.status;
          renderRoster();
        }
      });
    });
  }

  document.getElementById("att-lhp-select").addEventListener("change", (e) => selectClass(e.target.value));

  document.getElementById("btn-att-save").addEventListener("click", async () => {
    const items = currentClass.roster.map((r) => ({ maDK_KQHT: r.maDK_KQHT, trangThaiChuyenCan: r.currentStatus }));
    const res = await API.post(`/course-sections/${currentClass.maLHP}/attendance`, { items });
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    U.showToast(res.message, "success", "Đã lưu điểm danh");
  });

  document.getElementById("btn-att-lock").addEventListener("click", async () => {
    if (!confirm(`Xác nhận KHÓA ĐIỂM DANH BUỔI CUỐI lớp ${currentClass.maLHP}? Sau khi khóa, lớp sẽ tự động chuyển sang trạng thái "Chờ điểm thi" và không thể sửa điểm danh.`)) return;
    // Save current choices first; abort lock if saving attendance fails
    const items = currentClass.roster.map((r) => ({ maDK_KQHT: r.maDK_KQHT, trangThaiChuyenCan: r.currentStatus }));
    const saveRes = await API.post(`/course-sections/${currentClass.maLHP}/attendance`, { items });
    if (!saveRes.success) { U.showToast(saveRes.message, "danger"); return; }
    const res = await API.post(`/course-sections/${currentClass.maLHP}/attendance/lock`);
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    U.showToast(res.message, "success", "Đã khóa điểm danh");
    await loadClasses(currentClass.maLHP);
  });

  await loadClasses();
});
