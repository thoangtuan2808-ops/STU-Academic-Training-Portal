package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.common.ScheduleConflictUtil;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.ApprovalDao;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.LecturerDao;
import vn.edu.stu.portal.dao.MasterDataDao;
import vn.edu.stu.portal.dao.PlanningDao;
import vn.edu.stu.portal.dao.StudentDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Business service for Module 4 Planning: Course Sections, 3D Conflict Checks (BR-07),
 * Lecturer Assignment, Weekly Timetables, Makeup Classes, 2-Phase DKHP Config,
 * Semester Registration Lock & Debt Generation, and Cancel/Special-Open Proposals
 * (UC-19..UC-22, UC-24 | API-047..054, API-058..059).
 */
public class PlanningService {

    private static final Set<String> ASSIGNABLE_SECTION_STATUSES = Set.of(
            "Dự kiến", "Mở đăng ký", "Đã chốt lớp", "Đang học"
    );
    private static final Set<String> CANCEL_PROPOSAL_TYPES = Set.of(
            "HUY_THIEU_SI_SO", "MO_DAC_THU", "HUY_SAU_CHOT_SO"
    );
    private static final Set<String> VALID_DKHP_PHASES = Set.of(
            "Chưa mở", "Mở ĐK chính thức", "Mở đăng ký chính thức", "Mở điều chỉnh bổ sung", "Đã khóa sổ đăng ký"
    );

    private static volatile PlanningService instance;

    public static PlanningService getInstance() {
        if (instance == null) {
            synchronized (PlanningService.class) {
                if (instance == null) {
                    instance = new PlanningService();
                }
            }
        }
        return instance;
    }

    // ==================== Portal 2 Overview ====================

    public Map<String, Object> getPlanningOverview(AuthPrincipal principal, String maKhoaFilter) throws Exception {
        String effectiveKhoa = resolveKhoaFilter(principal, maKhoaFilter);
        List<Map<String, Object>> semesters = MasterDataDao.getInstance().listSemesters();
        Map<String, Object> currentSemester = semesters.isEmpty() ? new LinkedHashMap<>() : semesters.get(0);
        for (Map<String, Object> s : semesters) {
            String phase = asStr(s.get("trangThaiDotDK"));
            if ("Mở đăng ký chính thức".equals(phase) || "Mở ĐK chính thức".equals(phase)
                    || "Mở điều chỉnh bổ sung".equals(phase)) {
                currentSemester = s;
                break;
            }
        }
        String currentHK = asStr(currentSemester.get("maHocKy"));

        Map<String, Object> vm = new LinkedHashMap<>();
        vm.put("rooms", MasterDataDao.getInstance().listRooms(null, null, null));
        vm.put("lecturers", LecturerDao.getInstance().listLecturers(effectiveKhoa, "Đang giảng dạy", null, null, null, "ASC").getItems());
        vm.put("courses", MasterDataDao.getInstance().listCourses(effectiveKhoa, "Đang áp dụng", null));
        vm.put("semesters", semesters);
        vm.put("sections", PlanningDao.getInstance().listCourseSections(currentHK.isEmpty() ? null : currentHK, effectiveKhoa, null, null, null));
        vm.put("makeupRequests", PlanningDao.getInstance().listMakeupRequests(currentHK.isEmpty() ? null : currentHK, null, null));
        vm.put("currentSemester", currentSemester);
        return vm;
    }

    // ==================== API-047 & API-048: Course Sections & 3D Conflict Check ====================

    public List<Map<String, Object>> listCourseSections(AuthPrincipal principal, String maHocKy, String maKhoa,
                                                        String maMonHoc, String trangThaiLHP, String maGV) throws Exception {
        String effectiveKhoa = resolveKhoaFilter(principal, maKhoa);
        return PlanningDao.getInstance().listCourseSections(maHocKy, effectiveKhoa, maMonHoc, trangThaiLHP, maGV);
    }

