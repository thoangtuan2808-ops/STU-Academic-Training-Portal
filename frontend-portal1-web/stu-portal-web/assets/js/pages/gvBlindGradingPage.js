document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_GIANGVIEN", "ROLE_CVHT"] });
  if (!user) return;
  window.STU.Layout.renderShell("gv-blind-grading", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  let bags = [];
  let activeBag = null;

  async function loadBags(keepMaTui = null) {
    const res = await API.get("/exams/bags");
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    bags = res.data || [];
    renderBagList(keepMaTui || bags[0]?.maTuiBaiThi);
  }

  function renderBagList(selectedMaTui) {
    const container = document.getElementById("bag-list-container");
    if (!bags.length) {
      container.innerHTML = `<div class="p-3 text-center text-muted">Chưa có túi bài thi nào được Phòng Đào tạo giao chấm.</div>`;
      return;
    }

    container.innerHTML = bags.map((b) => {
      const isSelected = b.maTuiBaiThi === selectedMaTui;
      const pct = Math.round((b.daNhap / Math.max(1, b.tongSoBai)) * 100);
      const badgeCls = b.trangThaiTui === "Đã giao chấm" ? "badge-soft-warn" : "badge-soft-green";
      return `
        <div class="p-3 rounded-3 mb-2" style="cursor:pointer;background:${isSelected ? "#EFF6FF" : "#FFFFFF"};border:${isSelected ? "2px solid var(--stu-blue)" : "1px solid #E2E8F0"};" data-select-bag="${U.escapeHtml(b.maTuiBaiThi)}">
          <div class="d-flex justify-content-between align-items-center mb-1">
            <strong style="color:var(--stu-navy);font-size:13.5px;">${U.escapeHtml(b.maTuiBaiThi)}</strong>
            <span class="badge ${badgeCls}">${U.escapeHtml(b.trangThaiTui)}</span>
          </div>
          <div class="fw-semibold" style="font-size:12.5px;">${U.escapeHtml(b.tenMonHoc)}</div>
          <div style="font-size:11.5px;color:var(--stu-muted);">Thi: ${U.formatDateVn(b.ngayThi)} • ${U.escapeHtml(b.caThi)} • ${b.tongSoBai} bài</div>
          <div class="mt-2">
            <div class="d-flex justify-content-between" style="font-size:11px;">
              <span>Tiến độ nhập phách</span>
              <strong class="${b.daNhap < b.tongSoBai ? "text-danger" : "text-success"}">${b.daNhap} / ${b.tongSoBai} bài</strong>
            </div>
            <div class="progress mt-1" style="height:6px;"><div class="progress-bar ${b.daNhap < b.tongSoBai ? "bg-warning" : "bg-success"}" style="width:${pct}%;"></div></div>
          </div>
        </div>`;
    }).join("");

    container.querySelectorAll("[data-select-bag]").forEach((el) => {
      el.addEventListener("click", () => openBag(el.dataset.selectBag));
    });

    if (selectedMaTui) openBag(selectedMaTui);
  }

  async function openBag(maTui) {
    const res = await API.get(`/exams/bags/${encodeURIComponent(maTui)}/grades`);
    if (!res.success) {
      U.showToast(res.message, "danger", "Thông báo");
      return;
    }
    activeBag = res.data;
    // Highlight selected card
    document.querySelectorAll("[data-select-bag]").forEach((el) => {
      const sel = el.dataset.selectBag === maTui;
      el.style.background = sel ? "#EFF6FF" : "#FFFFFF";
      el.style.border = sel ? "2px solid var(--stu-blue)" : "1px solid #E2E8F0";
    });
    renderBagTable();
  }

  function renderBagTable() {
    const b = activeBag;
    const locked = b.trangThaiTui !== "Đã giao chấm";
    document.getElementById("bag-table-title").textContent = `Túi ${b.maTuiBaiThi} – ${b.tenMonHoc} (Đúng 5 cột ẩn danh bảng chấm phách)`;
    document.getElementById("btn-bag-save").disabled = locked;
    document.getElementById("btn-bag-lock").disabled = locked;

    const tbody = document.getElementById("blind-tbody");
    tbody.innerHTML = b.items.map((it) => {
      const isMissing = !it.vangThi && (it.diemThiPhach === null || it.diemThiPhach === "");
      return `
        <tr ${isMissing ? 'style="background:#FEF2F2;"' : ""}>
          <td class="text-center fw-bold ${isMissing ? "text-danger" : ""}">${it.stt}</td>
          <td><code>${U.escapeHtml(it.maTuiBaiThi)}</code></td>
          <td><span class="badge ${isMissing ? "badge-soft-danger" : "badge-soft-blue"} px-2 py-1" style="font-size:12.5px;font-family:monospace;">${U.escapeHtml(it.soPhachAnDanh)}</span></td>
          <td class="text-center">
            <div class="d-flex align-items-center justify-content-center gap-2">
              <input type="number" step="0.25" min="0" max="10"
                     class="form-control form-control-sm text-center fw-bold blind-score ${isMissing ? "border-danger" : ""}"
                     style="width:86px;" data-phach="${U.escapeHtml(it.soPhachAnDanh)}"
                     value="${it.vangThi ? "0.00" : (it.diemThiPhach ?? "")}"
                     ${locked || it.vangThi ? "disabled" : ""} placeholder="0.00–10">
              <div class="form-check mb-0">
                <input class="form-check-input blind-absent" type="checkbox" id="abs-${it.stt}"
                       data-phach="${U.escapeHtml(it.soPhachAnDanh)}" ${it.vangThi ? "checked" : ""} ${locked ? "disabled" : ""}>
                <label class="form-check-label ${it.vangThi ? "text-danger fw-semibold" : ""}" for="abs-${it.stt}" style="font-size:11.5px;">Vắng</label>
              </div>
            </div>
          </td>
          <td>
            <input type="text" class="form-control form-control-sm blind-note"
                   data-phach="${U.escapeHtml(it.soPhachAnDanh)}"
                   value="${U.escapeHtml(it.ghiChuBaiThi || "")}"
                   ${locked ? "disabled" : ""} placeholder="Ghi chú bài thi (nếu có)...">
          </td>
        </tr>`;
    }).join("");

    // Bind absent toggle -> auto set 0.00 & disable score input
    tbody.querySelectorAll(".blind-absent").forEach((cb) => {
      cb.addEventListener("change", () => {
        const phach = cb.dataset.phach;
        const scoreInp = tbody.querySelector(`.blind-score[data-phach="${phach}"]`);
        const noteInp = tbody.querySelector(`.blind-note[data-phach="${phach}"]`);
        if (cb.checked) {
          scoreInp.value = "0.00";
          scoreInp.disabled = true;
          if (!noteInp.value) noteInp.value = "Vắng thi";
        } else {
          scoreInp.value = "";
          scoreInp.disabled = false;
          if (noteInp.value === "Vắng thi") noteInp.value = "";
        }
      });
    });
  }

  function collectItems() {
    const tbody = document.getElementById("blind-tbody");
    return activeBag.items.map((it) => {
      const phach = it.soPhachAnDanh;
      const rawVal = (tbody.querySelector(`.blind-score[data-phach="${phach}"]`)?.value ?? "").trim();
      const vangThi = !!tbody.querySelector(`.blind-absent[data-phach="${phach}"]`)?.checked;
      const ghiChuBaiThi = tbody.querySelector(`.blind-note[data-phach="${phach}"]`)?.value ?? "";
      const diemThiPhach = vangThi ? 0 : (rawVal === "" ? null : Number(rawVal));
      return { soPhachAnDanh: phach, diemThiPhach, vangThi, ghiChuBaiThi };
    });
  }

  document.getElementById("btn-bag-save").addEventListener("click", async () => {
    if (!activeBag) return;
    const res = await API.put(`/exams/bags/${encodeURIComponent(activeBag.maTuiBaiThi)}/grades`, { items: collectItems() });
    if (!res.success) { U.showToast(res.message, "danger"); return; }
    U.showToast(res.message, "success", "Đã lưu tạm");
    await loadBags(activeBag.maTuiBaiThi);
  });

  document.getElementById("btn-bag-lock").addEventListener("click", async () => {
    if (!activeBag) return;
    // Save latest inputs first
    const saveRes = await API.put(`/exams/bags/${encodeURIComponent(activeBag.maTuiBaiThi)}/grades`, { items: collectItems() });
    if (!saveRes.success) { U.showToast(saveRes.message, "danger", saveRes.code); return; }
    const res = await API.post(`/exams/bags/${encodeURIComponent(activeBag.maTuiBaiThi)}/lock`);
    if (!res.success) {
      U.showToast(res.message, "danger", "Thông báo");
      await loadBags(activeBag.maTuiBaiThi);
      return;
    }
    U.showToast(res.message, "success", "Khóa điểm thành công");
    await loadBags(activeBag.maTuiBaiThi);
  });

  // Export real BM-EXAM-02.xlsx (5 anonymous columns) via Java Core API
  document.getElementById("btn-export-bm02").addEventListener("click", async () => {
    if (!activeBag) return;
    if (!window.STU.CONFIG.USE_MOCK) {
      await API.downloadFile(
        `/exams/bags/${encodeURIComponent(activeBag.maTuiBaiThi)}/grades/export`,
        `BM-EXAM-02_${activeBag.maTuiBaiThi}.xlsx`,
        false
      );
      return;
    }
    const header = "STT,MaTuiBaiThi,SoPhachAnDanh,DiemThiPhach,GhiChuBaiThi\n";
    const body = activeBag.items.map((it) => `${it.stt},${it.maTuiBaiThi},${it.soPhachAnDanh},${it.vangThi ? "VANG" : (it.diemThiPhach ?? "")},"${(it.ghiChuBaiThi || "").replace(/"/g, '""')}"`).join("\n");
    const blob = new Blob(["\uFEFF" + header + body], { type: "text/csv;charset=utf-8;" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = `BangChamPhach_${activeBag.maTuiBaiThi}_AnDanh.csv`;
    a.click();
    U.showToast("Đã xuất tệp bảng chấm phách ẩn danh.", "info", "Xuất tệp");
  });

  // Optional cross-check
  document.getElementById("btn-test-br13")?.addEventListener("click", async () => {
    const otherBag = user.maTaiKhoan === "GV0142" ? "TUI_261_CS315_01" : "TUI_261_CS301_01";
    const res = await API.get(`/exams/bags/${otherBag}/grades`);
    U.showToast(res.message, "danger", `${res.code} (HTTP ${res.status})`);
  });

  await loadBags();
});
