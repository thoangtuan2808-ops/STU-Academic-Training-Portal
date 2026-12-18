document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth({ requiredAnyRoles: ["ROLE_SINHVIEN"] });
  if (!user) return;
  window.STU.Layout.renderShell("registration", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  let state = null;

  async function loadData() {
    const res = await API.get("/registrations/open-sections");
    if (!res.success) {
      U.showToast(res.message, "danger");
      return;
    }
    state = res.data;
    renderHeader();
    renderOpenSections();
    renderMyRegistrations();
  }

  function formatRegWindow(sem) {
    if (sem?.dotDKMoTa) return sem.dotDKMoTa;
    const fmt = (iso) => (iso ? U.formatDateVn(String(iso).substring(0, 10)) : "");
    const parts = [];
    if (sem?.dotChinhStart && sem?.dotChinhEnd) {
      parts.push(`Đợt chính: ${fmt(sem.dotChinhStart)} – ${fmt(sem.dotChinhEnd)}`);
    }
    if (sem?.dotDieuChinhStart && sem?.dotDieuChinhEnd) {
      parts.push(`Điều chỉnh: ${fmt(sem.dotDieuChinhStart)} – ${fmt(sem.dotDieuChinhEnd)}`);
    }
    return parts.join(" • ");
  }

  function renderHeader() {
    document.getElementById("reg-period-label").textContent = `${state.semester.trangThaiDotDK} (${state.semester.maHocKy})`;
    document.getElementById("reg-period-time").textContent = formatRegWindow(state.semester);
    document.getElementById("reg-tc-summary").innerHTML = `${state.tongTinChi} <span class="text-muted" style="font-size:13px;">/ ${state.tranTinChi} TC</span>`;
    document.getElementById("reg-status-note").textContent = `Trạng thái SV: ${state.studentStatus} (Trần ${state.tranTinChi} TC)`;
    document.getElementById("reg-fee-temp").textContent = U.formatVnd(state.hocPhiTamTinh);
  }

  function renderOpenSections() {
    const kw = (document.getElementById("reg-search").value || "").trim().toLowerCase();
    const list = (state.sections || []).filter((s) => {
      if (!kw) return true;
      return (s.maLHP || "").toLowerCase().includes(kw) || (s.maMonHoc || "").toLowerCase().includes(kw) || (s.tenMonHoc || "").toLowerCase().includes(kw) || (s.giangVien || "").toLowerCase().includes(kw);
    });

    const tbody = document.getElementById("open-sections-tbody");
    tbody.innerHTML = list.map((s) => {
      const isFull = s.siSoHienTai >= s.siSoToiDa;
      const isLastSeat = s.siSoHienTai === s.siSoToiDa - 1;
      const cls = s.classification;
      const clsBadge = cls.blocked
        ? `<span class="badge badge-soft-green">${U.escapeHtml(cls.label)}</span>`
        : cls.label === "Học lại"
          ? `<span class="badge badge-soft-danger">Học lại (F)</span>`
          : cls.label === "Học cải thiện"
            ? `<span class="badge badge-soft-warn">Học cải thiện (${U.escapeHtml(cls.highestLetter)})</span>`
            : `<span class="badge badge-soft-blue">Học mới</span>`;

      let actionBtn = "";
      if (s.alreadyRegistered) {
        actionBtn = `<span class="badge badge-soft-teal py-2 px-2"><i class="bi bi-check-lg me-1"></i>Đã chọn</span>`;
      } else if (cls.blocked) {
        actionBtn = `<button class="btn btn-sm btn-outline-secondary py-0 px-2" style="font-size:11px;" data-reg-lhp="${s.maLHP}" data-rv="${s.rowVersion}" >Chặn CT (B/A)</button>`;
      } else if (isFull) {
        actionBtn = `<button class="btn btn-sm btn-outline-danger py-0 px-2" style="font-size:11px;" data-reg-lhp="${s.maLHP}" data-rv="${s.rowVersion}">Đã đầy (${s.siSoHienTai}/${s.siSoToiDa})</button>`;
      } else {
        actionBtn = `<button class="btn btn-sm btn-stu-blue py-1 px-3" style="font-size:12px;" data-reg-lhp="${s.maLHP}" data-rv="${s.rowVersion}">Đăng ký</button>`;
      }

      const seatBadge = isFull ? "badge-soft-danger" : (isLastSeat ? "badge-soft-warn fw-bold" : "badge-soft-green");
      return `
        <tr ${isLastSeat ? 'style="background:#FFFBEB;"' : ""}>
          <td>
            <strong style="color:var(--stu-navy);">${U.escapeHtml(s.maLHP)}</strong>
            
          </td>
          <td>
            <div class="fw-semibold">${U.escapeHtml(s.tenMonHoc)}</div>
            <div style="font-size:11px;color:var(--stu-muted);">${U.escapeHtml(s.maMonHoc)} • <strong>${s.soTinChi} TC</strong> • HS: ${Number(s.heSoHocPhi ?? 1).toFixed(2)}</div>
          </td>
          <td>${U.escapeHtml(s.giangVien)}</td>
          <td>
            <span class="fw-semibold">Thứ ${s.thu}</span> • Tiết ${s.tietBD}–${s.tietBD + s.soTiet - 1}
            <div style="font-size:11px;color:var(--stu-muted);">Phòng ${U.escapeHtml(s.maPhong)} • Tuần ${U.escapeHtml(s.tuanHoc)}</div>
          </td>
          <td class="text-center"><span class="badge ${seatBadge}">${s.siSoHienTai} / ${s.siSoToiDa}</span></td>
          <td class="text-center">${clsBadge}</td>
          <td class="text-center">${actionBtn}</td>
        </tr>`;
    }).join("");

    tbody.querySelectorAll("[data-reg-lhp]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const res = await API.post("/registrations", { maLHP: btn.dataset.regLhp, rowVersion: btn.dataset.rv });
        if (!res.success) {
          U.showToast(res.message, res.status === 409 ? "warn" : "danger", "Thông báo");
          return;
        }
        U.showToast(res.message, "success", "Đăng ký thành công");
        await loadData();
      });
    });
  }

  function renderMyRegistrations() {
    const active = state.myRegistrations.filter((r) => r.trangThaiDK === "Đã đăng ký");
    const cancelled = state.myRegistrations.filter((r) => r.trangThaiDK === "Đã hủy đăng ký");
    document.getElementById("my-reg-count").textContent = `${active.length} môn đang chọn (${state.tongTinChi} TC)`;

    const tbody = document.getElementById("my-reg-tbody");
    if (state.myRegistrations.length === 0) {
      tbody.innerHTML = `<tr><td colspan="6" class="text-center text-muted py-3">Chưa có học phần nào được đăng ký trong kỳ.</td></tr>`;
      return;
    }

    tbody.innerHTML = state.myRegistrations.map((r) => {
      const s = r.section;
      const isCancelled = r.trangThaiDK !== "Đã đăng ký";
      const tenMon = s?.tenMonHoc || r.tenMonHoc || r.maMonHoc;
      const soTC = s?.soTinChi ?? r.soTinChi ?? 0;
      const scheduleText = s?.thu != null && s?.tietBD != null
        ? `Thứ ${s.thu} • Tiết ${s.tietBD}–${s.tietBD + (s.soTiet || 1) - 1}${s.maPhong ? ` • ${U.escapeHtml(s.maPhong)}` : ""}`
        : "—";
      return `
        <tr ${isCancelled ? 'style="background:#F8FAFC;opacity:0.68;"' : ""}>
          <td><strong ${isCancelled ? 'style="text-decoration:line-through;"' : 'style="color:var(--stu-navy);"'}>${U.escapeHtml(r.maLHP)}</strong></td>
          <td>${U.escapeHtml(tenMon)} <strong>(${soTC} TC)</strong></td>
          <td>${scheduleText}</td>
          <td class="text-center"><span class="badge ${isCancelled ? "badge-soft-slate" : "badge-soft-green"}">${U.escapeHtml(r.trangThaiDK)}</span></td>
          <td class="text-end fw-semibold">${isCancelled ? "0 đ" : U.formatVnd(r.hocPhiMon)}</td>
          <td class="text-center">
            ${isCancelled
              ? '<span style="font-size:11px;color:#64748B;">Đã hủy</span>'
              : `<button class="btn btn-sm btn-outline-danger py-0 px-2" style="font-size:11.5px;" data-cancel-dk="${r.maDK_KQHT}"><i class="bi bi-x-circle me-1"></i>Hủy ĐK</button>`}
          </td>
        </tr>`;
    }).join("");

    tbody.querySelectorAll("[data-cancel-dk]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const res = await API.put(`/registrations/${btn.dataset.cancelDk}/cancel`);
        if (!res.success) {
          U.showToast(res.message, "danger");
          return;
        }
        U.showToast(res.message, "info", "Đã hủy đăng ký");
        await loadData();
      });
    });
  }

  document.getElementById("reg-search").addEventListener("input", renderOpenSections);
  await loadData();
});