    /**
     * API-048: POST /api/v1/course-sections/check-conflict.
     * Validates room capacity (422 ERR-PLAN-002) and 3D Thứ–Tiết–Tuần conflicts across
     * LOP_HOC_PHAN, approved PHIEU_DAY_BU, and TUI_BAI_THI (422 ERR-PLAN-001).
     */
    public Map<String, Object> checkSectionConflict(Map<String, Object> input) throws Exception {
        String maHocKy = req(asStr(input.get("maHocKy")), "maHocKy").toUpperCase(Locale.ROOT);
        String maPhong = req(asStr(input.get("maPhong")), "maPhong").toUpperCase(Locale.ROOT);
        String excludeMaLHP = asStr(input.get("excludeMaLHP")).isEmpty() ? null : asStr(input.get("excludeMaLHP")).toUpperCase(Locale.ROOT);
        String maGV = asStr(input.get("maGV")).isEmpty() ? null : asStr(input.get("maGV")).toUpperCase(Locale.ROOT);
        ScheduleConflictUtil.DayPeriodSpec dp = extractDayPeriodSpec(input);
        Set<Integer> weeks = ScheduleConflictUtil.parseWeeks(req(asStr(input.get("tuanHoc")), "tuanHoc"));
        Integer siSoToiDa = parseNullableInt(input.get("siSoToiDa"));

        try (Connection conn = DataSourceProvider.getConnection()) {
            Map<String, Object> room = MasterDataDao.getInstance().findRoomById(conn, maPhong);
            if (room == null || "Ngừng áp dụng".equals(room.get("trangThai")) || "Bảo trì".equals(room.get("trangThai"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Phòng học [" + maPhong + "] không tồn tại hoặc đang bảo trì.");
            }
            int sucChua = ((Number) room.get("sucChuaToiDa")).intValue();
            if (siSoToiDa != null && siSoToiDa > sucChua) {
                throw AppException.of(ErrorCodes.ERR_PLAN_002,
                        "Sĩ số tối đa (" + siSoToiDa + ") vượt quá sức chứa phòng [" + maPhong + "] (" + sucChua + " chỗ).");
            }

            String tenGV = null;
            if (maGV != null) {
                Map<String, Object> gv = LecturerDao.getInstance().findLecturerById(conn, maGV);
                if (gv != null) tenGV = asStr(gv.get("hoTen"));
            }

            PlanningDao.ConflictDataset ds = PlanningDao.getInstance().loadConflictDataset(conn, maHocKy);
            ScheduleConflictUtil.CandidateSchedule candidate = new ScheduleConflictUtil.CandidateSchedule(
                    excludeMaLHP, null, maPhong, maGV, tenGV,
                    dp.getThu(), dp.getTietBD(), dp.getSoTiet(), weeks, null
            );
            ScheduleConflictUtil.assertNoConflict(candidate, ds.semesterStartDate, ds.sections, ds.approvedMakeups, ds.exams);

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("hasConflict", false);
            out.put("maHocKy", maHocKy);
            out.put("maPhong", maPhong);
            out.put("sucChuaPhong", sucChua);
            out.put("thuTietBDSoTiet", dp.toCanonicalString());
            out.put("tuanHoc", asStr(input.get("tuanHoc")));
            return out;
        }
    }

    public Map<String, Object> createCourseSection(AuthPrincipal actor, Map<String, Object> input) throws Exception {
        String maLHP = req(asStr(input.get("maLHP")), "maLHP").toUpperCase(Locale.ROOT);
        String maHocKy = req(asStr(input.get("maHocKy")), "maHocKy").toUpperCase(Locale.ROOT);
        String maMonHoc = req(asStr(input.get("maMonHoc")), "maMonHoc").toUpperCase(Locale.ROOT);
        String maPhong = req(asStr(input.get("maPhong")), "maPhong").toUpperCase(Locale.ROOT);
        String maGV = asStr(input.get("maGV")).isEmpty() ? null : asStr(input.get("maGV")).toUpperCase(Locale.ROOT);
        ScheduleConflictUtil.DayPeriodSpec dp = extractDayPeriodSpec(input);
        String tuanHoc = req(asStr(input.get("tuanHoc")), "tuanHoc");
        Set<Integer> weeks = ScheduleConflictUtil.parseWeeks(tuanHoc);

        int siSoMin = parseIntOrDefault(input.get("siSoToiThieu"), 20);
        int siSoMax = parseIntOrDefault(input.get("siSoToiDa"), 50);
        if (siSoMin < 1 || siSoMax < siSoMin) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Sĩ số tối thiểu phải >= 1 và nhỏ hơn hoặc bằng sĩ số tối đa.");
        }

        return DataSourceProvider.inTransaction(conn -> {
            if (PlanningDao.getInstance().findSectionById(conn, maLHP) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã lớp học phần [" + maLHP + "] đã tồn tại.");
            }
            Map<String, Object> sem = MasterDataDao.getInstance().findSemesterById(conn, maHocKy);
            if (sem == null) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã học kỳ [" + maHocKy + "] không tồn tại.");
            }
            Map<String, Object> course = MasterDataDao.getInstance().findCourseById(conn, maMonHoc);
            if (course == null || !"Đang áp dụng".equals(course.get("trangThai"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Môn học [" + maMonHoc + "] không tồn tại hoặc đã ngừng áp dụng.");
            }
            Map<String, Object> room = MasterDataDao.getInstance().findRoomById(conn, maPhong);
            if (room == null || "Ngừng áp dụng".equals(room.get("trangThai")) || "Bảo trì".equals(room.get("trangThai"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Phòng học [" + maPhong + "] không tồn tại hoặc không sẵn sàng sử dụng.");
            }
            int sucChua = ((Number) room.get("sucChuaToiDa")).intValue();
            if (siSoMax > sucChua) {
                throw AppException.of(ErrorCodes.ERR_PLAN_002,
                        "Sĩ số tối đa (" + siSoMax + ") vượt quá sức chứa phòng [" + maPhong + "] (" + sucChua + " chỗ).");
            }

            String tenGV = null;
            if (maGV != null) {
                Map<String, Object> gv = LecturerDao.getInstance().findLecturerById(conn, maGV);
                if (gv == null || !"Đang giảng dạy".equals(gv.get("trangThaiGV"))) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Giảng viên [" + maGV + "] không tồn tại hoặc đã ngừng giảng dạy.");
                }
                tenGV = asStr(gv.get("hoTen"));
            }

            PlanningDao.ConflictDataset ds = PlanningDao.getInstance().loadConflictDataset(conn, maHocKy);
            ScheduleConflictUtil.CandidateSchedule candidate = new ScheduleConflictUtil.CandidateSchedule(
                    null, null, maPhong, maGV, tenGV,
                    dp.getThu(), dp.getTietBD(), dp.getSoTiet(), weeks, null
            );
            ScheduleConflictUtil.assertNoConflict(candidate, ds.semesterStartDate, ds.sections, ds.approvedMakeups, ds.exams);

            PlanningDao.getInstance().insertCourseSection(conn, maLHP, maMonHoc, maHocKy, maGV, maPhong,
                    dp.toCanonicalString(), tuanHoc, siSoMin, siSoMax);
            Map<String, Object> created = PlanningDao.getInstance().findSectionById(conn, maLHP);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Mở Lớp học phần dự kiến", "LOP_HOC_PHAN", maLHP, null, created, "UC-19 / API-047.");
            return created;
        });
    }

    public Map<String, Object> updateCourseSection(AuthPrincipal actor, String maLHPRaw, Map<String, Object> input)
            throws Exception {
        String maLHP = req(maLHPRaw, "maLHP").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = PlanningDao.getInstance().findSectionById(conn, maLHP);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp học phần [" + maLHP + "].");
            }
            if ("Đã hủy".equals(old.get("trangThaiLHP")) || "Đã khóa điểm".equals(old.get("trangThaiLHP"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Không thể chỉnh sửa lớp học phần đã hủy hoặc đã khóa điểm.");
            }

            String maHocKy = asStr(old.get("maHocKy"));
            String maPhong = firstNonBlank(asStr(input.get("maPhong")), asStr(old.get("maPhong"))).toUpperCase(Locale.ROOT);
            Map<String, Object> room = MasterDataDao.getInstance().findRoomById(conn, maPhong);
            if (room == null || "Ngừng áp dụng".equals(room.get("trangThai")) || "Bảo trì".equals(room.get("trangThai"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Phòng học [" + maPhong + "] không sẵn sàng sử dụng.");
            }

            int siSoHienTai = ((Number) old.get("siSoHienTai")).intValue();
            int siSoMin = input.containsKey("siSoToiThieu")
                    ? parseIntOrDefault(input.get("siSoToiThieu"), 0) : ((Number) old.get("siSoToiThieu")).intValue();
            int siSoMax = input.containsKey("siSoToiDa")
                    ? parseIntOrDefault(input.get("siSoToiDa"), 0) : ((Number) old.get("siSoToiDa")).intValue();
            if (siSoMin < 1 || siSoMax < siSoMin || siSoMax < siSoHienTai) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Sĩ số tối đa phải >= sĩ số tối thiểu và >= sĩ số hiện tại (" + siSoHienTai + ").");
            }
            int sucChua = ((Number) room.get("sucChuaToiDa")).intValue();
            if (siSoMax > sucChua) {
                throw AppException.of(ErrorCodes.ERR_PLAN_002,
                        "Sĩ số tối đa (" + siSoMax + ") vượt quá sức chứa phòng [" + maPhong + "] (" + sucChua + " chỗ).");
            }

            ScheduleConflictUtil.DayPeriodSpec dp = hasScheduleInput(input)
                    ? extractDayPeriodSpec(input)
                    : ScheduleConflictUtil.parseThuTietSoTiet(asStr(old.get("thuTietBDSoTiet")));
            String tuanHoc = firstNonBlank(asStr(input.get("tuanHoc")), asStr(old.get("tuanHoc")));
            Set<Integer> weeks = ScheduleConflictUtil.parseWeeks(tuanHoc);

            String nextStatus = asStr(old.get("trangThaiLHP"));
            if (parseBool(input.get("openNow")) && "Dự kiến".equals(nextStatus)) {
                nextStatus = "Mở đăng ký";
            } else if (!asStr(input.get("trangThaiLHP")).isEmpty()) {
                nextStatus = asStr(input.get("trangThaiLHP"));
            }

            String maGV = (String) old.get("maGV");
            String tenGV = (String) old.get("tenGV");
            PlanningDao.ConflictDataset ds = PlanningDao.getInstance().loadConflictDataset(conn, maHocKy);
            ScheduleConflictUtil.CandidateSchedule candidate = new ScheduleConflictUtil.CandidateSchedule(
                    maLHP, null, maPhong, maGV, tenGV,
                    dp.getThu(), dp.getTietBD(), dp.getSoTiet(), weeks, null
            );
            ScheduleConflictUtil.assertNoConflict(candidate, ds.semesterStartDate, ds.sections, ds.approvedMakeups, ds.exams);

            PlanningDao.getInstance().updateCourseSection(conn, maLHP, maPhong, dp.toCanonicalString(),
                    tuanHoc, siSoMin, siSoMax, nextStatus);
            Map<String, Object> updated = PlanningDao.getInstance().findSectionById(conn, maLHP);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật Lớp học phần / Sĩ số", "LOP_HOC_PHAN", maLHP, old, updated, "UC-19 / API-047.");
            return updated;
        });
    }

    // ==================== API-049: Assign Lecturer (GVK Faculty Scope + School-wide 3D Conflict) ====================

    public Map<String, Object> assignLecturer(AuthPrincipal actor, String maLHPRaw, String maGVRaw) throws Exception {
        String maLHP = req(maLHPRaw, "maLHP").toUpperCase(Locale.ROOT);
        String maGV = req(maGVRaw, "maGV").toUpperCase(Locale.ROOT);

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> sec = PlanningDao.getInstance().findSectionById(conn, maLHP);
            if (sec == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp học phần [" + maLHP + "].");
            }
            String secStatus = asStr(sec.get("trangThaiLHP"));
            if (!ASSIGNABLE_SECTION_STATUSES.contains(secStatus)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Không thể phân công giảng viên cho lớp đang ở trạng thái [" + secStatus + "].");
            }
            String secKhoa = asStr(sec.get("maKhoa"));
            // GVK Faculty Scope Check (UC-20 / BR-04)
            if (actor.getMaKhoa() != null && !actor.getMaKhoa().isBlank()
                    && !actor.getMaKhoa().equalsIgnoreCase(secKhoa)
                    && !actor.hasPermission("LHP_OPEN_SCHEDULE")) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Giáo vụ Khoa chỉ được phân công giảng viên cho lớp học phần thuộc Khoa [" + actor.getMaKhoa() + "].");
            }

            Map<String, Object> gv = LecturerDao.getInstance().findLecturerById(conn, maGV);
            if (gv == null) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Không tìm thấy giảng viên [" + maGV + "].");
            }
            if (!"Đang giảng dạy".equals(gv.get("trangThaiGV"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Giảng viên [" + maGV + "] đang ở trạng thái Ngừng giảng dạy, không thể phân công (BR-03).");
            }
            if (!secKhoa.equalsIgnoreCase(asStr(gv.get("maKhoa")))) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Giảng viên [" + maGV + "] không thuộc Khoa [" + secKhoa + "] phụ trách môn học này.");
            }

            // School-wide 3D conflict check (LOP_HOC_PHAN + approved PHIEU_DAY_BU + TUI_BAI_THI)
            String maHocKy = asStr(sec.get("maHocKy"));
            ScheduleConflictUtil.DayPeriodSpec dp = ScheduleConflictUtil.parseThuTietSoTiet(asStr(sec.get("thuTietBDSoTiet")));
            Set<Integer> weeks = ScheduleConflictUtil.parseWeeks(asStr(sec.get("tuanHoc")));

            PlanningDao.ConflictDataset ds = PlanningDao.getInstance().loadConflictDataset(conn, maHocKy);
            ScheduleConflictUtil.CandidateSchedule candidate = new ScheduleConflictUtil.CandidateSchedule(
                    maLHP, null, null, maGV, asStr(gv.get("hoTen")),
                    dp.getThu(), dp.getTietBD(), dp.getSoTiet(), weeks, null
            );
            ScheduleConflictUtil.assertNoConflict(candidate, ds.semesterStartDate, ds.sections, ds.approvedMakeups, ds.exams);

            String oldGV = (String) sec.get("maGV");
            PlanningDao.getInstance().assignLecturer(conn, maLHP, maGV);
            Map<String, Object> updated = PlanningDao.getInstance().findSectionById(conn, maLHP);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Phân công Giảng viên giảng dạy LHP", "LOP_HOC_PHAN", maLHP,
                    Map.of("maGV", String.valueOf(oldGV)), Map.of("maGV", maGV), "UC-20 / API-049.");
            return updated;
        });
    }

    // ==================== API-050: Weekly Timetable (Merges LHP + Approved Makeup) ====================

    public Map<String, Object> getMyTimetable(AuthPrincipal principal, String maHocKy) throws Exception {
        if (principal.hasRole("ROLE_SINHVIEN") && !principal.hasRole("ROLE_GIANGVIEN") && !principal.hasRole("ROLE_CVHT")) {
            return PlanningDao.getInstance().loadStudentTimetable(principal.getMaTaiKhoan(), maHocKy);
        }
        return PlanningDao.getInstance().loadLecturerTimetable(principal.getMaTaiKhoan(), maHocKy);
    }

    // ==================== API-051 & API-052: Makeup Classes ====================

    public List<Map<String, Object>> listMakeupRequests(AuthPrincipal principal, String maHocKy, String trangThai)
            throws Exception {
        String gvScope = principal.hasPermission("DAYBU_APPROVE") ? null : principal.getMaTaiKhoan();
        return PlanningDao.getInstance().listMakeupRequests(maHocKy, gvScope, trangThai);
    }

    public Map<String, Object> createMakeupRequest(AuthPrincipal actor, Map<String, Object> input) throws Exception {
        String maLHP = req(asStr(input.get("maLHP")), "maLHP").toUpperCase(Locale.ROOT);
        String maPhongBu = req(asStr(input.get("maPhongBu")), "maPhongBu").toUpperCase(Locale.ROOT);
        LocalDate buoiNghi = ValidationUtil.parseIsoDateOrThrow(asStr(input.get("buoiNghi")), "buoiNghi");
        LocalDate ngayDayBu = ValidationUtil.parseIsoDateOrThrow(asStr(input.get("ngayDayBu")), "ngayDayBu");
        String lyDo = req(asStr(input.get("lyDo")), "lyDo");
        if (lyDo.length() < 5 || lyDo.length() > 300) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Lý do báo nghỉ – dạy bù phải từ 5 đến 300 ký tự.");
        }
        if (ngayDayBu.isBefore(TimeUtil.today())) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Ngày dạy bù phải lớn hơn hoặc bằng ngày hiện tại.");
        }

        ScheduleConflictUtil.PeriodRange periodRange = extractMakeupPeriod(input);

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> sec = PlanningDao.getInstance().findSectionById(conn, maLHP);
            if (sec == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp học phần [" + maLHP + "].");
            }
            String secGv = (String) sec.get("maGV");
            if (secGv == null || !secGv.equalsIgnoreCase(actor.getMaTaiKhoan())) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Bạn chỉ được lập phiếu báo nghỉ – dạy bù cho lớp học phần do mình trực tiếp giảng dạy.");
            }
            if (!"Đang học".equals(sec.get("trangThaiLHP"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Chỉ được lập phiếu báo nghỉ – dạy bù cho lớp đang ở trạng thái Đang học.");
            }

            // Validate buoiNghi matches section weekday & soTiet matches section soTiet
            ScheduleConflictUtil.DayPeriodSpec secDp = ScheduleConflictUtil.parseThuTietSoTiet(asStr(sec.get("thuTietBDSoTiet")));
            if (ScheduleConflictUtil.toThu(buoiNghi) != secDp.getThu()) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Ngày báo nghỉ [" + buoiNghi + "] không trùng Thứ học (Thứ " + secDp.getThu() + ") của lớp [" + maLHP + "].");
            }
            if (periodRange.getSoTiet() != secDp.getSoTiet()) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Số tiết dạy bù (" + periodRange.getSoTiet() + ") phải khớp số tiết buổi nghỉ (" + secDp.getSoTiet() + ").");
            }

            // Validate holiday exclusion
            String maHocKy = asStr(sec.get("maHocKy"));
            Map<String, Object> sem = MasterDataDao.getInstance().findSemesterById(conn, maHocKy);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> holidayMaps = sem == null ? List.of() : (List<Map<String, Object>>) sem.get("holidays");
            ScheduleConflictUtil.HolidayItem hitHoliday = ScheduleConflictUtil.findHolidayOnDate(
                    ngayDayBu, MasterDataService.toHolidayItems(holidayMaps));
            if (hitHoliday != null) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Ngày dạy bù [" + ngayDayBu + "] rơi vào kỳ nghỉ lễ [" + hitHoliday.getTenNgayLe() + "].");
            }

            // Validate room capacity >= SiSoHienTai (422 ERR-PLAN-002)
            Map<String, Object> room = MasterDataDao.getInstance().findRoomById(conn, maPhongBu);
            if (room == null || "Ngừng áp dụng".equals(room.get("trangThai")) || "Bảo trì".equals(room.get("trangThai"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Phòng dạy bù [" + maPhongBu + "] không sẵn sàng sử dụng.");
            }
            int sucChua = ((Number) room.get("sucChuaToiDa")).intValue();
            int siSoHienTai = ((Number) sec.get("siSoHienTai")).intValue();
            if (sucChua < siSoHienTai) {
                throw AppException.of(ErrorCodes.ERR_PLAN_002,
                        "Sức chứa phòng bù [" + maPhongBu + "] (" + sucChua + ") nhỏ hơn sĩ số hiện tại của lớp (" + siSoHienTai + ").");
            }

            // 3D Conflict check (Room & Lecturer across LOP_HOC_PHAN, approved PHIEU_DAY_BU, TUI_BAI_THI)
            PlanningDao.ConflictDataset ds = PlanningDao.getInstance().loadConflictDataset(conn, maHocKy);
            ScheduleConflictUtil.DateWeekSlot slot = ScheduleConflictUtil.toThuAndWeek(ngayDayBu, ds.semesterStartDate);
            ScheduleConflictUtil.CandidateSchedule candidate = new ScheduleConflictUtil.CandidateSchedule(
                    null, null, maPhongBu, actor.getMaTaiKhoan(), asStr(sec.get("tenGV")),
                    slot.getThu(), periodRange.getTietBD(), periodRange.getSoTiet(),
                    Set.of(slot.getWeekNumber()), ngayDayBu
            );
            ScheduleConflictUtil.assertNoConflict(candidate, ds.semesterStartDate, ds.sections, ds.approvedMakeups, ds.exams);

            int newId = PlanningDao.getInstance().insertMakeupRequest(
                    conn, maLHP, actor.getMaTaiKhoan(), maPhongBu, buoiNghi, ngayDayBu,
                    periodRange.toCanonicalString(), lyDo);
            Map<String, Object> created = PlanningDao.getInstance().findMakeupById(conn, newId);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Lập phiếu Báo nghỉ – Dạy bù", "PHIEU_DAY_BU", String.valueOf(newId),
                    null, created, lyDo);
            return created;
        });
    }

    public Map<String, Object> decideMakeupRequest(AuthPrincipal actor, int maPhieuDayBu,
                                                   String actionRaw, String ghiChuRaw) throws Exception {
        String action = req(actionRaw, "action").toUpperCase(Locale.ROOT);
        if (!"APPROVE".equals(action) && !"REJECT".equals(action)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Hành động duyệt dạy bù chỉ chấp nhận APPROVE hoặc REJECT.");
        }
        String ghiChu = ghiChuRaw == null ? "" : ghiChuRaw.trim();
        if ("REJECT".equals(action) && ghiChu.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng nhập ghi chú lý do khi từ chối phiếu dạy bù.");
        }

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> mk = PlanningDao.getInstance().findMakeupById(conn, maPhieuDayBu);
            if (mk == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy phiếu dạy bù #" + maPhieuDayBu + ".");
            }
            if (!"Chờ duyệt dạy bù".equals(mk.get("trangThai"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Phiếu dạy bù #" + maPhieuDayBu + " đã được xử lý trước đó (" + mk.get("trangThai") + ").");
            }

            String nextStatus;
            if ("APPROVE".equals(action)) {
                String maLHP = asStr(mk.get("maLHP"));
                String maHocKy = asStr(mk.get("maHocKy"));
                String maPhongBu = asStr(mk.get("maPhongBu"));
                String maGV = asStr(mk.get("maGV"));
                LocalDate ngayDayBu = ValidationUtil.parseIsoDateOrThrow(asStr(mk.get("ngayDayBu")), "ngayDayBu");
                ScheduleConflictUtil.PeriodRange pr = ScheduleConflictUtil.parseTietBDSoTiet(asStr(mk.get("tietBD_SoTiet")));

                Map<String, Object> sec = PlanningDao.getInstance().findSectionById(conn, maLHP);
                Map<String, Object> room = MasterDataDao.getInstance().findRoomById(conn, maPhongBu);
                int sucChua = room == null ? 0 : ((Number) room.get("sucChuaToiDa")).intValue();
                int siSoHienTai = sec == null ? 0 : ((Number) sec.get("siSoHienTai")).intValue();
                if (sucChua < siSoHienTai) {
                    throw AppException.of(ErrorCodes.ERR_PLAN_002,
                            "Sức chứa phòng bù [" + maPhongBu + "] (" + sucChua + ") nhỏ hơn sĩ số hiện tại (" + siSoHienTai + ").");
                }

                // Re-verify 3D conflicts at approval time!
                PlanningDao.ConflictDataset ds = PlanningDao.getInstance().loadConflictDataset(conn, maHocKy);
                ScheduleConflictUtil.DateWeekSlot slot = ScheduleConflictUtil.toThuAndWeek(ngayDayBu, ds.semesterStartDate);
                ScheduleConflictUtil.CandidateSchedule candidate = new ScheduleConflictUtil.CandidateSchedule(
                        null, maPhieuDayBu, maPhongBu, maGV, asStr(mk.get("tenGV")),
                        slot.getThu(), pr.getTietBD(), pr.getSoTiet(), Set.of(slot.getWeekNumber()), ngayDayBu
                );
                ScheduleConflictUtil.assertNoConflict(candidate, ds.semesterStartDate, ds.sections, ds.approvedMakeups, ds.exams);

                nextStatus = "Đã duyệt dạy bù";
            } else {
                nextStatus = "Từ chối";
            }

            PlanningDao.getInstance().decideMakeupRequest(conn, maPhieuDayBu, nextStatus,
                    ghiChu.isEmpty() ? ("APPROVE".equals(action) ? "Đã kiểm tra phòng trống và duyệt dạy bù." : ghiChu) : ghiChu);
            Map<String, Object> updated = PlanningDao.getInstance().findMakeupById(conn, maPhieuDayBu);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), actor.getMaTaiKhoan(),
                    "Phê duyệt phiếu Báo nghỉ – Dạy bù", "PHIEU_DAY_BU", String.valueOf(maPhieuDayBu),
                    Map.of("trangThai", mk.get("trangThai")), Map.of("trangThai", nextStatus),
                    ghiChu.isEmpty() ? "UC-21 / API-052." : ghiChu);
            return updated;
        });
    }

    // ==================== API-053 & API-054: 2-Phase DKHP Config & Atomic Semester Lock ====================

    public Map<String, Object> configureRegistrationPeriods(AuthPrincipal actor, String maHocKyRaw,
                                                            Map<String, Object> body) throws Exception {
        String maHK = req(maHocKyRaw, "maHocKy").toUpperCase(Locale.ROOT);
        String requestedPhase = asStr(body.get("trangThaiDotDK"));
        if ("Đã khóa sổ đăng ký".equals(requestedPhase)) {
            // Seamlessly honor API-054 atomic lock if triggered through Portal 2 phase stepper
            return lockSemesterRegistrations(actor, maHK);
        }

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> sem = MasterDataDao.getInstance().findSemesterById(conn, maHK);
            if (sem == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHK + "].");
            }
            String currentPhase = asStr(sem.get("trangThaiDotDK"));
            if ("Đã khóa sổ đăng ký".equals(currentPhase)) {
                throw AppException.of(ErrorCodes.ERR_FIN_003,
                        "Học kỳ [" + maHK + "] đã khóa sổ đăng ký, không thể thay đổi đợt ĐKHP.");
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> mocMap = new LinkedHashMap<>((Map<String, Object>) sem.get("mocDKHP_DRL"));

            String d1StartStr = firstNonBlank(asStr(body.get("dotChinhStart")), asStr(mocMap.get("dotChinhStart")));
            String d1EndStr = firstNonBlank(asStr(body.get("dotChinhEnd")), asStr(mocMap.get("dotChinhEnd")));
            String d2StartStr = firstNonBlank(asStr(body.get("dotDieuChinhStart")), asStr(mocMap.get("dotDieuChinhStart")));
            String d2EndStr = firstNonBlank(asStr(body.get("dotDieuChinhEnd")), asStr(mocMap.get("dotDieuChinhEnd")));

            LocalDateTime d1Start = d1StartStr.isEmpty() ? null : ValidationUtil.parseIsoDateTimeOrThrow(d1StartStr, "dotChinhStart", false);
            LocalDateTime d1End = d1EndStr.isEmpty() ? null : ValidationUtil.parseIsoDateTimeOrThrow(d1EndStr, "dotChinhEnd", true);
            LocalDateTime d2Start = d2StartStr.isEmpty() ? null : ValidationUtil.parseIsoDateTimeOrThrow(d2StartStr, "dotDieuChinhStart", false);
            LocalDateTime d2End = d2EndStr.isEmpty() ? null : ValidationUtil.parseIsoDateTimeOrThrow(d2EndStr, "dotDieuChinhEnd", true);

            if (d1Start != null && d1End != null && !d1Start.isBefore(d1End)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "dotChinhStart phải nhỏ hơn dotChinhEnd.");
            }
            if (d2Start != null && d2End != null && !d2Start.isBefore(d2End)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "dotDieuChinhStart phải nhỏ hơn dotDieuChinhEnd.");
            }
            if (d1End != null && d2Start != null && d2Start.isBefore(d1End)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "dotDieuChinhStart phải lớn hơn hoặc bằng dotChinhEnd.");
            }

            String chotStr = asStr(sem.get("ngayChotSoDK"));
            if (!chotStr.isEmpty() && d2End != null) {
                LocalDateTime ngayChot = ValidationUtil.parseIsoDateTimeOrThrow(chotStr, "ngayChotSoDK", true);
                if (d2End.isAfter(ngayChot)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Thời điểm kết thúc Đợt điều chỉnh bổ sung (dotDieuChinhEnd) không được vượt quá NgayChotSoDK.");
                }
            }

            if (d1Start != null) mocMap.put("dotChinhStart", TimeUtil.formatIso(d1Start));
            if (d1End != null) mocMap.put("dotChinhEnd", TimeUtil.formatIso(d1End));
            if (d2Start != null) mocMap.put("dotDieuChinhStart", TimeUtil.formatIso(d2Start));
            if (d2End != null) mocMap.put("dotDieuChinhEnd", TimeUtil.formatIso(d2End));
            if (body.get("cohortWindows") != null) {
                mocMap.put("cohortWindows", body.get("cohortWindows"));
            }

            String nextPhase = requestedPhase.isEmpty() ? currentPhase : requestedPhase;
            if (!VALID_DKHP_PHASES.contains(nextPhase)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Trạng thái đợt đăng ký không hợp lệ: " + nextPhase);
            }

            PlanningDao.getInstance().updateRegistrationPeriodsAndPhase(conn, maHK, JsonUtil.toJson(mocMap), nextPhase);

            int openedSections = 0;
            if ("Mở đăng ký chính thức".equals(nextPhase) || "Mở ĐK chính thức".equals(nextPhase)) {
                openedSections = PlanningDao.getInstance().openEligibleDraftSections(conn, maHK);
            }

            Map<String, Object> updated = MasterDataDao.getInstance().findSemesterById(conn, maHK);
            updated.put("openedSectionsCount", openedSections);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cấu hình 2 đợt ĐKHP học kỳ", "NAM_HOC_HOC_KY", maHK,
                    Map.of("trangThaiDotDK", currentPhase),
                    Map.of("trangThaiDotDK", nextPhase, "openedSectionsCount", openedSections),
                    "UC-22 / API-053.");
            return updated;
        });
    }

    /**
     * API-054: POST /api/v1/semesters/{maHK}/lock-registrations (Atomic Transaction).
     * Blocks if any section is stuck in 'Chờ duyệt hủy' (409 ERR-VAL-001).
     * Locks semester & fee config (BR-09), locks open sections -> 'Đã chốt lớp',
     * generates CONG_NO_HOC_KY ('Chờ thanh toán', CoDangKyBHTN=0, BHYT exemption BR-10, HeSoHocPhi).
     */
    public Map<String, Object> lockSemesterRegistrations(AuthPrincipal actor, String maHocKyRaw) throws Exception {
        String maHK = req(maHocKyRaw, "maHocKy").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> sem = MasterDataDao.getInstance().findSemesterById(conn, maHK);
            if (sem == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHK + "].");
            }
            if ("Đã khóa sổ đăng ký".equals(sem.get("trangThaiDotDK"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Học kỳ [" + maHK + "] đã được chốt sổ đăng ký trước đó.");
            }
            int pendingCancel = PlanningDao.getInstance().countPendingCancelSections(conn, maHK);
            if (pendingCancel > 0) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Không thể chốt sổ ĐKHP! Còn " + pendingCancel
                                + " lớp học phần đang ở trạng thái 'Chờ duyệt hủy' cần Trưởng P.ĐT phê duyệt trước.");
            }

            BigDecimal donGiaTC = (BigDecimal) sem.get("donGiaTinChi");
            BigDecimal phiBHYT = (BigDecimal) sem.get("phiBHYT");
            PlanningDao.SemesterLockResult lockRes = PlanningDao.getInstance()
                    .lockSemesterAndGenerateDebts(conn, maHK, donGiaTC, phiBHYT);

            Map<String, Object> updatedSem = MasterDataDao.getInstance().findSemesterById(conn, maHK);
            updatedSem.put("lockedSectionsCount", lockRes.lockedSectionsCount);
            updatedSem.put("generatedDebtsCount", lockRes.generatedDebtsCount);
            updatedSem.put("totalReceivable", lockRes.totalReceivable);

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Chốt sổ ĐKHP học kỳ & Sinh công nợ", "NAM_HOC_HOC_KY", maHK,
                    Map.of("trangThaiDotDK", sem.get("trangThaiDotDK")),
                    Map.of("trangThaiDotDK", "Đã khóa sổ đăng ký",
                            "lockedSectionsCount", lockRes.lockedSectionsCount,
                            "generatedDebtsCount", lockRes.generatedDebtsCount,
                            "totalReceivable", lockRes.totalReceivable),
                    "Khóa sổ ĐKHP, khóa cứng biểu phí (BR-09) và sinh bảng kê công nợ (CoDangKyBHTN=0, BR-10 – UC-22 / API-054).");
            return updatedSem;
        });
    }

    // ==================== API-058 & API-059: Under-enrolled Sections & Cancel Proposals ====================

    public List<Map<String, Object>> listUnderEnrolledSections(String maHocKy, boolean includePostLock) throws Exception {
        String effectiveHK = maHocKy;
        if (effectiveHK == null || effectiveHK.isBlank()) {
            try (Connection conn = DataSourceProvider.getConnection()) {
                effectiveHK = StudentDao.getInstance().findCurrentActiveSemesterCode(conn);
            }
        }
        return PlanningDao.getInstance().listUnderEnrolledSections(effectiveHK, includePostLock);
    }

    public Map<String, Object> createCancelSectionsRequest(AuthPrincipal actor, List<String> maLHPList,
                                                           String loaiDeXuatRaw, String lyDoRaw,
                                                           String evidenceName, byte[] evidenceBytes,
                                                           String fallbackFileRef) throws Exception {
        if (maLHPList == null || maLHPList.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng chọn ít nhất 01 lớp học phần để lập tờ trình.");
        }
        String loaiDeXuat = req(loaiDeXuatRaw, "loaiDeXuat").toUpperCase(Locale.ROOT);
        if (!CANCEL_PROPOSAL_TYPES.contains(loaiDeXuat)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Loại đề xuất chỉ chấp nhận: HUY_THIEU_SI_SO, MO_DAC_THU hoặc HUY_SAU_CHOT_SO.");
        }
        String lyDo = req(lyDoRaw, "lyDo");
        if (lyDo.length() < 5 || lyDo.length() > 500) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Lý do lập tờ trình phải từ 5 đến 500 ký tự.");
        }

        String fileRef = (fallbackFileRef != null && !fallbackFileRef.isBlank()) ? fallbackFileRef.trim() : null;
        if (evidenceBytes != null && evidenceBytes.length > 0) {
            FileStorageService.StoredFile stored = FileStorageService.getInstance()
                    .store(evidenceName, evidenceBytes, FileStorageService.FileCategory.EXAM_EVIDENCE);
            fileRef = stored.getGuidFileName();
        }
        final String finalFileRef = fileRef;

        List<String> cleanCodes = new ArrayList<>();
        for (String code : maLHPList) {
            if (code != null && !code.isBlank()) {
                cleanCodes.add(code.trim().toUpperCase(Locale.ROOT));
            }
        }

        return DataSourceProvider.inTransaction(conn -> {
            List<String> prevSummaries = new ArrayList<>();
            for (String code : cleanCodes) {
                Map<String, Object> sec = PlanningDao.getInstance().findSectionById(conn, code);
                if (sec == null) {
                    throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp học phần [" + code + "].");
                }
                String status = asStr(sec.get("trangThaiLHP"));
                int cur = ((Number) sec.get("siSoHienTai")).intValue();
                int min = ((Number) sec.get("siSoToiThieu")).intValue();

                if ("HUY_SAU_CHOT_SO".equals(loaiDeXuat)) {
                    if (!"Đã chốt lớp".equals(status) && !"Đang học".equals(status)) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001,
                                "Lớp [" + code + "] không ở trạng thái 'Đã chốt lớp' hoặc 'Đang học' để hủy sau chốt sổ.");
                    }
                } else {
                    if (!"Mở đăng ký".equals(status) && !"Chờ duyệt hủy".equals(status)) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001,
                                "Lớp [" + code + "] hiện ở trạng thái [" + status + "], không hợp lệ để lập tờ trình thiếu sĩ số.");
                    }
                    if (cur >= min) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001,
                                "Lớp [" + code + "] đã đủ sĩ số tối thiểu (" + cur + "/" + min + ").");
                    }
                }
                prevSummaries.add(code + ":" + status + "(" + cur + "/" + min + ")");
                PlanningDao.getInstance().updateSectionStatus(conn, code, "Chờ duyệt hủy");
            }

            String loaiToTrinh;
            String tieuDe;
            String deXuat;
            if ("MO_DAC_THU".equals(loaiDeXuat)) {
                loaiToTrinh = "Mở lớp đặc thù";
                tieuDe = "Đề nghị mở lớp đặc thù (" + cleanCodes.size() + " LHP dưới sĩ số tối thiểu)";
                deXuat = "Mở đăng ký (Mở đặc thù)";
            } else if ("HUY_SAU_CHOT_SO".equals(loaiDeXuat)) {
                loaiToTrinh = "Hủy lớp sau chốt sổ";
                tieuDe = "Đề nghị hủy lớp bất khả kháng sau chốt sổ (" + cleanCodes.size() + " LHP – sinh phiếu hoàn phí)";
                deXuat = "Đã hủy + Tự động sinh PHIEU_HOAN_PHI";
            } else {
                loaiToTrinh = "Hủy lớp học phần";
                tieuDe = "Đề nghị hủy " + cleanCodes.size() + " lớp học phần thiếu sĩ số";
                deXuat = "Đã hủy (Giải phóng phòng học & giảng viên)";
            }

            String refCodes = String.join(",", cleanCodes);
            int maToTrinh = ApprovalDao.getInstance().insertProposal(
                    conn, actor.getMaTaiKhoan(), loaiToTrinh, refCodes, tieuDe,
                    String.join("; ", prevSummaries), deXuat, lyDo, finalFileRef, null, "Chờ Trưởng P.ĐT duyệt"
            );
            Map<String, Object> created = ApprovalDao.getInstance().findById(conn, maToTrinh);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Lập tờ trình " + loaiToTrinh, "TO_TRINH_PHE_DUYET", String.valueOf(maToTrinh),
                    prevSummaries, Map.of("loaiDeXuat", loaiDeXuat, "maLHPList", cleanCodes), lyDo);
            return created;
        });
    }

    // ==================== Helpers ====================

    private static String resolveKhoaFilter(AuthPrincipal principal, String requestedKhoa) {
        if (!principal.hasPermission("LHP_OPEN_SCHEDULE") && !principal.hasPermission("MASTER_ORG_MANAGE")
                && principal.hasRole("ROLE_GIAOVUKHOA") && principal.getMaKhoa() != null) {
            return principal.getMaKhoa();
        }
        return (requestedKhoa == null || requestedKhoa.isBlank() || "ALL".equalsIgnoreCase(requestedKhoa))
                ? null : requestedKhoa.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean hasScheduleInput(Map<String, Object> input) {
        return input.containsKey("thuTietBDSoTiet") || input.containsKey("thu_TietBD_SoTiet")
                || input.containsKey("thu") || input.containsKey("tietBD") || input.containsKey("tietBatDau");
    }

    private static ScheduleConflictUtil.DayPeriodSpec extractDayPeriodSpec(Map<String, Object> input) {
        String combined = firstNonBlank(asStr(input.get("thuTietBDSoTiet")), asStr(input.get("thu_TietBD_SoTiet")));
        if (!combined.isEmpty()) {
            return ScheduleConflictUtil.parseThuTietSoTiet(combined);
        }
        int thu = parseIntOrDefault(input.get("thu"), -1);
        int tietBD = input.containsKey("tietBD")
                ? parseIntOrDefault(input.get("tietBD"), -1)
                : parseIntOrDefault(input.get("tietBatDau"), -1);
        int soTiet = parseIntOrDefault(input.get("soTiet"), -1);
        return new ScheduleConflictUtil.DayPeriodSpec(thu, tietBD, soTiet);
    }

    private static ScheduleConflictUtil.PeriodRange extractMakeupPeriod(Map<String, Object> input) {
        String combined = firstNonBlank(asStr(input.get("tietBD_SoTiet")), asStr(input.get("tietBDSoTiet")));
        if (!combined.isEmpty()) {
            return ScheduleConflictUtil.parseTietBDSoTiet(combined);
        }
        int tietBD = input.containsKey("tietBD")
                ? parseIntOrDefault(input.get("tietBD"), -1)
                : parseIntOrDefault(input.get("tietBatDau"), -1);
        int soTiet = parseIntOrDefault(input.get("soTiet"), -1);
        return new ScheduleConflictUtil.PeriodRange(tietBD, soTiet);
    }

    private static String req(String val, String field) {
        if (val == null || val.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Trường bắt buộc [" + field + "] không được để trống.");
        }
        return val.trim();
    }

    private static String asStr(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static String firstNonBlank(String... vals) {
        for (String v : vals) {
            if (v != null && !v.isBlank()) return v.trim();
        }
        return "";
    }

    private static Integer parseNullableInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).intValue();
        String s = String.valueOf(o).trim();
        if (s.isEmpty()) return null;
        try { return Integer.parseInt(s); }
        catch (NumberFormatException e) { throw AppException.of(ErrorCodes.ERR_VAL_001, "Giá trị số nguyên không hợp lệ: " + s); }
    }

    private static int parseIntOrDefault(Object o, int def) {
        Integer v = parseNullableInt(o);
        return v != null ? v : def;
    }

    private static boolean parseBool(Object o) {
        if (o instanceof Boolean) return (Boolean) o;
        if (o == null) return false;
        String s = String.valueOf(o).trim();
        return "true".equalsIgnoreCase(s) || "1".equals(s);
    }
}
