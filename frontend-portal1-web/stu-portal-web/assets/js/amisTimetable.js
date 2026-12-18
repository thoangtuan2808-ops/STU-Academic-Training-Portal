/**
 * STU Academic Training Portal - Shared AMIS Weekly Timetable Grid (15 periods x 7 days)
 * Dùng chung cho Cổng 1: Sinh viên (timetable.html) và Giảng viên (gv-timetable.html).
 * - Lưới 15 tiết (07:00 -> 20:15) x 7 ngày (Thứ 2 -> Chủ Nhật)
 * - Gộp ô chuẩn rowspan = soTiet, thẻ môn học 5 dòng, điều hướng tuần ← / → ở cả đầu & cuối bảng
 * - Xử lý ngày lễ (lichNghiLeJSON), buổi báo nghỉ (mờ + nhãn) và buổi dạy bù đã duyệt (xanh lá)
 */
window.STU = window.STU || {};

window.STU.AmisTimetable = (function () {
  const STU_PERIODS = [
    { num: 1,  start: "07:00", end: "07:50" },
    { num: 2,  start: "07:50", end: "08:40" },
    { num: 3,  start: "08:40", end: "09:30" },
    { num: 4,  start: "09:35", end: "10:25" },
    { num: 5,  start: "10:25", end: "11:15" },
    { num: 6,  start: "11:15", end: "12:05" },
    { num: 7,  start: "12:35", end: "13:25" },
    { num: 8,  start: "13:25", end: "14:15" },
    { num: 9,  start: "14:15", end: "15:05" },
    { num: 10, start: "15:10", end: "16:00" },
    { num: 11, start: "16:00", end: "16:50" },
    { num: 12, start: "16:50", end: "17:40" },
    { num: 13, start: "17:45", end: "18:35" },
    { num: 14, start: "18:35", end: "19:25" },
    { num: 15, start: "19:25", end: "20:15" }
  ];

  const DAY_LABELS = [
    { thu: 2, label: "Thứ 2" },
    { thu: 3, label: "Thứ 3" },
    { thu: 4, label: "Thứ 4" },
    { thu: 5, label: "Thứ 5" },
    { thu: 6, label: "Thứ 6" },
    { thu: 7, label: "Thứ 7" },
    { thu: 8, label: "Chủ Nhật" }
  ];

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

  function parseIsoDate(iso) {
    if (!iso || typeof iso !== "string") return null;
    const m = iso.trim().match(/^(\d{4})-(\d{2})-(\d{2})/);
    if (!m) return null;
    return { y: Number(m[1]), m: Number(m[2]), d: Number(m[3]) };
  }

  function addDaysIso(iso, deltaDays) {
    if (hasNativeTemporal) {
      return globalThis.Temporal.PlainDate.from(iso.substring(0, 10)).add({ days: deltaDays }).toString();
    }
    const p = parseIsoDate(iso);
    if (!p) return iso;
    const dt = new Date(Date.UTC(p.y, p.m - 1, p.d + deltaDays));
    return `${dt.getUTCFullYear()}-${pad2(dt.getUTCMonth() + 1)}-${pad2(dt.getUTCDate())}`;
  }

  function diffDaysIso(fromIso, toIso) {
    if (hasNativeTemporal) {
      const a = globalThis.Temporal.PlainDate.from(fromIso.substring(0, 10));
      const b = globalThis.Temporal.PlainDate.from(toIso.substring(0, 10));
      return a.until(b, { largestUnit: "days" }).days;
    }
    const a = parseIsoDate(fromIso);
    const b = parseIsoDate(toIso);
    if (!a || !b) return 0;
    const utcA = Date.UTC(a.y, a.m - 1, a.d);
    const utcB = Date.UTC(b.y, b.m - 1, b.d);
    return Math.round((utcB - utcA) / 86400000);
  }

  function isoToThu(iso) {
    if (hasNativeTemporal) {
      const dow = globalThis.Temporal.PlainDate.from(iso.substring(0, 10)).dayOfWeek; // 1=Mon..7=Sun
      return dow + 1; // 2=Mon..8=Sun
    }
    const p = parseIsoDate(iso);
    if (!p) return 2;
    const dow = new Date(Date.UTC(p.y, p.m - 1, p.d)).getUTCDay(); // 0=Sun..6=Sat
    return dow === 0 ? 8 : dow + 1;
  }

  function mondayOfIso(iso) {
    const thu = isoToThu(iso);
    return addDaysIso(iso, -(thu - 2));
  }

  function formatDdMm(iso) {
    const p = parseIsoDate(iso);
    return p ? `${pad2(p.d)}/${pad2(p.m)}` : "";
  }

  function formatDdMmYyyy(iso) {
    const p = parseIsoDate(iso);
    return p ? `${pad2(p.d)}/${pad2(p.m)}/${p.y}` : "—";
  }

  function getPeriodTimeRange(startPeriod, count) {
    const s = Math.max(1, Math.min(15, Number(startPeriod) || 1));
    const e = Math.max(s, Math.min(15, s + Math.max(1, Number(count) || 1) - 1));
    return `${STU_PERIODS[s - 1].start} → ${STU_PERIODS[e - 1].end}`;
  }

  function parseWeeksSet(tuanHocRaw) {
    const set = new Set();
    if (!tuanHocRaw || !String(tuanHocRaw).trim()) {
      for (let w = 1; w <= 20; w++) set.add(w);
      return set;
    }
    const tokens = String(tuanHocRaw).split(",");
    for (const token of tokens) {
      const t = token.trim();
      if (!t) continue;
      if (t.includes("-")) {
        const parts = t.split("-").map((x) => parseInt(x.trim(), 10));
        if (parts.length === 2 && !Number.isNaN(parts[0]) && !Number.isNaN(parts[1])) {
          for (let w = parts[0]; w <= parts[1]; w++) set.add(w);
        }
      } else {
        const w = parseInt(t, 10);
        if (!Number.isNaN(w)) set.add(w);
      }
    }
    if (!set.size) {
      for (let w = 1; w <= 20; w++) set.add(w);
    }
    return set;
  }

  function parseHolidays(data) {
    const sem = data?.semester || {};
    const list = Array.isArray(data?.holidays) && data.holidays.length
      ? data.holidays
      : (Array.isArray(sem.holidays) && sem.holidays.length ? sem.holidays : null);
    if (list) {
      return list.map((h) => ({
        maKyNghi: h.maKyNghi || "",
        tenNgayLe: h.tenNgayLe || h.ten || "Ngày nghỉ lễ",
        tuNgay: String(h.tuNgay || "").substring(0, 10),
        denNgay: String(h.denNgay || h.tuNgay || "").substring(0, 10)
      })).filter((h) => h.tuNgay);
    }
    const rawJson = data?.lichNghiLeJSON || sem.lichNghiLeJSON;
    if (!rawJson || typeof rawJson !== "string") return [];
    try {
      const parsed = JSON.parse(rawJson);
      if (!Array.isArray(parsed)) return [];
      return parsed.map((h) => ({
        maKyNghi: h.maKyNghi || "",
        tenNgayLe: h.tenNgayLe || h.ten || "Ngày nghỉ lễ",
        tuNgay: String(h.tuNgay || "").substring(0, 10),
        denNgay: String(h.denNgay || h.tuNgay || "").substring(0, 10)
      })).filter((h) => h.tuNgay);
    } catch (_) {
      return [];
    }
  }

  function findHolidayForDate(dateIso, holidays) {
    for (const h of holidays) {
      if (dateIso >= h.tuNgay && dateIso <= h.denNgay) {
        return h;
      }
    }
    return null;
  }

  function extractNhom(item) {
    if (item.nhom && String(item.nhom).trim()) return String(item.nhom).trim();
    const maLhp = String(item.maLHP || "").trim();
    const idx = maLhp.lastIndexOf("_");
    return idx >= 0 && idx < maLhp.length - 1 ? maLhp.substring(idx + 1) : "01";
  }

  function formatRoomLine(maPhong, tenPhong, sucChua) {
    const code = String(maPhong || "—").trim();
    const name = String(tenPhong || "").trim();
    let label = code;
    if (name && name.toLowerCase() !== code.toLowerCase()) {
      label = `${code} - ${name}`;
    }
    const cap = sucChua != null && !Number.isNaN(Number(sucChua)) && Number(sucChua) > 0
      ? ` (${Number(sucChua)})` : "";
    return `${label}${cap}`;
  }

  function resolveInitialWeekMonday(semester, today) {
    const semStart = semester?.ngayBatDau ? String(semester.ngayBatDau).substring(0, 10) : null;
    const semEnd = semester?.ngayKetThuc ? String(semester.ngayKetThuc).substring(0, 10) : null;
    if (semStart && semEnd && (today < semStart || today > semEnd)) {
      return mondayOfIso(semStart);
    }
    return mondayOfIso(today);
  }

  function computeWeekNumber(weekMondayIso, semester) {
    const semStart = semester?.ngayBatDau ? String(semester.ngayBatDau).substring(0, 10) : null;
    if (!semStart) return 1;
    const semWeek1Monday = mondayOfIso(semStart);
    const diff = diffDaysIso(semWeek1Monday, weekMondayIso);
    return Math.floor(diff / 7) + 1;
  }

  /**
   * Khởi tạo bộ điều khiển lưới Thời khóa biểu AMIS trên một container DOM.
   * @param {Object} opts
   * @param {HTMLElement} opts.container - phần tử gốc để gắn HTML
   * @param {"student"|"lecturer"} opts.mode - chế độ hiển thị SV hoặc GV
   * @param {Function} opts.onSemesterChange - async callback(maHocKy) khi người dùng đổi học kỳ
   */
  function createController({ container, mode = "student", onSemesterChange = null }) {
    const U = window.STU.Utils;
    let currentData = null;
    let weekMondayIso = mondayOfIso(todayIso());

    function getClassesList(data) {
      if (mode === "lecturer") {
        return data?.teaching || data?.items || data?.classes || [];
      }
      return data?.classes || data?.items || [];
    }

    function getApprovedMakeups(data) {
      const list = data?.makeupClasses || data?.approvedMakeups || [];
      return list.filter((m) => !m.trangThai || m.trangThai === "Đã duyệt dạy bù");
    }

    function buildDayBlocks(dayDates, data, weekNumber, holidays) {
      const classes = getClassesList(data);
      const approvedMakeups = getApprovedMakeups(data);
      const semStart = data?.ngayBatDau || data?.semester?.ngayBatDau || null;
      const semEnd = data?.ngayKetThuc || data?.semester?.ngayKetThuc || null;

      // Map of dayIdx (0..6) -> { holiday, spansByStartPeriod: Map<startP, { span, events }>, covered: Set<period> }
      const dayMaps = dayDates.map((dInfo) => {
        const holiday = findHolidayForDate(dInfo.iso, holidays);
        if (holiday) {
          return { holiday, spansByStart: new Map(), covered: new Set() };
        }

        const events = [];

        // 1. Regular classes active in this week & day
        for (const c of classes) {
          const thu = Number(c.thuTrongTuan ?? c.thu);
          if (thu !== dInfo.thu) continue;
          const start = Math.max(1, Math.min(15, Number(c.tietBatDau ?? c.tietBD) || 1));
          const count = Math.max(1, Math.min(15 - start + 1, Number(c.soTiet) || 1));
          const cStart = c.ngayBatDau ? String(c.ngayBatDau).substring(0, 10) : semStart;
          const cEnd = c.ngayKetThuc ? String(c.ngayKetThuc).substring(0, 10) : semEnd;
          if (cStart && dInfo.iso < cStart) continue;
          if (cEnd && dInfo.iso > cEnd) continue;
          const weeksSet = parseWeeksSet(c.tuanHoc);
          if (weekNumber < 1 || !weeksSet.has(weekNumber)) continue;

          // Check if cancelled due to an approved makeup on this exact date
          const cancelledMk = approvedMakeups.find(
            (m) => String(m.maLHP || "").toUpperCase() === String(c.maLHP || "").toUpperCase()
              && String(m.ngayNghi || m.buoiNghi || "").substring(0, 10) === dInfo.iso
          );

          events.push({
            kind: cancelledMk ? "cancelled" : "regular",
            start,
            end: start + count - 1,
            count,
            maLHP: c.maLHP,
            maMonHoc: c.maMonHoc || "",
            tenMonHoc: c.tenMonHoc || c.maLHP,
            nhom: extractNhom(c),
            maPhong: c.maPhong,
            tenPhong: c.tenPhong || c.maPhong,
            sucChua: c.sucChua ?? c.sucChuaPhong,
            tenGV: c.tenGV || c.giangVien || "Chưa phân công",
            siSoHienTai: c.siSoHienTai,
            siSoToiDa: c.siSoToiDa,
            makeupDate: cancelledMk ? String(cancelledMk.ngayDayBu || "").substring(0, 10) : null
          });
        }

        // 2. Approved makeup classes scheduled on this exact date
        for (const m of approvedMakeups) {
          if (String(m.ngayDayBu || "").substring(0, 10) !== dInfo.iso) continue;
          const start = Math.max(1, Math.min(15, Number(m.tietBatDauBu ?? m.tietBD) || 1));
          const count = Math.max(1, Math.min(15 - start + 1, Number(m.soTietBu ?? m.soTiet) || 1));
          const parentCls = classes.find(
            (c) => String(c.maLHP || "").toUpperCase() === String(m.maLHP || "").toUpperCase()
          );
          events.push({
            kind: "makeup",
            start,
            end: start + count - 1,
            count,
            maLHP: m.maLHP,
            maMonHoc: m.maMonHoc || parentCls?.maMonHoc || "",
            tenMonHoc: m.tenMonHoc || parentCls?.tenMonHoc || m.maLHP,
            nhom: extractNhom(m),
            maPhong: m.maPhongBu,
            tenPhong: m.tenPhongBu || m.maPhongBu,
            sucChua: m.sucChuaPhongBu ?? null,
            tenGV: m.tenGV || parentCls?.tenGV || "",
            siSoHienTai: parentCls?.siSoHienTai,
            siSoToiDa: parentCls?.siSoToiDa,
            buoiNghi: String(m.ngayNghi || m.buoiNghi || "").substring(0, 10)
          });
        }

        // Sort by start period then end period descending and merge overlapping spans safely
        events.sort((a, b) => a.start - b.start || b.end - a.end);
        const clusters = [];
        for (const ev of events) {
          const prev = clusters[clusters.length - 1];
          if (prev && ev.start <= prev.end) {
            prev.end = Math.max(prev.end, ev.end);
            prev.events.push(ev);
          } else {
            clusters.push({ start: ev.start, end: ev.end, events: [ev] });
          }
        }

        const spansByStart = new Map();
        const covered = new Set();
        for (const cl of clusters) {
          const span = cl.end - cl.start + 1;
          spansByStart.set(cl.start, { span, events: cl.events });
          for (let p = cl.start + 1; p <= cl.end; p++) covered.add(p);
        }

        return { holiday: null, spansByStart, covered };
      });

      return dayMaps;
    }

    function renderEventCard(ev) {
      const timeRange = getPeriodTimeRange(ev.start, ev.count);
      const roomLine = formatRoomLine(ev.maPhong, ev.tenPhong, ev.sucChua);
      const titleSuffix = ev.maMonHoc ? ` (${ev.maMonHoc})` : "";
      let cardCls = "amis-card";
      let badgeHtml = "";
      let extraNoteHtml = "";

      if (ev.kind === "makeup") {
        cardCls += " amis-card-makeup";
        badgeHtml = `<span class="amis-pill amis-pill-makeup"><i class="bi bi-arrow-repeat me-1"></i>Dạy bù</span>`;
        if (ev.buoiNghi) {
          extraNoteHtml = `<div class="amis-card-subnote text-success">Bù cho ngày nghỉ ${U.formatDateVn(ev.buoiNghi)}</div>`;
        }
      } else if (ev.kind === "cancelled") {
        cardCls += " amis-card-cancelled";
        badgeHtml = `<span class="amis-pill amis-pill-cancelled"><i class="bi bi-calendar-x me-1"></i>Báo nghỉ (Có dạy bù)</span>`;
        if (ev.makeupDate) {
          extraNoteHtml = `<div class="amis-card-subnote text-danger">Học bù ngày ${U.formatDateVn(ev.makeupDate)}</div>`;
        }
      }

      const lecturerExtra = mode === "lecturer" && ev.siSoHienTai != null
        ? ` <span class="amis-size-chip">Sĩ số: ${ev.siSoHienTai}${ev.siSoToiDa ? `/${ev.siSoToiDa}` : ""} SV</span>`
        : "";

      return `
        <article class="${cardCls}">
          ${badgeHtml ? `<div class="amis-card-badge-row">${badgeHtml}</div>` : ""}
          <div class="amis-card-title">${U.escapeHtml(ev.tenMonHoc)}${U.escapeHtml(titleSuffix)}</div>
          <div class="amis-card-line"><strong>Nhóm:</strong> ${U.escapeHtml(ev.nhom)}</div>
          <div class="amis-card-line"><strong>Phòng:</strong> ${U.escapeHtml(roomLine)}</div>
          <div class="amis-card-line"><strong>GV:</strong> ${U.escapeHtml(ev.tenGV || "Chưa phân công")}${lecturerExtra}</div>
          <div class="amis-card-time"><i class="bi bi-clock me-1"></i>${U.escapeHtml(timeRange)}</div>
          ${extraNoteHtml}
        </article>`;
    }

    function renderHeaderRow(dayDates, today, holidays, isFooter) {
      const thDayCells = dayDates.map((d) => {
        const isToday = d.iso === today;
        const holiday = findHolidayForDate(d.iso, holidays);
        const cls = ["amis-day-th"];
        if (isToday) cls.push("amis-today-col");
        if (holiday) cls.push("amis-holiday-th");
        return `
          <th scope="col" class="${cls.join(" ")}">
            <div class="amis-day-name">${U.escapeHtml(d.label)}</div>
            <div class="amis-day-date">(${U.escapeHtml(formatDdMm(d.iso))})</div>
            ${isToday && !isFooter ? '<span class="amis-today-dot">Hôm nay</span>' : ""}
          </th>`;
      }).join("");

      return `
        <tr>
          <th scope="col" class="amis-corner-th amis-sticky-left">
            <button type="button" class="amis-nav-btn" data-amis-nav="prev" title="Tuần trước" aria-label="Tuần trước">
              <i class="bi bi-arrow-left"></i>
            </button>
          </th>
          ${thDayCells}
          <th scope="col" class="amis-corner-th">
            <button type="button" class="amis-nav-btn" data-amis-nav="next" title="Tuần sau" aria-label="Tuần sau">
              <i class="bi bi-arrow-right"></i>
            </button>
          </th>
        </tr>`;
    }

    function render() {
      if (!container || !currentData) return;
      const sem = currentData.semester || {
        maHocKy: currentData.maHocKy || "HK1_2627",
        tenHocKy: currentData.tenHocKy || "Học kỳ hiện tại",
        ngayBatDau: currentData.ngayBatDau,
        ngayKetThuc: currentData.ngayKetThuc
      };
      const semesters = Array.isArray(currentData.semesters) && currentData.semesters.length
        ? currentData.semesters
        : [sem];
      const holidays = parseHolidays(currentData);
      const today = todayIso();
      const weekEndIso = addDaysIso(weekMondayIso, 6);
      const weekNum = computeWeekNumber(weekMondayIso, sem);

      const dayDates = DAY_LABELS.map((d, idx) => ({
        thu: d.thu,
        label: d.label,
        iso: addDaysIso(weekMondayIso, idx)
      }));

      const dayMaps = buildDayBlocks(dayDates, currentData, weekNum, holidays);
      const weekLabel = weekNum >= 1
        ? `Tuần ${weekNum}: ${formatDdMmYyyy(weekMondayIso)} – ${formatDdMmYyyy(weekEndIso)}`
        : `Tuần học: ${formatDdMmYyyy(weekMondayIso)} – ${formatDdMmYyyy(weekEndIso)}`;

      const semOptionsHtml = semesters.map((s) => {
        const selected = s.maHocKy === sem.maHocKy ? "selected" : "";
        return `<option value="${U.escapeHtml(s.maHocKy)}" ${selected}>${U.escapeHtml(s.maHocKy)} — ${U.escapeHtml(s.tenHocKy || s.namHoc || "")}</option>`;
      }).join("");

      const bodyRowsHtml = STU_PERIODS.map((period) => {
        const dayCellsHtml = dayMaps.map((dm, dIdx) => {
          const isToday = dayDates[dIdx].iso === today;
          if (dm.holiday) {
            if (period.num === 1) {
              return `
                <td rowspan="15" style="--amis-span:15" class="amis-cell amis-holiday-cell">
                  <div class="amis-holiday-inner">
                    <div class="amis-holiday-banner">
                      <i class="bi bi-calendar-heart-fill fs-5 d-block mb-1"></i>
                      <div class="fw-bold">Nghỉ lễ</div>
                      <div class="small">${U.escapeHtml(dm.holiday.tenNgayLe)}</div>
                      <div class="text-muted mt-1" style="font-size:11px;">${U.formatDateVn(dayDates[dIdx].iso)}</div>
                    </div>
                  </div>
                </td>`;
            }
            return "";
          }

          if (dm.covered.has(period.num)) {
            return "";
          }

          const cellBlock = dm.spansByStart.get(period.num);
          if (cellBlock) {
            const cardsHtml = cellBlock.events.map((ev) => renderEventCard(ev)).join("");
            return `<td rowspan="${cellBlock.span}" style="--amis-span:${cellBlock.span}" class="amis-cell amis-slot-cell ${isToday ? "amis-today-cell" : ""}"><div class="amis-slot-inner">${cardsHtml}</div></td>`;
          }

          return `<td class="amis-cell amis-empty-cell ${isToday ? "amis-today-cell" : ""}"></td>`;
        }).join("");

        const sessionBreakCls = (period.num === 6 || period.num === 12) ? "amis-session-divider" : "";
        return `
          <tr class="${sessionBreakCls}">
            <th scope="row" class="amis-period-col amis-sticky-left">Tiết ${period.num}</th>
            ${dayCellsHtml}
            <td class="amis-time-col" title="Tiết ${period.num}: ${period.start} – ${period.end}">${period.start}</td>
          </tr>`;
      }).join("");

      const regionTitleId = `amis-grid-caption-${mode}`;
      container.innerHTML = `
        <div class="amis-toolbar">
          <div class="d-flex flex-wrap align-items-center gap-2">
            <label for="amis-sem-select-${mode}" class="fw-semibold mb-0" style="font-size:12.5px;color:var(--stu-navy);">
              <i class="bi bi-funnel-fill text-primary me-1"></i>Học kỳ:
            </label>
            <select id="amis-sem-select-${mode}" class="form-select form-select-sm fw-semibold amis-sem-select">
              ${semOptionsHtml}
            </select>
            <span class="amis-week-pill" id="amis-week-label-${mode}">
              <i class="bi bi-calendar3 me-1"></i>${U.escapeHtml(weekLabel)}
            </span>
            <button type="button" class="btn btn-sm btn-outline-primary fw-semibold" data-amis-nav="today">
              <i class="bi bi-crosshair me-1"></i>Tuần hiện tại
            </button>
          </div>
          <div class="d-flex flex-wrap align-items-center gap-2" style="font-size:11.5px;">
            <span class="amis-legend-chip amis-legend-regular">Chính khóa</span>
            <span class="amis-legend-chip amis-legend-makeup">Dạy bù</span>
            <span class="amis-legend-chip amis-legend-cancelled">Báo nghỉ (Có dạy bù)</span>
            <span class="amis-legend-chip amis-legend-holiday">Nghỉ lễ</span>
          </div>
        </div>

        <div class="table-responsive amis-grid-wrapper" tabindex="0" role="region" aria-labelledby="${regionTitleId}">
          <table class="amis-table mb-0">
            <caption id="${regionTitleId}" class="visually-hidden">
              Thời khóa biểu tuần chuẩn AMIS (${U.escapeHtml(weekLabel)})
            </caption>
            <colgroup>
              <col class="amis-col-edge">
              <col class="amis-col-day">
              <col class="amis-col-day">
              <col class="amis-col-day">
              <col class="amis-col-day">
              <col class="amis-col-day">
              <col class="amis-col-day">
              <col class="amis-col-day">
              <col class="amis-col-edge">
            </colgroup>
            <thead>
              ${renderHeaderRow(dayDates, today, holidays, false)}
            </thead>
            <tbody>
              ${bodyRowsHtml}
            </tbody>
            <tfoot>
              ${renderHeaderRow(dayDates, today, holidays, true)}
            </tfoot>
          </table>
        </div>`;

      // Bind week navigation buttons (top & bottom + Tuần hiện tại)
      container.querySelectorAll('[data-amis-nav="prev"]').forEach((btn) => {
        btn.addEventListener("click", () => {
          weekMondayIso = addDaysIso(weekMondayIso, -7);
          render();
        });
      });
      container.querySelectorAll('[data-amis-nav="next"]').forEach((btn) => {
        btn.addEventListener("click", () => {
          weekMondayIso = addDaysIso(weekMondayIso, 7);
          render();
        });
      });
      container.querySelectorAll('[data-amis-nav="today"]').forEach((btn) => {
        btn.addEventListener("click", () => {
          weekMondayIso = resolveInitialWeekMonday(sem, todayIso());
          render();
        });
      });

      const semSelect = container.querySelector(`#amis-sem-select-${mode}`);
      if (semSelect && typeof onSemesterChange === "function") {
        semSelect.addEventListener("change", async (e) => {
          const nextHk = e.target.value;
          await onSemesterChange(nextHk);
        });
      }
    }

    function setData(data, resetWeek = true) {
      currentData = data;
      if (resetWeek) {
        weekMondayIso = resolveInitialWeekMonday(data?.semester || data, todayIso());
      }
      render();
    }

    return { setData, render };
  }

  return {
    STU_PERIODS,
    DAY_LABELS,
    getPeriodTimeRange,
    parseWeeksSet,
    createController
  };
})();
