package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ExcelReportUtil;
import vn.edu.stu.portal.common.GradeCalculationUtil;
import vn.edu.stu.portal.common.ScheduleConflictUtil;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.common.VietQrEmvCoUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.AppealAndApprovalDao;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.ExamDao;
import vn.edu.stu.portal.dao.LecturerDao;
import vn.edu.stu.portal.dao.MasterDataDao;
import vn.edu.stu.portal.dao.PlanningDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Business service for Module 6 Part B: Exam Nominations, Paper Handover, Eligibility (BR-12/23),
 * Exam Rooms, Blind Phach Generation (BM-EXAM-01/02), Strictly Anonymous Blind Grading (BR-13),
 * Atomic Merge & Publish (BR-14 + CPA), and Student Exam Schedule & Transcript (UC-33..UC-36 | API-078..087).
 */
public class ExamService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] PHACH_LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final Set<String> VALID_NOMINATION_ROLES = Set.of("COI_THI", "CHAM_THI_CUOI_KY", "CHAM_PHUC_KHAO");
    private static final Pattern ISO_DATE_IN_TEXT = Pattern.compile("(\\d{4}-\\d{2}-\\d{2})");
    private static final Pattern VN_DATE_IN_TEXT = Pattern.compile("(\\d{1,2})/(\\d{1,2})/(\\d{4})");

    private static volatile ExamService instance;

    public static ExamService getInstance() {
        if (instance == null) {
            synchronized (ExamService.class) {
                if (instance == null) {
                    instance = new ExamService();
                }
            }
        }
        return instance;
    }

    // ==================== Portal 2 Exams Overview ====================

    public Map<String, Object> getExamsOverview(AuthPrincipal principal, String requestedKhoa) throws Exception {
        String effectiveKhoa = resolveKhoaScope(principal, requestedKhoa);
        try (Connection conn = DataSourceProvider.getConnection()) {
            Map<String, Object> vm = new LinkedHashMap<>();
            vm.put("nominations", ExamDao.getInstance().listNominationsAdmin(conn, effectiveKhoa));
            vm.put("examBags", ExamDao.getInstance().listAllBagsAdmin(conn, effectiveKhoa));
            vm.put("gradeAppeals", AppealAndApprovalDao.getInstance().listAppeals(conn, null, effectiveKhoa, null, null));
            vm.put("sections", PlanningDao.getInstance().listCourseSections(null, effectiveKhoa, null, null, null));
            vm.put("lecturers", LecturerDao.getInstance()
                    .listLecturers(effectiveKhoa, "Đang giảng dạy", null, null, null, "ASC").getItems());
            return vm;
        }
    }

    // ==================== API-078 & API-079: GVK Nominations & Paper Handover ====================

    @SuppressWarnings("unchecked")
    public Map<String, Object> saveNominations(AuthPrincipal actor, Map<String, Object> body) throws Exception {
        String maLHP = asStr(body.get("maLHP")).toUpperCase(Locale.ROOT);
        String maHocKy = asStr(body.get("maHocKy")).toUpperCase(Locale.ROOT);

        List<String> coiThiCodes = toUpperList(body.get("coiThiCodes"));
        List<String> chamThiCodes = toUpperList(body.get("chamThiCodes"));
        List<String> phucKhaoCodes = toUpperList(body.get("phucKhaoCodes"));

        // Also support FRS API-078 format: { maHocKy, vaiTroDeCu: [...], maGVList: [...] }
        List<String> genericGvList = toUpperList(body.get("maGVList"));
        List<String> vaiTroList = toUpperList(body.get("vaiTroDeCu"));
        if (!genericGvList.isEmpty()) {
            if (vaiTroList.isEmpty()) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Vui lòng chọn vaiTroDeCu trong {COI_THI, CHAM_THI_CUOI_KY, CHAM_PHUC_KHAO}.");
            }
            for (String vt : vaiTroList) {
                if (!VALID_NOMINATION_ROLES.contains(vt)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Vai trò đề cử không hợp lệ: " + vt);
                }
                if ("COI_THI".equals(vt)) coiThiCodes.addAll(genericGvList);
                if ("CHAM_THI_CUOI_KY".equals(vt)) chamThiCodes.addAll(genericGvList);
                if ("CHAM_PHUC_KHAO".equals(vt)) phucKhaoCodes.addAll(genericGvList);
            }
        }

        Set<String> allGvCodes = new LinkedHashSet<>();
        allGvCodes.addAll(coiThiCodes);
        allGvCodes.addAll(chamThiCodes);
        allGvCodes.addAll(phucKhaoCodes);
        if (allGvCodes.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng chọn ít nhất 01 giảng viên để đề cử coi/chấm thi.");
        }

        return DataSourceProvider.inTransaction(conn -> {
            String targetKhoa = actor.getMaKhoa();
            String effectiveHK = maHocKy;
            String tenMonHoc = "";

            if (!maLHP.isEmpty()) {
                Map<String, Object> sec = PlanningDao.getInstance().findSectionById(conn, maLHP);
                if (sec == null) {
                    throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp học phần [" + maLHP + "].");
                }
                String secKhoa = asStr(sec.get("maKhoa"));
                if (actor.getMaKhoa() != null && !actor.getMaKhoa().isBlank()
                        && !actor.getMaKhoa().equalsIgnoreCase(secKhoa)
                        && !actor.hasPermission("EXAM_ROOM_PHACH_MANAGE")) {
                    throw AppException.of(ErrorCodes.ERR_RBAC_003,
                            "Giáo vụ Khoa chỉ được đề cử giảng viên cho lớp thuộc Khoa [" + actor.getMaKhoa() + "].");
                }
                targetKhoa = secKhoa;
                effectiveHK = asStr(sec.get("maHocKy"));
                tenMonHoc = asStr(sec.get("tenMonHoc"));
            }

            if (targetKhoa == null || targetKhoa.isBlank()) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Không xác định được mã Khoa đề cử.");
            }

            // Strictly validate EVERY lecturer: belongs to targetKhoa (403 ERR-RBAC-003) & TrangThaiGV == 'Đang giảng dạy' (400 ERR-VAL-001)
            for (String maGV : allGvCodes) {
                Map<String, Object> gv = LecturerDao.getInstance().findLecturerById(conn, maGV);
                if (gv == null) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Không tìm thấy giảng viên [" + maGV + "].");
                }
                if (!targetKhoa.equalsIgnoreCase(asStr(gv.get("maKhoa")))) {
                    throw AppException.of(ErrorCodes.ERR_RBAC_003,
                            "Giảng viên [" + maGV + "] không thuộc Khoa [" + targetKhoa + "], không được phép đề cử.");
                }
                if (!"Đang giảng dạy".equals(gv.get("trangThaiGV"))) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Giảng viên [" + maGV + "] đang ở trạng thái Ngừng giảng dạy, không thể đề cử coi/chấm thi.");
                }
            }

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("maLHP", maLHP);
            payload.put("tenMonHoc", tenMonHoc);
            payload.put("maHocKy", effectiveHK);
            payload.put("maKhoa", targetKhoa);
            payload.put("coiThiCodes", new ArrayList<>(new LinkedHashSet<>(coiThiCodes)));
            payload.put("chamThiCodes", new ArrayList<>(new LinkedHashSet<>(chamThiCodes)));
            payload.put("phucKhaoCodes", new ArrayList<>(new LinkedHashSet<>(phucKhaoCodes)));
            payload.put("gvCoiThiDeCu", String.join(", ", new LinkedHashSet<>(coiThiCodes)));
            payload.put("gvChamThiDeCu", String.join(", ", new LinkedHashSet<>(chamThiCodes)));
            payload.put("gvPhucKhaoDeCu", String.join(", ", new LinkedHashSet<>(phucKhaoCodes)));
            payload.put("nominatedGraderCodes", new ArrayList<>(new LinkedHashSet<>(chamThiCodes)));
            payload.put("daBanGiaoDeThi", !maLHP.isEmpty() && ExamDao.getInstance().isPaperHandedOver(conn, maLHP));

            String recordKey = !maLHP.isEmpty() ? maLHP : (effectiveHK + ":" + targetKhoa);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "EXAM_NOMINATION", !maLHP.isEmpty() ? "LOP_HOC_PHAN" : "NAM_HOC_HOC_KY",
                    recordKey, null, payload, "Giáo vụ Khoa đề cử giảng viên coi/chấm thi & phúc khảo (UC-33 / API-078).");
            return payload;
        });
    }

    public Map<String, Object> confirmPaperHandover(AuthPrincipal actor, String maLHPRaw, boolean handedOver)
            throws Exception {
        String maLHP = requireCode(maLHPRaw, "maLHP");
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> sec = PlanningDao.getInstance().findSectionById(conn, maLHP);
            if (sec == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp học phần [" + maLHP + "].");
            }
            String secKhoa = asStr(sec.get("maKhoa"));
            if (actor.getMaKhoa() != null && !actor.getMaKhoa().isBlank()
                    && !actor.getMaKhoa().equalsIgnoreCase(secKhoa)
                    && !actor.hasPermission("EXAM_ROOM_PHACH_MANAGE")) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Giáo vụ Khoa chỉ được xác nhận bàn giao đề thi cho môn học thuộc Khoa [" + actor.getMaKhoa() + "].");
            }

            int updatedBags = ExamDao.getInstance().updateBagsPaperHandover(conn, maLHP, handedOver);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maLHP", maLHP);
            out.put("tenMonHoc", sec.get("tenMonHoc"));
            out.put("maKhoa", secKhoa);
            out.put("coBanGiaoDeThi", handedOver);
            out.put("daBanGiaoDeThi", handedOver);
            out.put("updatedBagsCount", updatedBags);
            out.put("confirmedAt", TimeUtil.nowIso());

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "EXAM_PAPER_HANDOVER", "LOP_HOC_PHAN", maLHP,
                    null, out, "Xác nhận bàn giao đề thi gốc/dự phòng cho Phòng Đào tạo (UC-33 / API-079).");
            return out;
        });
    }

    // ==================== API-080: Run Eligibility & Optional Bag Creation + BM-EXAM-01 ====================

    public Map<String, Object> runEligibility(AuthPrincipal actor, Map<String, Object> body) throws Exception {
        String maLHP = requireCode(asStr(body.get("maLHP")), "maLHP");
        String maPhongThi = firstNonBlank(asStr(body.get("maPhongThi")), asStr(body.get("phongThi"))).toUpperCase(Locale.ROOT);
        String ngayThiStr = asStr(body.get("ngayThi"));
        String caThiStr = asStr(body.get("caThi"));
        String ngayCaThiStr = asStr(body.get("ngayCaThi"));
        String cbct1 = firstNonBlank(asStr(body.get("canBoCoiThi1")), asStr(body.get("cbct1")));
        String cbct2 = firstNonBlank(asStr(body.get("canBoCoiThi2")), asStr(body.get("cbct2")));

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> sec = PlanningDao.getInstance().findSectionById(conn, maLHP);
            if (sec == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp học phần [" + maLHP + "].");
            }
            String status = asStr(sec.get("trangThaiLHP"));
            if (!"Chờ điểm thi".equals(status)) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Chỉ được xét điều kiện dự thi khi lớp đã khóa điểm danh buổi cuối (trạng thái 'Chờ điểm thi', hiện tại: " + status + ").");
            }
            String maHocKy = asStr(sec.get("maHocKy"));

            ExamDao.EligibilityRunSummary sum = ExamDao.getInstance().runEligibilityForSection(conn, maLHP, maHocKy);
            List<Map<String, Object>> students = ExamDao.getInstance().listStudentsForBmExam01(conn, maLHP, null);

            Map<String, Object> createdBag = null;
            if (!maPhongThi.isEmpty()) {
                LocalDate parsedNgayThi = resolveExamDate(ngayThiStr, ngayCaThiStr);
                String parsedCaThi = resolveExamShift(caThiStr, ngayCaThiStr);
                validateRoomAndExamConflicts(conn, maHocKy, maPhongThi, parsedNgayThi, parsedCaThi, cbct1, cbct2);

                String maTui = generateBagCode(conn, maHocKy, asStr(sec.get("maMonHoc")));
                boolean handedOver = ExamDao.getInstance().isPaperHandedOver(conn, maLHP);
                ExamDao.getInstance().insertExamBag(conn, maTui, maLHP, maPhongThi, parsedNgayThi,
                        parsedCaThi, cbct1, cbct2, handedOver);
                createdBag = ExamDao.getInstance().findBagById(conn, maTui);
            }

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Xét điều kiện dự thi (BR-12 & BR-23)", "LOP_HOC_PHAN", maLHP,
                    null, Map.of("total", sum.totalStudents, "eligible", sum.eligibleCount,
                            "banned", sum.bannedCount, "feeCommitment", sum.feeCommitmentCount),
                    "Xét cấm thi (>20% vắng KP) & gắn cờ bản cam kết học phí (không cấm thi nợ HP – API-080).");

            if (createdBag != null) {
                createdBag.put("eligibilitySummary", Map.of(
                        "totalStudents", sum.totalStudents,
                        "eligibleCount", sum.eligibleCount,
                        "bannedCount", sum.bannedCount,
                        "feeCommitmentCount", sum.feeCommitmentCount
                ));
                createdBag.put("students", students);
                return createdBag;
            }

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maLHP", maLHP);
            out.put("maHocKy", maHocKy);
            out.put("totalStudents", sum.totalStudents);
            out.put("eligibleCount", sum.eligibleCount);
            out.put("bannedCount", sum.bannedCount);
            out.put("feeCommitmentCount", sum.feeCommitmentCount);
            out.put("students", students);
            return out;
        });
    }

    public byte[] exportBmExam01Xlsx(String maLHPOrBag) throws Exception {
        String code = requireCode(maLHPOrBag, "maLHP");
        try (Connection conn = DataSourceProvider.getConnection()) {
            Map<String, Object> bag = ExamDao.getInstance().findBagById(conn, code);
            String maLHP;
            String maTuiOpt = null;
            if (bag != null) {
                maLHP = asStr(bag.get("maLHP"));
                maTuiOpt = code;
            } else {
                maLHP = code;
                List<Map<String, Object>> bags = ExamDao.getInstance().listBagsBySection(conn, maLHP);
                bag = bags.isEmpty() ? Map.of("maTuiBaiThi", "CHUA_DONG_TUI", "maLHP", maLHP) : bags.get(0);
            }
            List<Map<String, Object>> students = ExamDao.getInstance().listStudentsForBmExam01(conn, maLHP, maTuiOpt);
            return GradeCalculationUtil.buildBmExam01Xlsx(bag, students);
        }
    }

    // ==================== API-081 & API-082: Generate Blind Phach & Assign Grader ====================

    public Map<String, Object> generateBlindPhachBag(AuthPrincipal actor, Map<String, Object> body) throws Exception {
        String maTuiInput = asStr(body.get("maTuiBaiThi")).toUpperCase(Locale.ROOT);
        String maLHPInput = asStr(body.get("maLHP")).toUpperCase(Locale.ROOT);
        String maPhongThi = firstNonBlank(asStr(body.get("maPhongThi")), asStr(body.get("phongThi"))).toUpperCase(Locale.ROOT);
        String ngayThiStr = asStr(body.get("ngayThi"));
        String caThiStr = asStr(body.get("caThi"));
        String ngayCaThiStr = asStr(body.get("ngayCaThi"));
        String cbct1 = firstNonBlank(asStr(body.get("canBoCoiThi1")), asStr(body.get("cbct1")));
        String cbct2 = firstNonBlank(asStr(body.get("canBoCoiThi2")), asStr(body.get("cbct2")));

        return DataSourceProvider.inTransaction(conn -> {
            String maTui = maTuiInput;
            Map<String, Object> existingBag = maTui.isEmpty() ? null : ExamDao.getInstance().findBagById(conn, maTui);

            String maLHP;
            String maHocKy;
            if (existingBag != null) {
                String bagStatus = asStr(existingBag.get("trangThaiTui"));
                if (!"Mới tạo túi".equals(bagStatus)) {
                    throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                            "Túi bài thi [" + maTui + "] đang ở trạng thái [" + bagStatus + "], không thể dọc phách lại.");
                }
                maLHP = asStr(existingBag.get("maLHP"));
                maHocKy = asStr(existingBag.get("maHocKy"));
            } else {
                maLHP = requireCode(maLHPInput, "maLHP");
                Map<String, Object> sec = PlanningDao.getInstance().findSectionById(conn, maLHP);
                if (sec == null) {
                    throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp học phần [" + maLHP + "].");
                }
                if (!"Chờ điểm thi".equals(sec.get("trangThaiLHP"))) {
                    throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                            "Lớp [" + maLHP + "] chưa ở trạng thái 'Chờ điểm thi' để đóng túi dọc phách.");
                }
                maHocKy = asStr(sec.get("maHocKy"));
                String room = requireCode(maPhongThi, "maPhongThi");
                LocalDate ngayThi = resolveExamDate(ngayThiStr, ngayCaThiStr);
                String caThi = resolveExamShift(caThiStr, ngayCaThiStr);

                validateRoomAndExamConflicts(conn, maHocKy, room, ngayThi, caThi, cbct1, cbct2);

                if (maTui.isEmpty()) {
                    maTui = generateBagCode(conn, maHocKy, asStr(sec.get("maMonHoc")));
                }
                boolean handedOver = ExamDao.getInstance().isPaperHandedOver(conn, maLHP);
                ExamDao.getInstance().insertExamBag(conn, maTui, maLHP, room, ngayThi, caThi, cbct1, cbct2, handedOver);
            }

            int generatedCount = generatePhachPapersForBag(conn, maTui, maLHP, maHocKy);
            Map<String, Object> bagAfter = ExamDao.getInstance().findBagById(conn, maTui);
            bagAfter.put("generatedPhachCount", generatedCount);

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Đóng túi & Dọc phách ngẫu nhiên", "TUI_BAI_THI", maTui,
                    null, Map.of("maLHP", maLHP, "generatedPhachCount", generatedCount, "trangThaiTui", "Đã dọc phách"),
                    "Sinh SoPhachAnDanh UNIQUE cho bài thi đủ điều kiện (UC-34 / API-081).");
            return bagAfter;
        });
    }

    public Map<String, Object> assignGraderToBag(AuthPrincipal actor, String maTuiRaw, String maGVRaw) throws Exception {
        String maTui = requireCode(maTuiRaw, "maTuiBaiThi");
        String maGVCham = requireCode(maGVRaw, "maGVCham");

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> bag = ExamDao.getInstance().findBagById(conn, maTui);
            if (bag == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy túi bài thi [" + maTui + "].");
            }
            String bagStatus = asStr(bag.get("trangThaiTui"));
            if ("Đã khóa điểm túi phách".equals(bagStatus) || "Đã ghép phách".equals(bagStatus)) {
                throw new AppException(409, ErrorCodes.ERR_EXAM_002.getCode(),
                        "Túi bài thi [" + maTui + "] đã khóa điểm hoặc đã ghép phách, không thể đổi giảng viên chấm.");
            }

            String maLHP = asStr(bag.get("maLHP"));
            String maHocKy = asStr(bag.get("maHocKy"));
            String maKhoa = asStr(bag.get("maKhoa"));

            Map<String, Object> gv = LecturerDao.getInstance().findLecturerById(conn, maGVCham);
            if (gv == null || !"Đang giảng dạy".equals(gv.get("trangThaiGV"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Giảng viên chấm thi [" + maGVCham + "] không tồn tại hoặc đã ngừng giảng dạy.");
            }
            if (!maKhoa.equalsIgnoreCase(asStr(gv.get("maKhoa")))) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Giảng viên [" + maGVCham + "] không thuộc Khoa [" + maKhoa + "] phụ trách học phần.");
            }

            // If Faculty submitted a grader nomination list in UC-33, validate maGVCham is nominated
            Map<String, Object> nom = ExamDao.getInstance().findLatestNomination(conn, maLHP);
            if (nom == null) {
                nom = ExamDao.getInstance().findLatestNomination(conn, maHocKy + ":" + maKhoa);
            }
            if (nom != null) {
                List<String> nominated = toUpperList(nom.get("chamThiCodes"));
                if (!nominated.isEmpty() && !nominated.contains(maGVCham)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Giảng viên [" + maGVCham + "] không nằm trong danh sách chấm thi được Khoa đề cử (UC-33).");
                }
            }

            // Portal 2 convenience: if bag is still 'Mới tạo túi' and has no phach papers yet, generate phach atomically
            if ("Mới tạo túi".equals(bagStatus) && ExamDao.getInstance().countPapersInBag(conn, maTui) == 0) {
                generatePhachPapersForBag(conn, maTui, maLHP, maHocKy);
            }

            ExamDao.getInstance().assignGrader(conn, maTui, maGVCham);
            Map<String, Object> updated = ExamDao.getInstance().findBagById(conn, maTui);

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Giao túi bài thi dọc phách cho GV chấm", "TUI_BAI_THI", maTui,
                    Map.of("maGVCham", String.valueOf(bag.get("maGVCham")), "trangThaiTui", bagStatus),
                    Map.of("maGVCham", maGVCham, "trangThaiTui", "Đã giao chấm"),
                    "UC-34 / API-082.");
            return updated;
        });
    }

    // ==================== API-084 & API-085: Strictly Anonymous Blind Grading & Lock (BR-13) ====================

    public List<Map<String, Object>> listMyAssignedBags(AuthPrincipal principal) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return ExamDao.getInstance().listBagsAssignedToGrader(conn, principal.getMaTaiKhoan());
        }
    }

    /**
     * API-084 (GET): Strictly enforces TUI_BAI_THI.MaGVCham == JWT.maTaiKhoan (403 ERR-RBAC-003)
     * and returns ONLY the 5 anonymous columns per BlindGradeRowDto (BR-13).
     */
    public Map<String, Object> getBlindGradesForBag(AuthPrincipal principal, String maTuiRaw) throws Exception {
        String maTui = requireCode(maTuiRaw, "maTuiBaiThi");
        try (Connection conn = DataSourceProvider.getConnection()) {
            Map<String, Object> bag = loadBagAndVerifyGraderOwnership(conn, maTui, principal);
            List<GradeCalculationUtil.BlindGradeRowDto> items =
                    ExamDao.getInstance().listBlindPapersStrictlyAnonymous(conn, maTui);

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maTuiBaiThi", bag.get("maTuiBaiThi"));
            out.put("tenMonHoc", bag.get("tenMonHoc"));
            out.put("ngayThi", bag.get("ngayThi"));
            out.put("caThi", bag.get("caThi"));
            out.put("trangThaiTui", bag.get("trangThaiTui"));
            out.put("tongSoBai", items.size());
            out.put("items", items);
            return out;
        }
    }

    /**
     * API-084 (Export BM-EXAM-02.xlsx): Strictly 5 anonymous columns without MaSV/HoTen/MaLopHC.
     * Allowed for assigned grader (EXAM_PHACH_GRADE) OR Exam Admin staff (EXAM_ROOM_PHACH_MANAGE / EXAM_MERGE_PUBLISH).
     */
    public byte[] exportBmExam02Xlsx(AuthPrincipal principal, String maTuiRaw) throws Exception {
        String maTui = requireCode(maTuiRaw, "maTuiBaiThi");
        try (Connection conn = DataSourceProvider.getConnection()) {
            if (principal.hasAnyPermission("EXAM_ROOM_PHACH_MANAGE", "EXAM_MERGE_PUBLISH")) {
                Map<String, Object> bag = ExamDao.getInstance().findBagById(conn, maTui);
                if (bag == null) {
                    throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy túi bài thi [" + maTui + "].");
                }
            } else {
                loadBagAndVerifyGraderOwnership(conn, maTui, principal);
            }
            List<GradeCalculationUtil.BlindGradeRowDto> items =
                    ExamDao.getInstance().listBlindPapersStrictlyAnonymous(conn, maTui);
            return GradeCalculationUtil.buildBmExam02Xlsx(maTui, items);
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> saveBlindGrades(AuthPrincipal principal, String maTuiRaw,
                                               Map<String, Object> jsonBody, byte[] xlsxBytes) throws Exception {
        String maTui = requireCode(maTuiRaw, "maTuiBaiThi");
        List<Map<String, Object>> parsedItems = new ArrayList<>();

        if (xlsxBytes != null && xlsxBytes.length > 0) {
            List<ExcelReportUtil.ExcelRowData> rows = ExcelReportUtil.readFirstSheetRows(xlsxBytes, 1000);
            for (ExcelReportUtil.ExcelRowData r : rows) {
                String phach = r.get(2);
                if (phach.isEmpty()) continue;
                String scoreOrAbsent = r.get(3);
                String note = r.get(4);
                boolean absent = "vắng thi".equalsIgnoreCase(scoreOrAbsent) || "vang thi".equalsIgnoreCase(scoreOrAbsent)
                        || "vt".equalsIgnoreCase(scoreOrAbsent) || "v".equalsIgnoreCase(scoreOrAbsent);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("soPhachAnDanh", phach);
                m.put("vangThi", absent);
                m.put("diemThiPhach", absent ? "0.00" : scoreOrAbsent);
                m.put("ghiChuBaiThi", note);
                parsedItems.add(m);
            }
        } else if (jsonBody != null && jsonBody.get("items") instanceof List<?>) {
            parsedItems = (List<Map<String, Object>>) jsonBody.get("items");
        }

        if (parsedItems.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Danh sách điểm phách cần lưu (items) không được để trống.");
        }
        final List<Map<String, Object>> itemsToSave = parsedItems;

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> bag = loadBagAndVerifyGraderOwnership(conn, maTui, principal);
            if (!"Đã giao chấm".equals(bag.get("trangThaiTui"))) {
                throw AppException.of(ErrorCodes.ERR_EXAM_002,
                        "Túi bài thi [" + maTui + "] đã khóa điểm, không thể chỉnh sửa trực tiếp.");
            }

            int updatedCount = 0;
            for (Map<String, Object> item : itemsToSave) {
                String soPhach = asStr(item.get("soPhachAnDanh"));
                if (soPhach.isEmpty()) continue;

                boolean vangThi = parseBool(item.get("vangThi")) || parseBool(item.get("coVangThi"));
                String ghiChu = asStr(item.get("ghiChuBaiThi"));
                BigDecimal score;
                if (vangThi) {
                    score = new BigDecimal("0.00");
                    if (ghiChu.isEmpty()) ghiChu = "Vắng thi";
                } else {
                    score = parseScoreVal05(item.get("diemThiPhach"), soPhach);
                }

                int rows = ExamDao.getInstance().updateBlindPaperGrade(conn, maTui, soPhach, score, vangThi, ghiChu);
                if (rows == 0) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Số phách [" + soPhach + "] không thuộc túi bài thi [" + maTui + "].");
                }
                updatedCount++;
            }

            List<GradeCalculationUtil.BlindGradeRowDto> latest =
                    ExamDao.getInstance().listBlindPapersStrictlyAnonymous(conn, maTui);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maTuiBaiThi", maTui);
            out.put("trangThaiTui", bag.get("trangThaiTui"));
            out.put("updatedCount", updatedCount);
            out.put("tongSoBai", latest.size());
            out.put("items", latest);
            return out;
        });
    }

    /**
     * API-085: Locks blind grading bag. Strictly requires 100% papers scored or marked absent (no Partial Commit -> 422 ERR-EXAM-001).
     */
    public Map<String, Object> lockBlindBag(AuthPrincipal principal, String maTuiRaw) throws Exception {
        String maTui = requireCode(maTuiRaw, "maTuiBaiThi");
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> bag = loadBagAndVerifyGraderOwnership(conn, maTui, principal);
            if (!"Đã giao chấm".equals(bag.get("trangThaiTui"))) {
                throw AppException.of(ErrorCodes.ERR_EXAM_002,
                        "Túi bài thi [" + maTui + "] đã được khóa điểm trước đó.");
            }
            int total = ExamDao.getInstance().countPapersInBag(conn, maTui);
            if (total == 0) {
                throw AppException.of(ErrorCodes.ERR_EXAM_001, "Túi bài thi chưa có bài thi dọc phách nào.");
            }
            List<String> missing = ExamDao.getInstance().findIncompletePhachCodes(conn, maTui);
            if (!missing.isEmpty()) {
                throw AppException.of(ErrorCodes.ERR_EXAM_001,
                        "Chưa thể khóa túi! Còn " + missing.size() + " số phách chưa nhập điểm: "
                                + String.join(", ", missing.subList(0, Math.min(10, missing.size()))));
            }

            ExamDao.getInstance().updateBagStatus(conn, maTui, "Đã khóa điểm túi phách");
            AuditLogDao.getInstance().insert(conn, principal.getMaTaiKhoan(), null,
                    "Khóa điểm túi bài thi dọc phách", "TUI_BAI_THI", maTui,
                    Map.of("trangThaiTui", "Đã giao chấm"),
                    Map.of("trangThaiTui", "Đã khóa điểm túi phách", "tongSoBai", total),
                    "100% số phách đã nhập điểm hợp lệ (UC-35 / API-085).");

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maTuiBaiThi", maTui);
            out.put("trangThaiTui", "Đã khóa điểm túi phách");
            out.put("tongSoBai", total);
            return out;
        });
    }

    // ==================== API-086: Atomic Merge Phach, BR-14 Rounding, CPA & Publish ====================

    /**
     * Accepts either MaLHP (FRS standard) or MaTuiBaiThi (Portal 2 BFF compatibility).
     */
    public Map<String, Object> mergeAndPublishSection(AuthPrincipal actor, String maLhpOrBagRaw) throws Exception {
        String code = requireCode(maLhpOrBagRaw, "maLHP");
        Map<String, Object> merged = DataSourceProvider.inTransaction(conn -> {
            String maLHP = code;
            Map<String, Object> maybeBag = ExamDao.getInstance().findBagById(conn, code);
            if (maybeBag != null) {
                maLHP = asStr(maybeBag.get("maLHP"));
            }

            Map<String, Object> sec = PlanningDao.getInstance().findSectionById(conn, maLHP);
            if (sec == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp học phần [" + maLHP + "].");
            }
            if ("Đã khóa điểm".equals(sec.get("trangThaiLHP"))) {
                throw new AppException(409, ErrorCodes.ERR_EXAM_002.getCode(),
                        "Lớp học phần [" + maLHP + "] đã ghép phách và công bố điểm trước đó.");
            }

            // Verify 100% exam bags belonging to maLHP are locked ('Đã khóa điểm túi phách') -> 409 ERR-EXAM-001
            List<Map<String, Object>> bags = ExamDao.getInstance().listBagsBySection(conn, maLHP);
            if (bags.isEmpty()) {
                throw new AppException(409, ErrorCodes.ERR_EXAM_001.getCode(),
                        "Lớp [" + maLHP + "] chưa có túi bài thi dọc phách nào để ghép phách.");
            }
            for (Map<String, Object> b : bags) {
                if (!"Đã khóa điểm túi phách".equals(b.get("trangThaiTui"))) {
                    throw new AppException(409, ErrorCodes.ERR_EXAM_001.getCode(),
                            "Túi bài thi [" + b.get("maTuiBaiThi") + "] chưa khóa điểm (trạng thái: "
                                    + b.get("trangThaiTui") + "). Bắt buộc 100% túi đã khóa trước khi ghép phách.");
                }
            }

            Map<String, Object> course = MasterDataDao.getInstance().findCourseById(conn, asStr(sec.get("maMonHoc")));
            GradeCalculationUtil.GradeWeights weights = GradeCalculationUtil.parseWeights(
                    course != null ? asStr(course.get("tyTrongQT_GK_CK")) : "20-30-50");

            List<ExamDao.MergeCandidateRow> rows = ExamDao.getInstance().loadMergeCandidatesForSection(conn, maLHP);
            // Verify QT/GK locked for non-banned students
            for (ExamDao.MergeCandidateRow r : rows) {
                if (!r.coCamThi && !r.coKhoaDiemQTGK && (weights.getQt() > 0 || weights.getGk() > 0)) {
                    throw new AppException(409, ErrorCodes.ERR_EXAM_001.getCode(),
                            "Lớp [" + maLHP + "] chưa khóa Điểm Quá trình / Giữa kỳ trước khi ghép phách.");
                }
                if (!r.coCamThi && !r.hasPaper) {
                    throw new AppException(409, ErrorCodes.ERR_EXAM_001.getCode(),
                            "Sinh viên [" + r.maSV + "] đủ điều kiện dự thi nhưng chưa có bản ghi dọc phách trong túi bài thi.");
                }
            }

            Timestamp ngayCongBo = TimeUtil.nowTimestamp();
            Set<String> affectedStudents = new LinkedHashSet<>();
            int passedCount = 0;
            int failedCount = 0;

            for (ExamDao.MergeCandidateRow r : rows) {
                BigDecimal diemCK = (r.coCamThi || r.coVangThi || r.diemThiPhach == null)
                        ? new BigDecimal("0.00") : r.diemThiPhach;
                GradeCalculationUtil.FinalGradeResult calc = GradeCalculationUtil.computeFinalGrade(
                        r.diemQT, r.diemGK, diemCK, weights, r.coCamThi, r.coVangThi);
                ExamDao.getInstance().updateMergedGradeRow(
                        conn, r.maDK_KQHT, diemCK, calc.getDiemTKHe10(), calc.getDiemChu(), calc.getDiemHe4(), ngayCongBo);
                affectedStudents.add(r.maSV);
                if (calc.isPassed()) passedCount++; else failedCount++;
            }

            ExamDao.getInstance().markSectionAndBagsMerged(conn, maLHP);

            // Recalculate TinChiTichLuy & CPA_ToanKhoa (MAX per MaMonHoc) for every affected student in the SAME Atomic Transaction
            for (String maSV : affectedStudents) {
                ExamDao.getInstance().recalculateAndPersistStudentCpa(conn, maSV);
            }

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Ghép phách & Công bố điểm tổng kết", "LOP_HOC_PHAN", maLHP,
                    Map.of("trangThaiLHP", sec.get("trangThaiLHP")),
                    Map.of("trangThaiLHP", "Đã khóa điểm", "publishedStudents", affectedStudents.size(),
                            "passed", passedCount, "failed", failedCount, "ngayCongBo", TimeUtil.formatIso(ngayCongBo)),
                    "Ghép phách tự động, làm tròn HALF_UP (BR-14), cập nhật CPA & công bố điểm (UC-36 / API-086).");

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maLHP", maLHP);
            out.put("maTuiBaiThi", maybeBag != null ? code : bags.get(0).get("maTuiBaiThi"));
            out.put("trangThaiLHP", "Đã khóa điểm");
            out.put("trangThaiTui", "Đã ghép phách");
            out.put("publishedStudents", affectedStudents.size());
            out.put("passedCount", passedCount);
            out.put("failedCount", failedCount);
            out.put("ngayCongBo", TimeUtil.formatIso(ngayCongBo));
            return out;
        });
        AnalyticsService.getInstance().invalidateCache();
        return merged;
    }

    // ==================== API-083 & API-087: Student Exam Schedules & Transcript ====================

    public List<Map<String, Object>> getMyExamSchedules(AuthPrincipal principal, String maHocKy) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return ExamDao.getInstance().listStudentExamSchedules(conn, principal.getMaTaiKhoan(), maHocKy);
        }
    }

    public Map<String, Object> getMyTranscript(AuthPrincipal principal) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return ExamDao.getInstance().loadStudentTranscript(conn, principal.getMaTaiKhoan());
        }
    }

    // ==================== Private Helpers ====================

    private static Map<String, Object> loadBagAndVerifyGraderOwnership(Connection conn, String maTui, AuthPrincipal principal)
            throws SQLException {
        Map<String, Object> bag = ExamDao.getInstance().findBagById(conn, maTui);
        if (bag == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy túi bài thi [" + maTui + "].");
        }
        String assignedGrader = (String) bag.get("maGVCham");
        // BR-13 / AC-13 strict grader check: only the assigned grader may view/grade/lock this blind bag
        if (assignedGrader == null || !assignedGrader.equalsIgnoreCase(principal.getMaTaiKhoan())) {
            throw AppException.of(ErrorCodes.ERR_RBAC_003,
                    "Từ chối truy cập: Túi bài thi [" + maTui + "] không được Phòng Đào tạo giao cho bạn chấm.");
        }
        return bag;
    }

    private static int generatePhachPapersForBag(Connection conn, String maTui, String maLHP, String maHocKy)
            throws SQLException {
        List<Long> eligibleIds = ExamDao.getInstance().listEligibleRegistrationIdsWithoutPhach(conn, maLHP);
        if (eligibleIds.isEmpty()) {
            throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                    "Không có sinh viên đủ điều kiện dự thi (chưa dọc phách) trong lớp [" + maLHP + "].");
        }

        // Assign sequential SBD in alphabetical MaSV order, then shuffle anonymously for SoPhachAnDanh
        String hkShort = VietQrEmvCoUtil.compactSemesterCode(maHocKy);
        Map<Long, String> sbdByDk = new LinkedHashMap<>();
        int sbdSeq = 1;
        for (Long dkId : eligibleIds) {
            sbdByDk.put(dkId, String.format(Locale.ROOT, "SBD-%s-%04d", hkShort, sbdSeq++));
        }

        List<Long> shuffled = new ArrayList<>(eligibleIds);
        Collections.shuffle(shuffled, RANDOM);

        for (Long dkId : shuffled) {
            String soPhach = generateUniquePhachCode(conn, hkShort);
            ExamDao.getInstance().insertBaiThiPhach(conn, maTui, dkId, sbdByDk.get(dkId), soPhach);
        }
        ExamDao.getInstance().updateBagStatus(conn, maTui, "Đã dọc phách");
        return shuffled.size();
    }

    private static String generateUniquePhachCode(Connection conn, String hkShort) throws SQLException {
        for (int attempt = 0; attempt < 40; attempt++) {
            int digits = 1000 + RANDOM.nextInt(9000);
            char letter = PHACH_LETTERS[RANDOM.nextInt(PHACH_LETTERS.length)];
            String candidate = "PH" + hkShort + "-" + digits + letter;
            if (!ExamDao.getInstance().existsSoPhach(conn, candidate)) {
                return candidate;
            }
        }
        throw new AppException(500, "ERR-SYS-500", "Không thể sinh mã số phách ẩn danh duy nhất.");
    }

    private static String generateBagCode(Connection conn, String maHocKy, String maMonHoc) throws SQLException {
        String hkShort = VietQrEmvCoUtil.compactSemesterCode(maHocKy);
        String monClean = maMonHoc.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        for (int idx = 1; idx <= 99; idx++) {
            String raw = String.format(Locale.ROOT, "TUI_%s_%s_%02d", hkShort, monClean, idx);
            String candidate = raw.length() <= 20 ? raw : raw.substring(0, 20);
            if (ExamDao.getInstance().findBagById(conn, candidate) == null) {
                return candidate;
            }
        }
        return ("TUI_" + hkShort + "_" + System.currentTimeMillis() % 100000).substring(0, 16);
    }

    private static void validateRoomAndExamConflicts(Connection conn, String maHocKy, String maPhongThi,
                                                     LocalDate ngayThi, String caThi, String cbct1, String cbct2)
            throws SQLException {
        Map<String, Object> room = MasterDataDao.getInstance().findRoomById(conn, maPhongThi);
        if (room == null || "Ngừng áp dụng".equals(room.get("trangThai")) || "Bảo trì".equals(room.get("trangThai"))) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Phòng thi [" + maPhongThi + "] không sẵn sàng sử dụng.");
        }
        PlanningDao.ConflictDataset ds = PlanningDao.getInstance().loadConflictDataset(conn, maHocKy);
        ScheduleConflictUtil.PeriodRange shift = ScheduleConflictUtil.parseExamShift(caThi);
        ScheduleConflictUtil.DateWeekSlot slot = ScheduleConflictUtil.toThuAndWeek(ngayThi, ds.semesterStartDate);

        // Check room conflict across LHP, approved makeups, and existing exam bags (BR-07)
        ScheduleConflictUtil.CandidateSchedule roomCand = new ScheduleConflictUtil.CandidateSchedule(
                null, null, maPhongThi, null, null,
                slot.getThu(), shift.getTietBD(), shift.getSoTiet(), Set.of(slot.getWeekNumber()), ngayThi);
        ScheduleConflictUtil.assertNoConflict(roomCand, ds.semesterStartDate, ds.sections, ds.approvedMakeups, ds.exams);

        // Check both proctors against existing schedules if they match lecturer codes/names
        for (String proctor : new String[]{cbct1, cbct2}) {
            if (proctor == null || proctor.isBlank()) continue;
            ScheduleConflictUtil.CandidateSchedule procCand = new ScheduleConflictUtil.CandidateSchedule(
                    null, null, null, proctor, proctor,
                    slot.getThu(), shift.getTietBD(), shift.getSoTiet(), Set.of(slot.getWeekNumber()), ngayThi);
            ScheduleConflictUtil.assertNoConflict(procCand, ds.semesterStartDate, ds.sections, ds.approvedMakeups, ds.exams);
        }
    }

    private static LocalDate resolveExamDate(String ngayThiStr, String ngayCaThiStr) {
        if (ngayThiStr != null && !ngayThiStr.isBlank()) {
            Matcher vn = VN_DATE_IN_TEXT.matcher(ngayThiStr.trim());
            if (vn.matches()) {
                return parseVnDateOrThrow(vn);
            }
            return ValidationUtil.parseIsoDateOrThrow(ngayThiStr, "ngayThi");
        }
        if (ngayCaThiStr != null && !ngayCaThiStr.isBlank()) {
            Matcher mIso = ISO_DATE_IN_TEXT.matcher(ngayCaThiStr);
            if (mIso.find()) {
                return ValidationUtil.parseIsoDateOrThrow(mIso.group(1), "ngayThi");
            }
            Matcher mVn = VN_DATE_IN_TEXT.matcher(ngayCaThiStr);
            if (mVn.find()) {
                return parseVnDateOrThrow(mVn);
            }
        }
        return TimeUtil.today().plusDays(7);
    }

    private static LocalDate parseVnDateOrThrow(Matcher m) {
        try {
            int day = Integer.parseInt(m.group(1));
            int month = Integer.parseInt(m.group(2));
            int year = Integer.parseInt(m.group(3));
            return LocalDate.of(year, month, day);
        } catch (Exception ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Ngày thi không hợp lệ: " + m.group(0));
        }
    }

    private static String resolveExamShift(String caThiStr, String ngayCaThiStr) {
        if (caThiStr != null && !caThiStr.isBlank()) return caThiStr.trim();
        if (ngayCaThiStr != null && !ngayCaThiStr.isBlank()) {
            String stripped = ngayCaThiStr
                    .replaceAll("\\d{4}-\\d{2}-\\d{2}", "")
                    .replaceAll("\\d{1,2}/\\d{1,2}/\\d{4}", "")
                    .replace("•", "")
                    .replace("–", "")
                    .replace("-", "")
                    .trim();
            if (!stripped.isEmpty()) return stripped.length() <= 30 ? stripped : stripped.substring(0, 30);
        }
        return "Ca 1 (07:30)";
    }

    private static String resolveKhoaScope(AuthPrincipal principal, String requestedKhoa) {
        if (principal.hasRole("ROLE_GIAOVUKHOA")
                && !principal.hasPermission("EXAM_ROOM_PHACH_MANAGE")
                && !principal.hasPermission("DASHBOARD_BI_VIEW")
                && principal.getMaKhoa() != null) {
            return principal.getMaKhoa();
        }
        return (requestedKhoa == null || requestedKhoa.isBlank() || "ALL".equalsIgnoreCase(requestedKhoa))
                ? null : requestedKhoa.trim().toUpperCase(Locale.ROOT);
    }

    private static BigDecimal parseScoreVal05(Object raw, String phach) {
        if (raw == null) return null;
        String s = String.valueOf(raw).trim();
        if (s.isEmpty()) return null;
        BigDecimal score;
        try {
            score = new BigDecimal(s.replace(',', '.'));
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm số phách [" + phach + "] không đúng định dạng số.");
        }
        if (!ValidationUtil.isValidScoreRange(score)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm số phách [" + phach + "] phải nằm trong [0.00..10.00] (VAL-05).");
        }
        return score;
    }

    private static List<String> toUpperList(Object raw) {
        List<String> out = new ArrayList<>();
        if (raw instanceof List<?>) {
            for (Object o : (List<?>) raw) {
                if (o != null && !String.valueOf(o).isBlank()) {
                    out.add(String.valueOf(o).trim().toUpperCase(Locale.ROOT));
                }
            }
        }
        return out;
    }

    private static boolean parseBool(Object o) {
        if (o instanceof Boolean) return (Boolean) o;
        if (o == null) return false;
        String s = String.valueOf(o).trim();
        return "true".equalsIgnoreCase(s) || "1".equals(s);
    }

    private static String requireCode(String val, String field) {
        if (val == null || val.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Trường bắt buộc [" + field + "] không được để trống.");
        }
        return val.trim().toUpperCase(Locale.ROOT);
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
}
