document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_GIANGVIEN", "ROLE_CVHT"] });
  if (!user) return;
  window.STU.Layout.renderShell("gv-attendance", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;

  const hasNativeTemporal = typeof globalThis.Temporal !== "undefined"
    && typeof globalThis.Temporal.PlainDate === "function";

  function pad2(n) {
    return String(n).padStart(2, "0");
  }

  function todayIso() {
    if (hasNativeTemporal && globalThis.Temporal.Now && typeof globalThis.Temporal.Now.plainDateISO === "function") {
      try {
        return globalThis.Temporal.Now.plainDateISO("Asia/Ho_Chi_Minh").toString();
      } catch (_) {
        return globalThis.Temporal.Now.plainDateISO().toString();
      }
    }
    const now = new Date();
    return `${now.getFullYear()}-${pad2(now.getMonth() + 1)}-${pad2(now.getDate())}`;
  }

  function addDaysIso(iso, deltaDays) {
    if (!iso || typeof iso !== "string") return todayIso();
    const trimmed = iso.trim().substring(0, 10);
    if (hasNativeTemporal) {
      try {
        return globalThis.Temporal.PlainDate.from(trimmed).add({ days: deltaDays }).toString();
      } catch (_) { /* fall through */ }
    }
    const m = trimmed.match(/^(\d{4})-(\d{2})-(\d{2})$/);
    if (!m) return todayIso();
    const dt = new Date(Date.UTC(Number(m[1]), Number(m[2]) - 1, Number(m[3]) + deltaDays));
    return `${dt.getUTCFullYear()}-${pad2(dt.getUTCMonth() + 1)}-${pad2(dt.getUTCDate())}`;
  }

  function formatShortDdMm(iso) {
    if (!iso || typeof iso !== "string") return "";
    const m = iso.trim().match(/^(\d{4})-(\d{2})-(\d{2})/);
    return m ? `${m[3]}/${m[2]}` : "";
  }

  let classes = [];
  let currentClass = null;
  let activeBuoi = 1;
  let activeDate = todayIso();
  let isDirty = false;
  let activeTabId = "tab-att-session";

  const tabEls = Array.from(document.querySelectorAll('[role="tab"]'));
  const panelMap = {
    "tab-att-session": document.getElementById("panel-att-session"),
    "tab-att-matrix": document.getElementById("panel-att-matrix")
  };

  function activateTab(tabId, moveFocus = false) {
    activeTabId = tabId;
    for (const tab of tabEls) {
      const selected = tab.id === tabId;
      tab.setAttribute("aria-selected", selected ? "true" : "false");
      tab.tabIndex = selected ? 0 : -1;
      const panel = panelMap[tab.id];
      if (panel) {
        if (selected) {
          panel.removeAttribute("hidden");
        } else {
          panel.setAttribute("hidden", "until-found");
        }
      }
      if (selected && moveFocus) {
        tab.focus();
      }
    }
    if (tabId === "tab-att-matrix" && currentClass) {
      renderHistoryMatrix();
    }
  }

  tabEls.forEach((tab, idx) => {
    tab.addEventListener("click", () => activateTab(tab.id));
    tab.addEventListener("keydown", (e) => {
      if (e.key === "ArrowRight" || e.key === "ArrowLeft") {
        e.preventDefault();
        const nextIdx = e.key === "ArrowRight"
          ? (idx + 1) % tabEls.length
          : (idx - 1 + tabEls.length) % tabEls.length;
        activateTab(tabEls[nextIdx].id, true);
      } else if (e.key === "Home") {
        e.preventDefault();
        activateTab(tabEls[0].id, true);
      } else if (e.key === "End") {
        e.preventDefault();
        activateTab(tabEls[tabEls.length - 1].id, true);
      }
    });
  });

  Object.entries(panelMap).forEach(([tabId, panel]) => {
    if (!panel) return;
    panel.addEventListener("beforematch", () => activateTab(tabId));
  });

  /**
   * Thu thập danh sách các buổi đã lưu trong CSDL (BuoiSo -> { buoiSo, ngayHoc, soTietBuoi })
   * từ mảng roster[].sessions của LHP.
   */
  function extractRecordedSessions(cls) {
    const map = new Map();
    for (const row of cls?.roster || []) {
      for (const s of row.sessions || []) {
        const b = Number(s.buoiSo);
        if (!Number.isFinite(b) || b < 1) continue;
        if (!map.has(b)) {
          map.set(b, {
            buoiSo: b,
            ngayHoc: s.ngayHoc ? String(s.ngayHoc).substring(0, 10) : "",
            soTietBuoi: Number(s.soTietBuoi) || Number(cls.soTietBuoi) || 3
          });
        }
      }
    }
    return Array.from(map.values()).sort((a, b) => a.buoiSo - b.buoiSo);
  }

  function suggestDateForBuoi(recorded, targetBuoi) {
    const hit = recorded.find((s) => s.buoiSo === targetBuoi);
    if (hit && hit.ngayHoc) return hit.ngayHoc;
    if (recorded.length > 0) {
      const last = recorded[recorded.length - 1];
      if (last.ngayHoc) {
        const weekDiff = targetBuoi - last.buoiSo;
        if (weekDiff !== 0) {
          return addDaysIso(last.ngayHoc, weekDiff * 7);
        }
        return last.ngayHoc;
      }
    }
    return todayIso();
  }

  /**
   * Đồng bộ trạng thái làm việc của từng sinh viên (priorLate, priorAbsentUnexcusedTiet, currentStatus)
   * theo đúng buổi đang chọn `buoiSo`, tránh cộng trùng khi chuyển tuần/buổi.
   */
  function syncRosterForBuoi(cls, buoiSo) {
    const defaultTiet = Math.max(1, Number(cls.soTietBuoi) || 3);
    for (const row of cls.roster || []) {
      if (Array.isArray(row.sessions)) {
        let priorLate = 0;
        let priorAbsTiet = 0;
        let curStatus = "Có mặt";
        let curTiet = defaultTiet;
        for (const s of row.sessions) {
          const b = Number(s.buoiSo);
          const st = String(s.trangThaiChuyenCan || "Có mặt");
          const tiet = Math.max(1, Number(s.soTietBuoi) || defaultTiet);
          if (b === buoiSo) {
            curStatus = st;
            curTiet = tiet;
          } else if (st === "Đi trễ") {
            priorLate++;
          } else if (st === "Vắng không phép") {
            priorAbsTiet += tiet;
          }
        }
        row.priorLate = priorLate;
        row.priorAbsentUnexcusedTiet = priorAbsTiet;
        row.currentStatus = curStatus;
        row._currentSessionTiet = curTiet;
      } else {
        row._currentSessionTiet = defaultTiet;
      }
    }
  }

  function calcStats(row, cls) {
    const stdTiet = Math.max(1, Number(cls.soTietBuoi) || 3);
    const curTiet = Math.max(1, Number(row._currentSessionTiet) || stdTiet);
    const totalLate = (Number(row.priorLate) || 0) + (row.currentStatus === "Đi trễ" ? 1 : 0);
    const convertedSessions = Math.floor(totalLate / 2); // 02 trễ = 01 vắng KP
    const currentAbsentTiet = row.currentStatus === "Vắng không phép" ? curTiet : 0;
    const totalAbsentTiet = (Number(row.priorAbsentUnexcusedTiet) || 0) + currentAbsentTiet + (convertedSessions * stdTiet);
    const pct = (totalAbsentTiet / Math.max(1, Number(cls.tongSoTiet) || 45)) * 100;
    return { totalLate, convertedSessions, totalAbsentTiet, pct, isBanWarning: pct > 20.0 };
  }

  function confirmDiscardIfDirty() {
    if (!isDirty) return true;
    return confirm(`Buổi ${activeBuoi} có thay đổi chưa lưu. Bạn có muốn bỏ thay đổi chưa lưu để chuyển sang mục khác không?`);
  }

  function isClassLocked(cls) {
    return Boolean(cls?.coKhoaDiemDanhCuoi || cls?.trangThaiLHP !== "Đang học");
  }

  function renderSessionControls() {
    const cls = currentClass;
    if (!cls) return;
    const locked = isClassLocked(cls);
    const recorded = extractRecordedSessions(cls);
    const maxRecorded = recorded.length ? recorded[recorded.length - 1].buoiSo : 0;
    const isRecorded = recorded.some((s) => s.buoiSo === activeBuoi);
    const plannedTotal = Math.max(1, Math.ceil((Number(cls.tongSoTiet) || 45) / Math.max(1, Number(cls.soTietBuoi) || 3)));

    // Build dropdown options: all recorded sessions + active unsaved session (if new) + "+ Mở buổi mới"
    const sel = document.getElementById("att-session-select");
    const opts = [];
    for (const s of recorded) {
      const dateTxt = s.ngayHoc ? ` (${U.formatDateVn(s.ngayHoc)})` : "";
      opts.push(`<option value="${s.buoiSo}">Tuần ${s.buoiSo} – Buổi ${s.buoiSo}${dateTxt} ✓</option>`);
    }
    if (!isRecorded) {
      opts.push(`<option value="${activeBuoi}">Tuần ${activeBuoi} – Buổi ${activeBuoi} (Chưa lưu)</option>`);
    }
    if (!locked) {
      const nextBuoi = Math.max(maxRecorded, activeBuoi) + 1;
      if (isRecorded || nextBuoi > activeBuoi) {
        opts.push(`<option value="__NEW__">+ Mở buổi mới (Tuần ${nextBuoi} – Buổi ${nextBuoi})</option>`);
      }
    }
    sel.innerHTML = opts.join("");
    sel.value = String(activeBuoi);

    const dateInput = document.getElementById("att-session-date");
    dateInput.value = activeDate;
    dateInput.disabled = locked;

    const btnNew = document.getElementById("btn-att-new-session");
    btnNew.disabled = locked;
    const nextOpenBuoi = maxRecorded + 1;
    btnNew.title = locked
      ? "Lớp đã khóa điểm danh buổi cuối"
      : `Mở buổi điểm danh tiếp theo (Buổi ${nextOpenBuoi})`;

    // Session chips strip
    document.getElementById("att-recorded-summary").innerHTML =
      `<i class="bi bi-calendar2-week text-primary me-1"></i>Đã điểm danh: <strong>${recorded.length}/${plannedTotal}</strong> buổi`;

    const chips = recorded.map((s) => {
      const isAct = s.buoiSo === activeBuoi;
      const dt = formatShortDdMm(s.ngayHoc);
      return `
        <button type="button" class="att-session-chip ${isAct ? "is-active" : ""}" data-pick-buoi="${s.buoiSo}" title="Buổi ${s.buoiSo}${s.ngayHoc ? ` – Ngày ${U.formatDateVn(s.ngayHoc)}` : ""}">
          <span>T${s.buoiSo}</span>${dt ? `<span style="opacity:0.82;">· ${dt}</span>` : ""}
        </button>`;
    });
    if (!isRecorded) {
      chips.push(`
        <button type="button" class="att-session-chip is-draft is-active" data-pick-buoi="${activeBuoi}">
          <i class="bi bi-pencil-fill"></i><span>T${activeBuoi} (Mới)</span>
        </button>`);
    }
    if (!locked && isRecorded) {
      chips.push(`
        <button type="button" class="att-session-chip is-draft" data-open-next="1" title="Tạo buổi điểm danh tuần tiếp theo">
          <i class="bi bi-plus-circle"></i><span>Buổi ${maxRecorded + 1}</span>
        </button>`);
    }
    const strip = document.getElementById("att-session-chips");
    strip.innerHTML = chips.join("");
    strip.querySelectorAll("[data-pick-buoi]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const target = Number(btn.dataset.pickBuoi);
        if (target !== activeBuoi) switchSession(target);
      });
    });
    strip.querySelectorAll("[data-open-next]").forEach((btn) => {
      btn.addEventListener("click", () => openNextSession());
    });

    // Status badges & dynamic button label
    const statusBadge = document.getElementById("att-session-status-badge");
    if (isRecorded) {
      statusBadge.className = "badge badge-soft-blue py-2 px-2";
      statusBadge.innerHTML = `<i class="bi bi-check-circle-fill me-1"></i>Buổi ${activeBuoi}: Đã lưu`;
    } else {
      statusBadge.className = "badge badge-soft-warn py-2 px-2";
      statusBadge.innerHTML = `<i class="bi bi-clock-history me-1"></i>Buổi ${activeBuoi}: Chưa lưu`;
    }

    document.getElementById("att-col-session-heading").textContent =
      `Điểm danh Tuần ${activeBuoi} – Buổi ${activeBuoi} (${U.formatDateVn(activeDate)})`;
    document.getElementById("btn-att-save-label").textContent = `Lưu điểm danh Buổi ${activeBuoi}`;
    document.getElementById("att-matrix-count").textContent = `${recorded.length} buổi`;

    const allPresentBtn = document.getElementById("btn-att-all-present");
    if (allPresentBtn) allPresentBtn.disabled = locked;
  }

  function switchSession(targetBuoi, forceSkipDirtyCheck = false) {
    if (!currentClass) return;
    if (!forceSkipDirtyCheck && !confirmDiscardIfDirty()) {
      document.getElementById("att-session-select").value = String(activeBuoi);
      return;
    }
    const recorded = extractRecordedSessions(currentClass);
    activeBuoi = Math.max(1, Number(targetBuoi) || 1);
    activeDate = suggestDateForBuoi(recorded, activeBuoi);
    isDirty = false;
    syncRosterForBuoi(currentClass, activeBuoi);
    renderSessionControls();
    renderRoster();
  }

  function openNextSession() {
    if (!currentClass || isClassLocked(currentClass)) return;
    if (!confirmDiscardIfDirty()) {
      document.getElementById("att-session-select").value = String(activeBuoi);
      return;
    }
    const recorded = extractRecordedSessions(currentClass);
    const maxRecorded = recorded.length ? recorded[recorded.length - 1].buoiSo : 0;
    const nextBuoi = maxRecorded + 1;
    activeBuoi = nextBuoi;
    activeDate = suggestDateForBuoi(recorded, nextBuoi);
    isDirty = true; // buổi mới mặc định cần lưu
    syncRosterForBuoi(currentClass, activeBuoi);
    renderSessionControls();
    renderRoster();
    activateTab("tab-att-session");
    U.showToast(`Đã mở Buổi ${nextBuoi} (ngày dự kiến ${U.formatDateVn(activeDate)}). Mặc định toàn lớp Có mặt — chỉnh các SV đi trễ/vắng rồi bấm Lưu.`, "info", `Mở Tuần ${nextBuoi} – Buổi ${nextBuoi}`);
  }

  function renderRoster() {
    const cls = currentClass;
    if (!cls) return;
    const locked = isClassLocked(cls);
    const statuses = [
      { val: "Có mặt",          lbl: "Có mặt",  activeCls: "active-present" },
      { val: "Đi trễ",          lbl: "Đi trễ",  activeCls: "active-late" },
      { val: "Vắng có phép",    lbl: "Vắng CP", activeCls: "active-excused" },
      { val: "Vắng không phép", lbl: "Vắng KP", activeCls: "active-absent" }
    ];

    let cntPresent = 0, cntLate = 0, cntExc = 0, cntAbs = 0, cntWarn = 0;

    const tbody = document.getElementById("att-tbody");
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
        if (row && row.currentStatus !== btn.dataset.status) {
          row.currentStatus = btn.dataset.status;
          isDirty = true;
          renderRoster();
        }
      });
    });
  }

  function renderHistoryMatrix() {
    const cls = currentClass;
    if (!cls) return;
    const recorded = extractRecordedSessions(cls);
    const thead = document.getElementById("att-matrix-thead");
    const tbody = document.getElementById("att-matrix-tbody");

    if (!recorded.length) {
      thead.innerHTML = "";
      tbody.innerHTML = `
        <tr>
          <td class="text-center py-4 text-muted">
            <i class="bi bi-calendar-x fs-4 d-block mb-1"></i>
            Lớp <strong>${U.escapeHtml(cls.maLHP)}</strong> chưa có buổi điểm danh nào được lưu.
            Hãy lưu <strong>Buổi 1</strong> ở tab <em>Điểm danh theo buổi</em>.
          </td>
        </tr>`;
      return;
    }

    const sessionThs = recorded.map((s) => {
      const dt = formatShortDdMm(s.ngayHoc);
      const activeCls = s.buoiSo === activeBuoi ? "is-active" : "";
      return `
        <th class="text-center text-nowrap">
          <button type="button" class="att-matrix-th-btn ${activeCls}" data-jump-buoi="${s.buoiSo}" title="Mở và chỉnh sửa Tuần ${s.buoiSo} – Buổi ${s.buoiSo} (${U.formatDateVn(s.ngayHoc)})">
            <div>B${s.buoiSo}</div>
            <div style="font-size:10px;font-weight:500;opacity:0.85;">${dt || "—"}</div>
          </button>
        </th>`;
    }).join("");

    thead.innerHTML = `
      <tr>
        <th class="text-center" style="width:46px;">STT</th>
        <th class="att-sticky-col" style="min-width:190px;">Sinh viên / Lớp</th>
        ${sessionThs}
        <th class="text-center text-nowrap">Đi trễ</th>
        <th class="text-center text-nowrap">Vắng KP</th>
        <th class="text-center text-nowrap">Tỷ lệ (%)</th>
      </tr>`;

    const stdTiet = Math.max(1, Number(cls.soTietBuoi) || 3);
    const totalTiet = Math.max(1, Number(cls.tongSoTiet) || 45);

    tbody.innerHTML = cls.roster.map((row, idx) => {
      const byBuoi = new Map();
      let late = 0;
      let directAbs = 0;
      for (const s of row.sessions || []) {
        const b = Number(s.buoiSo);
        byBuoi.set(b, s);
        if (s.trangThaiChuyenCan === "Đi trễ") late++;
        else if (s.trangThaiChuyenCan === "Vắng không phép") directAbs += Math.max(1, Number(s.soTietBuoi) || stdTiet);
      }
      const conv = Math.floor(late / 2);
      const totalAbs = directAbs + conv * stdTiet;
      const pct = (totalAbs / totalTiet) * 100;
      const isBan = pct > 20.0;

      const cellsHtml = recorded.map((s) => {
        const rec = byBuoi.get(s.buoiSo);
        if (!rec) return `<td class="text-center"><span class="att-m-badge att-m-none">—</span></td>`;
        const st = rec.trangThaiChuyenCan;
        let badge = `<span class="att-m-badge att-m-p" title="Có mặt">✓</span>`;
        if (st === "Đi trễ") badge = `<span class="att-m-badge att-m-l" title="Đi trễ">T</span>`;
        else if (st === "Vắng có phép") badge = `<span class="att-m-badge att-m-e" title="Vắng có phép">P</span>`;
        else if (st === "Vắng không phép") badge = `<span class="att-m-badge att-m-a" title="Vắng không phép (${rec.soTietBuoi || stdTiet} tiết)">K</span>`;
        return `<td class="text-center">${badge}</td>`;
      }).join("");

      const pctBadge = isBan
        ? `<span class="badge bg-danger">${pct.toFixed(1)}%</span>`
        : pct >= 18.0
          ? `<span class="badge badge-soft-warn">${pct.toFixed(1)}%</span>`
          : `<span class="badge badge-soft-green">${pct.toFixed(1)}%</span>`;

      return `
        <tr ${isBan ? 'style="background:#FEF2F2;"' : ""}>
          <td class="text-center fw-bold ${isBan ? "text-danger" : ""}">${idx + 1}</td>
          <td class="att-sticky-col" ${isBan ? 'style="background:#FEF2F2;"' : ""}>
            <div class="fw-bold ${isBan ? "text-danger" : ""}" style="${isBan ? "" : "color:var(--stu-navy);"}">${U.escapeHtml(row.hoTen)}</div>
            <div style="font-size:11px;color:var(--stu-muted);">${U.escapeHtml(row.maSV)} • ${U.escapeHtml(row.maLopHC)}</div>
          </td>
          ${cellsHtml}
          <td class="text-center text-nowrap">${late} <span class="text-muted">(+${conv})</span></td>
          <td class="text-center fw-semibold text-nowrap ${isBan ? "text-danger" : ""}">${totalAbs}/${totalTiet}</td>
          <td class="text-center">${pctBadge}</td>
        </tr>`;
    }).join("");

    thead.querySelectorAll("[data-jump-buoi]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const target = Number(btn.dataset.jumpBuoi);
        switchSession(target);
        activateTab("tab-att-session");
      });
    });
  }

  function selectClass(maLHP, keepBuoi = null) {
    currentClass = classes.find((c) => c.maLHP === maLHP);
    if (!currentClass) return;

    const locked = isClassLocked(currentClass);
    document.getElementById("att-meta-tiet").value = `${currentClass.soTietBuoi} tiết / tổng ${currentClass.tongSoTiet} tiết`;
    document.getElementById("att-state-badge").className = `badge ${locked ? "badge-soft-warn" : "badge-soft-green"} py-2 px-3`;
    document.getElementById("att-state-badge").innerHTML = locked
      ? `<i class="bi bi-lock-fill me-1"></i>Đã khóa điểm danh (${U.escapeHtml(currentClass.trangThaiLHP)})`
      : `<i class="bi bi-unlock-fill me-1"></i>Đang học (Mở điểm danh)`;

    document.getElementById("btn-att-save").disabled = locked;
    document.getElementById("btn-att-lock").disabled = locked;

    const recorded = extractRecordedSessions(currentClass);
    const defaultBuoi = keepBuoi != null
      ? keepBuoi
      : (recorded.length ? recorded[recorded.length - 1].buoiSo : Math.max(1, Number(currentClass.buoiSoHienTai) || 1));

    switchSession(defaultBuoi, true);
    if (activeTabId === "tab-att-matrix") {
      renderHistoryMatrix();
    }
  }

  async function loadClasses(keepMaLHP = null, keepBuoi = null) {
    const res = await API.get("/lecturer/classes");
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    classes = res.data || [];
    const sel = document.getElementById("att-lhp-select");
    const urlLhp = new URLSearchParams(window.location.search).get("lhp");
    const target = keepMaLHP || urlLhp || classes[0]?.maLHP;

    sel.innerHTML = classes.map((c) => {
      const savedCnt = extractRecordedSessions(c).length;
      return `<option value="${U.escapeHtml(c.maLHP)}">${U.escapeHtml(c.maLHP)} – ${U.escapeHtml(c.tenMonHoc)} (${U.escapeHtml(c.trangThaiLHP)} • ${savedCnt} buổi)</option>`;
    }).join("");
    if (target && classes.some((c) => c.maLHP === target)) sel.value = target;
    selectClass(sel.value, keepBuoi);
  }

  // Event bindings
  document.getElementById("att-lhp-select").addEventListener("change", (e) => {
    if (!confirmDiscardIfDirty()) {
      e.target.value = currentClass.maLHP;
      return;
    }
    selectClass(e.target.value);
  });

  document.getElementById("att-session-select").addEventListener("change", (e) => {
    if (e.target.value === "__NEW__") {
      openNextSession();
      return;
    }
    switchSession(Number(e.target.value));
  });

  document.getElementById("btn-att-new-session").addEventListener("click", () => openNextSession());

  document.getElementById("att-session-date").addEventListener("change", (e) => {
    if (e.target.value) {
      activeDate = e.target.value;
      isDirty = true;
      document.getElementById("att-col-session-heading").textContent =
        `Điểm danh Tuần ${activeBuoi} – Buổi ${activeBuoi} (${U.formatDateVn(activeDate)})`;
    }
  });

  document.getElementById("btn-att-all-present").addEventListener("click", () => {
    if (!currentClass || isClassLocked(currentClass)) return;
    currentClass.roster.forEach((r) => { r.currentStatus = "Có mặt"; });
    isDirty = true;
    renderRoster();
  });

  document.getElementById("btn-att-save").addEventListener("click", async () => {
    if (!currentClass) return;
    const payload = {
      buoiSo: activeBuoi,
      ngayHoc: activeDate || todayIso(),
      items: currentClass.roster.map((r) => ({ maDK_KQHT: r.maDK_KQHT, trangThaiChuyenCan: r.currentStatus }))
    };
    const res = await API.post(`/course-sections/${currentClass.maLHP}/attendance`, payload);
    if (!res.success) { U.showToast(res.message, "danger"); return; }

    if (res.data && res.data.maLHP) {
      const idx = classes.findIndex((c) => c.maLHP === res.data.maLHP);
      if (idx >= 0) classes[idx] = res.data;
      currentClass = res.data;
      // Update option label count in LHP dropdown
      const opt = document.querySelector(`#att-lhp-select option[value="${CSS.escape(currentClass.maLHP)}"]`);
      if (opt) {
        const savedCnt = extractRecordedSessions(currentClass).length;
        opt.textContent = `${currentClass.maLHP} – ${currentClass.tenMonHoc} (${currentClass.trangThaiLHP} • ${savedCnt} buổi)`;
      }
    }
    isDirty = false;
    syncRosterForBuoi(currentClass, activeBuoi);
    renderSessionControls();
    renderRoster();
    if (activeTabId === "tab-att-matrix") renderHistoryMatrix();
    U.showToast(res.message, "success", `Đã lưu điểm danh Tuần ${activeBuoi} – Buổi ${activeBuoi}`);
  });

  document.getElementById("btn-att-lock").addEventListener("click", async () => {
    if (!currentClass) return;
    if (!confirm(`Xác nhận KHÓA ĐIỂM DANH BUỔI CUỐI lớp ${currentClass.maLHP}? Sau khi khóa, lớp sẽ tự động chuyển sang trạng thái "Chờ điểm thi" và không thể sửa điểm danh.`)) return;
    const payload = {
      buoiSo: activeBuoi,
      ngayHoc: activeDate || todayIso(),
      items: currentClass.roster.map((r) => ({ maDK_KQHT: r.maDK_KQHT, trangThaiChuyenCan: r.currentStatus }))
    };
    const saveRes = await API.post(`/course-sections/${currentClass.maLHP}/attendance`, payload);
    if (!saveRes.success) { U.showToast(saveRes.message, "danger"); return; }
    const res = await API.post(`/course-sections/${currentClass.maLHP}/attendance/lock`);
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    isDirty = false;
    U.showToast(res.message, "success", "Đã khóa điểm danh");
    await loadClasses(currentClass.maLHP, activeBuoi);
  });

  await loadClasses();
});
