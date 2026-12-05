document.addEventListener("DOMContentLoaded", async () => {
  const user = window.STU.AuthGuard.requireAuth();
  if (!user) return;
  window.STU.Layout.renderShell("notifications", user);

  const API = window.STU.ApiClient;
  const U = window.STU.Utils;
  let allNotifications = [];
  let currentTab = "Cấp Trường";

  const res = await API.get("/notifications");
  if (!res.success) {
    U.showToast(res.message, "danger");
    return;
  }
  allNotifications = res.data || [];

  function updateCounts() {
    document.getElementById("count-school").textContent = allNotifications.filter((n) => n.capThongBao === "Cấp Trường").length;
    document.getElementById("count-faculty").textContent = allNotifications.filter((n) => n.capThongBao === "Cấp Khoa").length;
  }

  function renderList() {
    const kw = (document.getElementById("noti-search").value || "").trim().toLowerCase();
    const filtered = allNotifications.filter((n) => {
      if (n.capThongBao !== currentTab) return false;
      const title = (n.tieuDe || "").toLowerCase();
      const fname = (n.fileName || n.filePdfName || "").toLowerCase();
      if (kw && !title.includes(kw) && !fname.includes(kw)) return false;
      return true;
    });

    const container = document.getElementById("noti-list");
    if (filtered.length === 0) {
      container.innerHTML = `<div class="p-4 text-center text-muted"><i class="bi bi-inbox fs-2 d-block mb-2"></i>Không tìm thấy thông báo PDF phù hợp.</div>`;
      return;
    }

    container.innerHTML = filtered.map((n) => `
      <div class="p-3 rounded-3 d-flex flex-column flex-md-row justify-content-between align-items-md-center gap-3 mb-2"
           style="background:${n.coGhimTin ? "#EFF6FF" : "#FFFFFF"};border:1px solid ${n.coGhimTin ? "#BFDBFE" : "#E2E8F0"};">
        <div>
          <div class="d-flex flex-wrap align-items-center gap-2 mb-1">
            ${n.coGhimTin ? '<span class="badge" style="background:var(--stu-navy);font-size:10.5px;"><i class="bi bi-pin-angle-fill me-1"></i>GHIM</span>' : ""}
            <span class="badge badge-soft-slate" style="font-size:10.5px;">${U.escapeHtml(n.nguoiDang)}</span>
            <span style="font-size:11.5px;color:var(--stu-muted);"><i class="bi bi-calendar3 me-1"></i>${U.formatDateTimeVn(n.ngayDang)} (+07:00)</span>
          </div>
          <div class="fw-bold" style="font-size:14px;color:${n.coGhimTin ? "var(--stu-navy)" : "var(--stu-text)"};">${U.escapeHtml(n.tieuDe)}</div>
          <div style="font-size:12px;color:var(--stu-muted);margin-top:3px;">
            <i class="bi bi-file-earmark-pdf-fill text-danger me-1"></i>${U.escapeHtml(n.fileName)} (${U.escapeHtml(n.fileSize)})
          </div>
        </div>
        <button class="btn btn-sm ${n.coGhimTin ? "btn-stu-blue" : "btn-outline-primary"} text-nowrap px-3" data-view-pdf="${n.id}">
          <i class="bi bi-file-pdf me-1"></i>Xem văn bản PDF
        </button>
      </div>`).join("");

    container.querySelectorAll("[data-view-pdf]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const noti = allNotifications.find((x) => Number(x.id ?? x.maThongBao) === Number(btn.dataset.viewPdf));
        if (!noti) return;
        const guid = noti.filePdfGuid || noti.fileName || noti.filePdfName;
        if (!window.STU.CONFIG.USE_MOCK && guid) {
          await API.downloadFile(`/files/${encodeURIComponent(guid)}`, noti.fileName || noti.filePdfName || "thongbao.pdf", true);
          return;
        }
        document.getElementById("pdf-modal-title").textContent = noti.fileName || noti.filePdfName || "";
        document.getElementById("pdf-doc-heading").textContent = noti.tieuDe || "";
        document.getElementById("pdf-doc-meta").textContent = `Đơn vị ban hành: ${noti.nguoiDang}  •  Ngày đăng: ${U.formatDateTimeVn(noti.ngayDang)} (+07:00)  •  Dung lượng: ${noti.fileSize || noti.fileSizeText || ""}`;
        document.getElementById("pdf-doc-body").textContent = noti.summary || noti.tomTat || "";
        new bootstrap.Modal(document.getElementById("pdfViewerModal")).show();
      });
    });
  }

  document.querySelectorAll("[data-noti-tab]").forEach((tab) => {
    tab.addEventListener("click", (e) => {
      e.preventDefault();
      document.querySelectorAll("[data-noti-tab]").forEach((t) => t.classList.remove("active"));
      tab.classList.add("active");
      currentTab = tab.dataset.notiTab;
      renderList();
    });
  });
  document.getElementById("noti-search").addEventListener("input", renderList);

  updateCounts();
  renderList();
});
