package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.common.ScheduleConflictUtil;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.LecturerDao;
import vn.edu.stu.portal.dao.MasterDataDao;
import vn.edu.stu.portal.dao.StaffAccountDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Business service for Module 3: 8 Master Data Catalogs & Curriculum Versions (UC-13..UC-18 | API-034..046).
 */
public class MasterDataService {

    private static final Pattern SINGLE_DIGIT = Pattern.compile("^[0-9]$");
    private static final Pattern BAC_HE_CODE = Pattern.compile("^[A-Z]{2,4}$");
    private static final Set<String> ROOM_TYPES = Set.of("Lý thuyết", "Thực hành", "Hội trường");
    private static final Set<String> ROOM_STATUSES = Set.of("Đang sử dụng", "Đang áp dụng", "Bảo trì", "Ngừng áp dụng");
    private static final Set<String> CLASS_STATUSES = Set.of("Đang hoạt động", "Đang áp dụng", "Ngừng áp dụng");
    private static final Set<String> BASIC_STATUSES = Set.of("Đang áp dụng", "Ngừng áp dụng");
    private static final Set<String> CTK_STATUSES = Set.of("Đang áp dụng", "Bản nháp", "Ngừng áp dụng");
    private static final Set<String> SEMESTER_TYPES = Set.of("Chính", "Hè");
    private static final Set<String> CERT_ISSUE_TYPES = Set.of("Quốc tế", "Nội bộ");

    private static volatile MasterDataService instance;

    public static MasterDataService getInstance() {
        if (instance == null) {
            synchronized (MasterDataService.class) {
                if (instance == null) {
                    instance = new MasterDataService();
                }
            }
        }
        return instance;
    }

    // ==================== Portal 2 Aggregated Overview ====================

    public Map<String, Object> getMasterDataOverview(String maKhoaFilter) throws Exception {
        String filter = (maKhoaFilter == null || maKhoaFilter.isBlank() || "ALL".equalsIgnoreCase(maKhoaFilter))
                ? null : maKhoaFilter.trim().toUpperCase(Locale.ROOT);
        List<Map<String, Object>> semesters = MasterDataDao.getInstance().listSemesters();
        List<Map<String, Object>> allHolidays = new ArrayList<>();
        for (Map<String, Object> sem : semesters) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> hs = (List<Map<String, Object>>) sem.get("holidays");
            if (hs != null) {
                allHolidays.addAll(hs);
            }
        }
        Map<String, Object> vm = new LinkedHashMap<>();
        vm.put("lecturers", LecturerDao.getInstance().listLecturers(filter, null, null, null, null, "ASC").getItems());
        vm.put("faculties", MasterDataDao.getInstance().listFaculties(null, null));
        vm.put("majors", MasterDataDao.getInstance().listMajors(filter, null, null));
        vm.put("adminClasses", MasterDataDao.getInstance().listAdminClasses(filter, null, null, null, null));
        vm.put("rooms", MasterDataDao.getInstance().listRooms(null, null, null));
        vm.put("holidays", allHolidays);
        vm.put("courses", MasterDataDao.getInstance().listCourses(filter, null, null));
        vm.put("semesters", semesters);
        return vm;
    }

    // ==================== API-034: Faculties (KHOA + MaSoKhoa 1 digit UNIQUE) ====================

    public List<Map<String, Object>> listFaculties(String trangThai, String keyword) throws Exception {
        return MasterDataDao.getInstance().listFaculties(trangThai, keyword);
    }

    public Map<String, Object> createFaculty(AuthPrincipal actor, String maKhoaRaw, String maSoKhoaRaw,
                                             String tenKhoaRaw, String dienThoai, String emailKhoa) throws Exception {
        String maKhoa = req(maKhoaRaw, "maKhoa").toUpperCase(Locale.ROOT);
        String maSoKhoa = req(maSoKhoaRaw, "maSoKhoa");
        if (!SINGLE_DIGIT.matcher(maSoKhoa).matches()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã số Khoa (MaSoKhoa) bắt buộc là đúng 01 chữ số [0-9] (VAL-17).");
        }
        String tenKhoa = req(tenKhoaRaw, "tenKhoa");
        if (emailKhoa != null && !emailKhoa.isBlank() && !ValidationUtil.isValidSchoolEmail(emailKhoa)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Email Khoa phải đúng định dạng @stu.edu.vn (VAL-04).");
        }

        return DataSourceProvider.inTransaction(conn -> {
            if (MasterDataDao.getInstance().findFacultyById(conn, maKhoa) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã Khoa [" + maKhoa + "] đã tồn tại.");
            }
            if (MasterDataDao.getInstance().maSoKhoaExists(conn, maSoKhoa, null)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã số Khoa [" + maSoKhoa + "] đã được gán cho Khoa khác.");
            }
            MasterDataDao.getInstance().insertFaculty(conn, maKhoa, maSoKhoa, tenKhoa, dienThoai,
                    emailKhoa == null ? null : emailKhoa.trim().toLowerCase(Locale.ROOT));
            Map<String, Object> created = MasterDataDao.getInstance().findFacultyById(conn, maKhoa);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Tạo danh mục Khoa", "KHOA", maKhoa, null, created, "UC-13 / API-034.");
            return created;
        });
    }

    public Map<String, Object> updateFaculty(AuthPrincipal actor, String maKhoaRaw, String maSoKhoaRaw,
                                             String tenKhoaRaw, String dienThoai, String emailKhoa,
                                             String trangThaiRaw) throws Exception {
        String maKhoa = req(maKhoaRaw, "maKhoa").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findFacultyById(conn, maKhoa);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy Khoa [" + maKhoa + "].");
            }
            String maSoKhoa = firstNonBlank(maSoKhoaRaw, asStr(old.get("maSoKhoa")));
            if (!SINGLE_DIGIT.matcher(maSoKhoa).matches()) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã số Khoa (MaSoKhoa) bắt buộc là đúng 01 chữ số [0-9].");
            }
            if (MasterDataDao.getInstance().maSoKhoaExists(conn, maSoKhoa, maKhoa)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã số Khoa [" + maSoKhoa + "] đã tồn tại.");
            }
            String tenKhoa = firstNonBlank(tenKhoaRaw, asStr(old.get("tenKhoa")));
            String email = emailKhoa != null ? emailKhoa.trim().toLowerCase(Locale.ROOT) : asStr(old.get("emailKhoa"));
            if (!email.isEmpty() && !ValidationUtil.isValidSchoolEmail(email)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Email Khoa phải đúng định dạng @stu.edu.vn.");
            }
            String dt = dienThoai != null ? dienThoai.trim() : asStr(old.get("dienThoai"));
            String tt = firstNonBlank(trangThaiRaw, asStr(old.get("trangThai")));
            if (!BASIC_STATUSES.contains(tt)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Trạng thái Khoa không hợp lệ.");
            }
            MasterDataDao.getInstance().updateFaculty(conn, maKhoa, maSoKhoa, tenKhoa, dt, email, tt);
            Map<String, Object> updated = MasterDataDao.getInstance().findFacultyById(conn, maKhoa);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật danh mục Khoa", "KHOA", maKhoa, old, updated, "UC-13 / API-034.");
            return updated;
        });
    }

    public Map<String, Object> toggleFacultyStatus(AuthPrincipal actor, String maKhoaRaw, String requestedStatus) throws Exception {
        String maKhoa = req(maKhoaRaw, "maKhoa").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findFacultyById(conn, maKhoa);
            if (old == null) throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
            String cur = asStr(old.get("trangThai"));
            String next = (requestedStatus != null && !requestedStatus.isBlank())
                    ? requestedStatus.trim()
                    : ("Đang áp dụng".equals(cur) ? "Ngừng áp dụng" : "Đang áp dụng");
            if (!BASIC_STATUSES.contains(next)) throw AppException.of(ErrorCodes.ERR_VAL_001);
            MasterDataDao.getInstance().updateFaculty(conn, maKhoa, asStr(old.get("maSoKhoa")),
                    asStr(old.get("tenKhoa")), asStr(old.get("dienThoai")), asStr(old.get("emailKhoa")), next);
            Map<String, Object> updated = MasterDataDao.getInstance().findFacultyById(conn, maKhoa);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Đổi trạng thái Khoa (BR-22)", "KHOA", maKhoa, Map.of("trangThai", cur), Map.of("trangThai", next), "UC-13 / API-034.");
            return updated;
        });
    }

    // ==================== API-035: Majors (NGANH + KyHieuBacHe) ====================

    public List<Map<String, Object>> listMajors(String maKhoa, String trangThai, String keyword) throws Exception {
        return MasterDataDao.getInstance().listMajors(maKhoa, trangThai, keyword);
    }

    public Map<String, Object> createMajor(AuthPrincipal actor, String maNganhRaw, String maKhoaRaw, String tenNganhRaw,
                                           String bacHeRaw, String kyHieuBacHeRaw, BigDecimal thoiGianToiDa) throws Exception {
        String maNganh = req(maNganhRaw, "maNganh").toUpperCase(Locale.ROOT);
        String maKhoa = req(maKhoaRaw, "maKhoa").toUpperCase(Locale.ROOT);
        String tenNganh = req(tenNganhRaw, "tenNganh");
        String bacHe = firstNonBlank(bacHeRaw, "Đại học chính quy");
        String kyHieu = req(kyHieuBacHeRaw, "kyHieuBacHe").toUpperCase(Locale.ROOT);
        if (!BAC_HE_CODE.matcher(kyHieu).matches()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Ký hiệu Bậc/Hệ (KyHieuBacHe) phải gồm 2–4 chữ cái in hoa (VD: DH, CD, LT).");
        }
        BigDecimal tg = thoiGianToiDa == null ? new BigDecimal("7.0") : thoiGianToiDa;
        if (tg.compareTo(new BigDecimal("2.0")) < 0 || tg.compareTo(new BigDecimal("10.0")) > 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Thời gian đào tạo tối đa phải nằm trong khoảng [2.0..10.0] năm.");
        }

        return DataSourceProvider.inTransaction(conn -> {
            if (MasterDataDao.getInstance().findMajorById(conn, maNganh) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã ngành [" + maNganh + "] đã tồn tại.");
            }
            if (!StaffAccountDao.getInstance().facultyExistsAndActive(conn, maKhoa)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã Khoa [" + maKhoa + "] không tồn tại hoặc đã ngừng áp dụng.");
            }
            MasterDataDao.getInstance().insertMajor(conn, maNganh, maKhoa, tenNganh, bacHe, kyHieu, tg);
            Map<String, Object> created = MasterDataDao.getInstance().findMajorById(conn, maNganh);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Tạo danh mục Ngành", "NGANH", maNganh, null, created, "UC-13 / API-035.");
            return created;
        });
    }

    public Map<String, Object> updateMajor(AuthPrincipal actor, String maNganhRaw, String maKhoaRaw, String tenNganhRaw,
                                           String bacHeRaw, String kyHieuRaw, BigDecimal tgToiDa,
                                           String trangThaiRaw) throws Exception {
        String maNganh = req(maNganhRaw, "maNganh").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findMajorById(conn, maNganh);
            if (old == null) throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
            String maKhoa = firstNonBlank(maKhoaRaw, asStr(old.get("maKhoa"))).toUpperCase(Locale.ROOT);
            if (!StaffAccountDao.getInstance().facultyExistsAndActive(conn, maKhoa)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã Khoa [" + maKhoa + "] không tồn tại hoặc ngừng áp dụng.");
            }
            String tenNganh = firstNonBlank(tenNganhRaw, asStr(old.get("tenNganh")));
            String bacHe = firstNonBlank(bacHeRaw, asStr(old.get("bacHeDaoTao")));
            String kyHieu = firstNonBlank(kyHieuRaw, asStr(old.get("kyHieuBacHe"))).toUpperCase(Locale.ROOT);
            if (!BAC_HE_CODE.matcher(kyHieu).matches()) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Ký hiệu Bậc/Hệ phải gồm 2–4 chữ cái in hoa (DH/CD/LT).");
            }
            BigDecimal tg = tgToiDa != null ? tgToiDa : (BigDecimal) old.get("thoiGianDaoTaoToiDa");
            if (tg.compareTo(new BigDecimal("2.0")) < 0 || tg.compareTo(new BigDecimal("10.0")) > 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Thời gian đào tạo tối đa phải trong [2.0..10.0].");
            }
            String tt = firstNonBlank(trangThaiRaw, asStr(old.get("trangThai")));
            if (!BASIC_STATUSES.contains(tt)) throw AppException.of(ErrorCodes.ERR_VAL_001);

            MasterDataDao.getInstance().updateMajor(conn, maNganh, maKhoa, tenNganh, bacHe, kyHieu, tg, tt);
            Map<String, Object> updated = MasterDataDao.getInstance().findMajorById(conn, maNganh);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật danh mục Ngành", "NGANH", maNganh, old, updated, "UC-13 / API-035.");
            return updated;
        });
    }

    public Map<String, Object> toggleMajorStatus(AuthPrincipal actor, String maNganhRaw, String requestedStatus) throws Exception {
        String maNganh = req(maNganhRaw, "maNganh").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findMajorById(conn, maNganh);
            if (old == null) throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
            String cur = asStr(old.get("trangThai"));
            String next = (requestedStatus != null && !requestedStatus.isBlank())
                    ? requestedStatus.trim()
                    : ("Đang áp dụng".equals(cur) ? "Ngừng áp dụng" : "Đang áp dụng");
            if (!BASIC_STATUSES.contains(next)) throw AppException.of(ErrorCodes.ERR_VAL_001);
            MasterDataDao.getInstance().updateMajor(conn, maNganh, asStr(old.get("maKhoa")),
                    asStr(old.get("tenNganh")), asStr(old.get("bacHeDaoTao")), asStr(old.get("kyHieuBacHe")),
                    (BigDecimal) old.get("thoiGianDaoTaoToiDa"), next);
            Map<String, Object> updated = MasterDataDao.getInstance().findMajorById(conn, maNganh);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Đổi trạng thái Ngành (BR-22)", "NGANH", maNganh, Map.of("trangThai", cur), Map.of("trangThai", next), "UC-13 / API-035.");
            return updated;
        });
    }

    // ==================== API-036 & API-037: Admin Classes & Atomic CVHT Transfer ====================

    public List<Map<String, Object>> listAdminClasses(String maKhoa, String maNganh, String nienKhoa,
                                                      String trangThai, String keyword) throws Exception {
        return MasterDataDao.getInstance().listAdminClasses(maKhoa, maNganh, nienKhoa, trangThai, keyword);
    }

    public Map<String, Object> createAdminClass(AuthPrincipal actor, String maLopHCRaw, String maNganhRaw,
                                                String tenLopHCRaw, String nienKhoaRaw, String maCVHTRaw,
                                                String ngayHieuLucRaw) throws Exception {
        String maLopHC = req(maLopHCRaw, "maLopHC").toUpperCase(Locale.ROOT);
        if (!ValidationUtil.isValidMaLopHC(maLopHC)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Mã lớp hành chính [" + maLopHC + "] không đúng quy chuẩn VAL-17 (VD: D23_TH03).");
        }
        String maNganh = req(maNganhRaw, "maNganh").toUpperCase(Locale.ROOT);
        String tenLopHC = firstNonBlank(tenLopHCRaw, maLopHC);
        String nienKhoa = req(nienKhoaRaw, "nienKhoa").toUpperCase(Locale.ROOT);
        if (nienKhoa.length() < 2 || nienKhoa.length() > 10) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Niên khóa lớp hành chính không hợp lệ (VD: D23, D26).");
        }
        String maCVHT = (maCVHTRaw == null || maCVHTRaw.isBlank()) ? null : maCVHTRaw.trim().toUpperCase(Locale.ROOT);
        LocalDate ngayHL = (ngayHieuLucRaw == null || ngayHieuLucRaw.isBlank())
                ? (maCVHT != null ? TimeUtil.today() : null)
                : ValidationUtil.parseIsoDateOrThrow(ngayHieuLucRaw, "ngayHieuLucCVHT");

        return DataSourceProvider.inTransaction(conn -> {
            if (MasterDataDao.getInstance().findAdminClassById(conn, maLopHC) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã lớp hành chính [" + maLopHC + "] đã tồn tại.");
            }
            Map<String, Object> major = MasterDataDao.getInstance().findMajorById(conn, maNganh);
            if (major == null || !"Đang áp dụng".equals(major.get("trangThai"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Ngành đào tạo [" + maNganh + "] không tồn tại hoặc đã ngừng áp dụng.");
            }
            if (maCVHT != null) {
                Map<String, Object> gv = LecturerDao.getInstance().findLecturerById(conn, maCVHT);
                if (gv == null || !"Đang giảng dạy".equals(gv.get("trangThaiGV"))) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Cố vấn học tập [" + maCVHT + "] không tồn tại hoặc đã ngừng giảng dạy (BR-03).");
                }
            }
            MasterDataDao.getInstance().insertAdminClass(conn, maLopHC, maNganh, maCVHT, tenLopHC, nienKhoa, ngayHL);
            if (maCVHT != null) {
                MasterDataDao.getInstance().ensureAccountHasActiveRole(conn, maCVHT, "ROLE_CVHT");
            }
            Map<String, Object> created = MasterDataDao.getInstance().findAdminClassById(conn, maLopHC);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Tạo Lớp hành chính", "LOP_HANH_CHINH", maLopHC, null, created, "UC-13 / API-036.");
            return created;
        });
    }

    public Map<String, Object> updateAdminClass(AuthPrincipal actor, String maLopHCRaw, String maNganhRaw,
                                                String tenLopHCRaw, String nienKhoaRaw, String trangThaiRaw) throws Exception {
        String maLopHC = req(maLopHCRaw, "maLopHC").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findAdminClassById(conn, maLopHC);
            if (old == null) throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
            String maNganh = firstNonBlank(maNganhRaw, asStr(old.get("maNganh"))).toUpperCase(Locale.ROOT);
            if (MasterDataDao.getInstance().findMajorById(conn, maNganh) == null) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã ngành [" + maNganh + "] không tồn tại.");
            }
            String tenLopHC = firstNonBlank(tenLopHCRaw, asStr(old.get("tenLopHC")));
            String nienKhoa = firstNonBlank(nienKhoaRaw, asStr(old.get("nienKhoa"))).toUpperCase(Locale.ROOT);
            String tt = firstNonBlank(trangThaiRaw, asStr(old.get("trangThai")));
            if (!CLASS_STATUSES.contains(tt)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Trạng thái lớp hành chính phải thuộc {'Đang hoạt động', 'Đang áp dụng', 'Ngừng áp dụng'}.");
            }
            MasterDataDao.getInstance().updateAdminClass(conn, maLopHC, maNganh, tenLopHC, nienKhoa, tt);
            Map<String, Object> updated = MasterDataDao.getInstance().findAdminClassById(conn, maLopHC);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật Lớp hành chính", "LOP_HANH_CHINH", maLopHC, old, updated, "UC-13 / API-036.");
            return updated;
        });
    }

    public Map<String, Object> toggleAdminClassStatus(AuthPrincipal actor, String maLopHCRaw, String requestedStatus)
            throws Exception {
        String maLopHC = req(maLopHCRaw, "maLopHC").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findAdminClassById(conn, maLopHC);
            if (old == null) throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
            String cur = asStr(old.get("trangThai"));
            String next = (requestedStatus != null && !requestedStatus.isBlank())
                    ? requestedStatus.trim()
                    : ("Ngừng áp dụng".equals(cur) ? "Đang hoạt động" : "Ngừng áp dụng");
            if (!CLASS_STATUSES.contains(next)) throw AppException.of(ErrorCodes.ERR_VAL_001);
            MasterDataDao.getInstance().updateAdminClass(conn, maLopHC, asStr(old.get("maNganh")),
                    asStr(old.get("tenLopHC")), asStr(old.get("nienKhoa")), next);
            Map<String, Object> updated = MasterDataDao.getInstance().findAdminClassById(conn, maLopHC);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Đổi trạng thái Lớp hành chính (BR-22)", "LOP_HANH_CHINH", maLopHC,
                    Map.of("trangThai", cur), Map.of("trangThai", next), "UC-13 / API-036.");
            return updated;
        });
    }

    /**
     * API-037 (UC-14): Atomic Transaction updating LOP_HANH_CHINH.MaCVHT, auto-assigning ROLE_CVHT,
     * auto-transferring all pending 'Chờ CVHT duyệt' DRL forms of that class, and writing AUDIT_LOG.
     */
    public Map<String, Object> changeClassAdvisor(AuthPrincipal actor, String maLopHCRaw, String maCVHTMoiRaw,
                                                  String ngayHieuLucRaw, String lyDoRaw) throws Exception {
        String maLopHC = req(maLopHCRaw, "maLopHC").toUpperCase(Locale.ROOT);
        String maCVHTMoi = req(maCVHTMoiRaw, "maCVHTMoi").toUpperCase(Locale.ROOT);
        LocalDate ngayHieuLuc = (ngayHieuLucRaw == null || ngayHieuLucRaw.isBlank())
                ? TimeUtil.today()
                : ValidationUtil.parseIsoDateOrThrow(ngayHieuLucRaw, "ngayHieuLuc");
        String lyDo = req(lyDoRaw, "lyDo");

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> oldCls = MasterDataDao.getInstance().findAdminClassById(conn, maLopHC);
            if (oldCls == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp hành chính [" + maLopHC + "].");
            }
            if ("Ngừng áp dụng".equals(oldCls.get("trangThai"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Lớp hành chính [" + maLopHC + "] đã ngừng áp dụng.");
            }
            String oldCvht = (String) oldCls.get("maCVHT");
            if (oldCvht != null && oldCvht.equalsIgnoreCase(maCVHTMoi)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Cố vấn học tập mới [" + maCVHTMoi + "] trùng với CVHT hiện tại của lớp.");
            }
            Map<String, Object> newGv = LecturerDao.getInstance().findLecturerById(conn, maCVHTMoi);
            if (newGv == null || !"Đang giảng dạy".equals(newGv.get("trangThaiGV"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Giảng viên [" + maCVHTMoi + "] không tồn tại hoặc đang ở trạng thái Ngừng giảng dạy (BR-03).");
            }

            // Step 1: Update LOP_HANH_CHINH
            MasterDataDao.getInstance().updateAdminClassAdvisor(conn, maLopHC, maCVHTMoi, ngayHieuLuc);
            // Step 2: Auto-assign ROLE_CVHT if missing
            boolean roleGranted = MasterDataDao.getInstance().ensureAccountHasActiveRole(conn, maCVHTMoi, "ROLE_CVHT");
            // Step 3: Auto-transfer all pending Level-2 DRL forms ('Chờ CVHT duyệt')
            int transferredDrlCount = MasterDataDao.getInstance()
                    .transferPendingDrlFormsToNewAdvisor(conn, maLopHC, maCVHTMoi);
            // Step 4: Immutable AUDIT_LOG
            Map<String, Object> oldData = new LinkedHashMap<>();
            oldData.put("maCVHT", oldCvht);
            oldData.put("ngayHieuLucCVHT", oldCls.get("ngayHieuLucCVHT"));

            Map<String, Object> newData = new LinkedHashMap<>();
            newData.put("maCVHT", maCVHTMoi);
            newData.put("ngayHieuLucCVHT", TimeUtil.formatDate(ngayHieuLuc));
            newData.put("autoAssignedRoleCvht", roleGranted);
            newData.put("transferredDrlForms", transferredDrlCount);

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Phân công / Chuyển đổi CVHT", "LOP_HANH_CHINH", maLopHC, oldData, newData, lyDo);

            Map<String, Object> updated = MasterDataDao.getInstance().findAdminClassById(conn, maLopHC);
            updated.put("autoAssignedRoleCvht", roleGranted);
            updated.put("transferredDrlForms", transferredDrlCount);
            return updated;
        });
    }

    // ==================== API-038 & API-039: Rooms & Semester Holidays ====================

    public List<Map<String, Object>> listRooms(String loaiPhong, String trangThai, String keyword) throws Exception {
        return MasterDataDao.getInstance().listRooms(loaiPhong, trangThai, keyword);
    }

    public Map<String, Object> createRoom(AuthPrincipal actor, String maPhongRaw, String tenPhongRaw,
                                          int sucChuaToiDa, String loaiPhongRaw) throws Exception {
        String maPhong = req(maPhongRaw, "maPhong").toUpperCase(Locale.ROOT);
        String tenPhong = firstNonBlank(tenPhongRaw, "Phòng " + maPhong);
        if (sucChuaToiDa < 10 || sucChuaToiDa > 500) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Sức chứa phòng học phải nằm trong khoảng [10..500] chỗ.");
        }
        String loaiPhong = firstNonBlank(loaiPhongRaw, "Lý thuyết");
        if (!ROOM_TYPES.contains(loaiPhong)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Loại phòng chỉ chấp nhận: Lý thuyết, Thực hành hoặc Hội trường.");
        }

        return DataSourceProvider.inTransaction(conn -> {
            if (MasterDataDao.getInstance().findRoomById(conn, maPhong) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã phòng học [" + maPhong + "] đã tồn tại.");
            }
            MasterDataDao.getInstance().insertRoom(conn, maPhong, tenPhong, sucChuaToiDa, loaiPhong);
            Map<String, Object> created = MasterDataDao.getInstance().findRoomById(conn, maPhong);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Tạo danh mục Phòng học", "PHONG_HOC", maPhong, null, created, "UC-15 / API-038.");
            return created;
        });
    }

    public Map<String, Object> updateRoom(AuthPrincipal actor, String maPhongRaw, String tenPhongRaw,
                                          Integer sucChuaToiDa, String loaiPhongRaw, String trangThaiRaw) throws Exception {
        String maPhong = req(maPhongRaw, "maPhong").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findRoomById(conn, maPhong);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy phòng học [" + maPhong + "].");
            }
            int newCap = sucChuaToiDa != null ? sucChuaToiDa : ((Number) old.get("sucChuaToiDa")).intValue();
            if (newCap < 10 || newCap > 500) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Sức chứa phòng học phải nằm trong khoảng [10..500] chỗ.");
            }
            // UC-15 / BR-07: Block reducing capacity below MAX(SiSoToiDa) of active sections assigned to this room
            int maxSectionCap = MasterDataDao.getInstance().findMaxOpenSectionCapacityForRoom(conn, maPhong);
            if (newCap < maxSectionCap) {
                throw AppException.of(ErrorCodes.ERR_PLAN_002,
                        "Không thể giảm sức chứa phòng [" + maPhong + "] xuống " + newCap
                                + " vì có lớp học phần đang mở yêu cầu sĩ số tối đa " + maxSectionCap + ".");
            }

            String tenPhong = firstNonBlank(tenPhongRaw, asStr(old.get("tenPhong")));
            String loaiPhong = firstNonBlank(loaiPhongRaw, asStr(old.get("loaiPhong")));
            if (!ROOM_TYPES.contains(loaiPhong)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Loại phòng không hợp lệ.");
            }
            String trangThai = firstNonBlank(trangThaiRaw, asStr(old.get("trangThai")));
            if (!ROOM_STATUSES.contains(trangThai)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Trạng thái phòng chỉ chấp nhận: Đang sử dụng, Bảo trì hoặc Ngừng áp dụng.");
            }
            MasterDataDao.getInstance().updateRoom(conn, maPhong, tenPhong, newCap, loaiPhong, trangThai);
            Map<String, Object> updated = MasterDataDao.getInstance().findRoomById(conn, maPhong);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật Phòng học", "PHONG_HOC", maPhong, old, updated, "UC-15 / API-038.");
            return updated;
        });
    }

    public Map<String, Object> toggleRoomStatus(AuthPrincipal actor, String maPhongRaw, String requestedStatus) throws Exception {
        String maPhong = req(maPhongRaw, "maPhong").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findRoomById(conn, maPhong);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy phòng học [" + maPhong + "].");
            }
            String cur = asStr(old.get("trangThai"));
            String next = (requestedStatus != null && !requestedStatus.isBlank())
                    ? requestedStatus.trim()
                    : ("Đang sử dụng".equals(cur) ? "Ngừng áp dụng" : "Đang sử dụng");
            if (!ROOM_STATUSES.contains(next)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Trạng thái phòng chỉ chấp nhận: Đang sử dụng, Bảo trì hoặc Ngừng áp dụng.");
            }
            MasterDataDao.getInstance().updateRoom(conn, maPhong, asStr(old.get("tenPhong")),
                    ((Number) old.get("sucChuaToiDa")).intValue(), asStr(old.get("loaiPhong")), next);
            Map<String, Object> updated = MasterDataDao.getInstance().findRoomById(conn, maPhong);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Đổi trạng thái Phòng học (BR-22)", "PHONG_HOC", maPhong,
                    Map.of("trangThai", cur), Map.of("trangThai", next), "UC-15 / API-038.");
            return updated;
        });
    }

    public void assertCurriculumNotLockedByStudents(String maCTKRaw) throws Exception {
        String maCTK = req(maCTKRaw, "maCTK").toUpperCase(Locale.ROOT);
        try (java.sql.Connection conn = DataSourceProvider.getConnection()) {
            if (MasterDataDao.getInstance().findCurriculumById(conn, maCTK) == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy Chương trình khung [" + maCTK + "].");
            }
            if (MasterDataDao.getInstance().countStudentsUsingCurriculum(conn, maCTK) > 0) {
                throw AppException.of(ErrorCodes.ERR_PLAN_003);
            }
        }
    }

    public List<Map<String, Object>> getSemesterHolidays(String maHocKyRaw) throws Exception {
        String maHK = req(maHocKyRaw, "maHocKy").toUpperCase(Locale.ROOT);
        Map<String, Object> sem = MasterDataDao.getInstance().findSemesterById(maHK);
        if (sem == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHK + "].");
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> holidays = (List<Map<String, Object>>) sem.get("holidays");
        return holidays;
    }

    /**
     * API-039: PUT /api/v1/semesters/{maHK}/holidays.
     * Supports full replacement ({holidays:[...]}) as well as single add ({maKyNghi,tenNgayLe,tuNgay,denNgay})
     * or single remove ({removeMaKyNghi}) for Portal 2 compatibility.
     */
    @SuppressWarnings("unchecked")
    public Object updateSemesterHolidays(AuthPrincipal actor, String maHocKyRaw, Map<String, Object> body) throws Exception {
        String maHK = req(maHocKyRaw, "maHocKy").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> sem = MasterDataDao.getInstance().findSemesterById(conn, maHK);
            if (sem == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHK + "].");
            }
            List<Map<String, Object>> existingList = new ArrayList<>((List<Map<String, Object>>) sem.get("holidays"));
            List<Map<String, Object>> nextList;
            Object returnObj;

            if (body.get("holidays") instanceof List<?>) {
                nextList = normalizeHolidayMaps((List<?>) body.get("holidays"), maHK);
                returnObj = nextList;
            } else if (body.get("removeMaKyNghi") != null && !asStr(body.get("removeMaKyNghi")).isEmpty()) {
                String target = asStr(body.get("removeMaKyNghi"));
                nextList = new ArrayList<>();
                for (Map<String, Object> h : existingList) {
                    if (!target.equalsIgnoreCase(asStr(h.get("maKyNghi")))) {
                        nextList.add(h);
                    }
                }
                returnObj = Boolean.TRUE;
            } else {
                // Single holiday add/update mode (upsert by maKyNghi)
                List<Map<String, Object>> single = normalizeHolidayMaps(List.of(body), maHK);
                String newKey = asStr(single.get(0).get("maKyNghi"));
                nextList = new ArrayList<>();
                for (Map<String, Object> h : existingList) {
                    if (newKey.isEmpty() || !newKey.equalsIgnoreCase(asStr(h.get("maKyNghi")))) {
                        nextList.add(h);
                    }
                }
                nextList.addAll(single);
                returnObj = single.get(0);
            }

            // Validate every item & ensure no overlapping ranges
            List<ScheduleConflictUtil.HolidayItem> items = toHolidayItems(nextList);
            ScheduleConflictUtil.validateHolidayList(items);

            String newJson = JsonUtil.toJson(nextList);
            MasterDataDao.getInstance().updateSemesterHolidaysJson(conn, maHK, newJson);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật Lịch nghỉ Lễ học kỳ", "NAM_HOC_HOC_KY", maHK,
                    sem.get("lichNghiLeJSON"), newJson, "UC-15 / API-039.");
            return returnObj;
        });
    }

    public static List<ScheduleConflictUtil.HolidayItem> toHolidayItems(List<Map<String, Object>> list) {
        List<ScheduleConflictUtil.HolidayItem> items = new ArrayList<>();
        if (list == null) return items;
        for (Map<String, Object> m : list) {
            String id = asStr(m.get("maKyNghi"));
            String name = asStr(m.get("tenNgayLe"));
            LocalDate from = ValidationUtil.parseIsoDateOrThrow(asStr(m.get("tuNgay")), "tuNgay");
            LocalDate to = ValidationUtil.parseIsoDateOrThrow(asStr(m.get("denNgay")), "denNgay");
            items.add(new ScheduleConflictUtil.HolidayItem(id, name, from, to));
        }
        return items;
    }

    // ==================== API-040 & API-041: Courses, Weights (=100%) & Syllabus PDF ====================

    public List<Map<String, Object>> listCourses(String maKhoa, String trangThai, String keyword) throws Exception {
        return MasterDataDao.getInstance().listCourses(maKhoa, trangThai, keyword);
    }

    public Map<String, Object> createCourse(AuthPrincipal actor, Map<String, Object> input) throws Exception {
        String maMonHoc = req(asStr(input.get("maMonHoc")), "maMonHoc").toUpperCase(Locale.ROOT);
        String maKhoa = req(asStr(input.get("maKhoa")), "maKhoa").toUpperCase(Locale.ROOT);
        String tenMonHoc = req(asStr(input.get("tenMonHoc")), "tenMonHoc");
        int soTinChi = parseIntOrDefault(input.get("soTinChi"), 3);
        int soTietLT = parseIntOrDefault(input.get("soTietLT"), 30);
        int soTietTH = parseIntOrDefault(input.get("soTietTH"), 15);
        if (soTinChi < 1 || soTietLT < 0 || soTietTH < 0 || (soTietLT + soTietTH) <= 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Số tín chỉ >= 1 và tổng số tiết (LT + TH) phải > 0.");
        }
        BigDecimal heSo = parseDecimalOrDefault(input.get("heSoHocPhi"), BigDecimal.ONE);
        if (heSo.compareTo(BigDecimal.ONE) < 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Hệ số học phí (HeSoHocPhi) phải >= 1.00.");
        }
        int[] weights = extractAndValidateWeights(input, 20, 30, 50);
        String tyTrong = weights[0] + "-" + weights[1] + "-" + weights[2];
        String fileDeCuong = firstNonBlank(asStr(input.get("fileDeCuongPDF")), asStr(input.get("fileDeCuong")));

        return DataSourceProvider.inTransaction(conn -> {
            if (MasterDataDao.getInstance().findCourseById(conn, maMonHoc) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã môn học [" + maMonHoc + "] đã tồn tại.");
            }
            if (!StaffAccountDao.getInstance().facultyExistsAndActive(conn, maKhoa)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã Khoa [" + maKhoa + "] không tồn tại hoặc ngừng áp dụng.");
            }
            MasterDataDao.getInstance().insertCourse(conn, maMonHoc, maKhoa, tenMonHoc, soTinChi, soTietLT, soTietTH,
                    heSo, tyTrong, fileDeCuong.isEmpty() ? null : fileDeCuong);
            Map<String, Object> created = MasterDataDao.getInstance().findCourseById(conn, maMonHoc);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Tạo danh mục Môn học", "MON_HOC", maMonHoc, null, created, "UC-16 / API-040.");
            return created;
        });
    }

    public Map<String, Object> updateCourse(AuthPrincipal actor, String maMonRaw, Map<String, Object> input) throws Exception {
        String maMonHoc = req(maMonRaw, "maMonHoc").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findCourseById(conn, maMonHoc);
            if (old == null) throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy môn học [" + maMonHoc + "].");

            String maKhoa = firstNonBlank(asStr(input.get("maKhoa")), asStr(old.get("maKhoa"))).toUpperCase(Locale.ROOT);
            if (!StaffAccountDao.getInstance().facultyExistsAndActive(conn, maKhoa)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã Khoa [" + maKhoa + "] không tồn tại hoặc ngừng áp dụng.");
            }
            String tenMonHoc = firstNonBlank(asStr(input.get("tenMonHoc")), asStr(old.get("tenMonHoc")));
            int soTinChi = input.containsKey("soTinChi") ? parseIntOrDefault(input.get("soTinChi"), 0) : ((Number) old.get("soTinChi")).intValue();
            int soTietLT = input.containsKey("soTietLT") ? parseIntOrDefault(input.get("soTietLT"), -1) : ((Number) old.get("soTietLT")).intValue();
            int soTietTH = input.containsKey("soTietTH") ? parseIntOrDefault(input.get("soTietTH"), -1) : ((Number) old.get("soTietTH")).intValue();
            if (soTinChi < 1 || soTietLT < 0 || soTietTH < 0 || (soTietLT + soTietTH) <= 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Số tín chỉ >= 1 và tổng số tiết (LT + TH) phải > 0.");
            }
            BigDecimal heSo = input.containsKey("heSoHocPhi")
                    ? parseDecimalOrDefault(input.get("heSoHocPhi"), BigDecimal.ZERO)
                    : (BigDecimal) old.get("heSoHocPhi");
            if (heSo.compareTo(BigDecimal.ONE) < 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Hệ số học phí phải >= 1.00.");
            }

            int[] oldW = MasterDataDao.parseWeightsSafe(asStr(old.get("tyTrongQT_GK_CK")));
            int[] newW = extractAndValidateWeights(input, oldW[0], oldW[1], oldW[2]);
            String newTyTrong = newW[0] + "-" + newW[1] + "-" + newW[2];
            if (!newTyTrong.equals(asStr(old.get("tyTrongQT_GK_CK")))
                    && MasterDataDao.getInstance().hasActiveSectionsWithGradesForCourse(conn, maMonHoc)) {
                throw AppException.of(ErrorCodes.ERR_EXAM_002,
                        "Môn học [" + maMonHoc + "] đã có lớp học phần nhập điểm trong kỳ, không thể thay đổi tỷ trọng.");
            }

            String trangThai = firstNonBlank(asStr(input.get("trangThai")), asStr(old.get("trangThai")));
            if (!BASIC_STATUSES.contains(trangThai)) throw AppException.of(ErrorCodes.ERR_VAL_001);

            MasterDataDao.getInstance().updateCourse(conn, maMonHoc, maKhoa, tenMonHoc, soTinChi, soTietLT, soTietTH,
                    heSo, newTyTrong, (String) old.get("fileDeCuongPDF"), trangThai);
            Map<String, Object> updated = MasterDataDao.getInstance().findCourseById(conn, maMonHoc);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật danh mục Môn học", "MON_HOC", maMonHoc, old, updated, "UC-16 / API-040.");
            return updated;
        });
    }

    public Map<String, Object> toggleCourseStatus(AuthPrincipal actor, String maMonRaw, String requestedStatus) throws Exception {
        String maMonHoc = req(maMonRaw, "maMonHoc").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findCourseById(conn, maMonHoc);
            if (old == null) throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
            String cur = asStr(old.get("trangThai"));
            String next = (requestedStatus != null && !requestedStatus.isBlank())
                    ? requestedStatus.trim()
                    : ("Đang áp dụng".equals(cur) ? "Ngừng áp dụng" : "Đang áp dụng");
            if (!BASIC_STATUSES.contains(next)) throw AppException.of(ErrorCodes.ERR_VAL_001);
            MasterDataDao.getInstance().updateCourse(conn, maMonHoc, asStr(old.get("maKhoa")),
                    asStr(old.get("tenMonHoc")), ((Number) old.get("soTinChi")).intValue(),
                    ((Number) old.get("soTietLT")).intValue(), ((Number) old.get("soTietTH")).intValue(),
                    (BigDecimal) old.get("heSoHocPhi"), asStr(old.get("tyTrongQT_GK_CK")),
                    (String) old.get("fileDeCuongPDF"), next);
            Map<String, Object> updated = MasterDataDao.getInstance().findCourseById(conn, maMonHoc);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Đổi trạng thái Môn học (BR-22)", "MON_HOC", maMonHoc,
                    Map.of("trangThai", cur), Map.of("trangThai", next), "UC-16 / API-040.");
            return updated;
        });
    }

    /**
     * API-041: POST /api/v1/courses/{maMon}/syllabus.
     * - GVK can ONLY edit courses belonging to their own Faculty -> 403 ERR-RBAC-003.
     * - Enforces QT + GK + CK == 100 -> 422 ERR-PLAN-004.
     * - Enforces VAL-09 Magic Bytes %PDF- <= 10MB when uploading PDF.
     */
    public Map<String, Object> updateCourseSyllabus(AuthPrincipal actor, String maMonRaw,
                                                    Integer qt, Integer gk, Integer ck,
                                                    String pdfFileName, byte[] pdfBytes, String fallbackFileName)
            throws Exception {
        String maMonHoc = req(maMonRaw, "maMonHoc").toUpperCase(Locale.ROOT);
        if (qt == null || gk == null || ck == null || !ValidationUtil.isValidWeightSum(qt, gk, ck)) {
            throw AppException.of(ErrorCodes.ERR_PLAN_004);
        }
        String newTyTrong = qt + "-" + gk + "-" + ck;

        String storedPdfGuid = null;
        if (pdfBytes != null && pdfBytes.length > 0) {
            FileStorageService.StoredFile stored = FileStorageService.getInstance()
                    .store(pdfFileName, pdfBytes, FileStorageService.FileCategory.SYLLABUS_PDF);
            storedPdfGuid = stored.getGuidFileName();
        }
        final String uploadedGuid = storedPdfGuid;

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findCourseById(conn, maMonHoc);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy môn học [" + maMonHoc + "].");
            }
            // GVK Faculty Scope Check (BR-04 / UC-16)
            if (!actor.hasPermission("MASTER_COURSE_MANAGE")) {
                String courseKhoa = asStr(old.get("maKhoa"));
                if (actor.getMaKhoa() == null || !actor.getMaKhoa().equalsIgnoreCase(courseKhoa)) {
                    throw AppException.of(ErrorCodes.ERR_RBAC_003,
                            "Giáo vụ Khoa chỉ được cập nhật đề cương và tỷ trọng điểm cho môn học thuộc Khoa mình quản lý.");
                }
            }
            if (!newTyTrong.equals(asStr(old.get("tyTrongQT_GK_CK")))
                    && MasterDataDao.getInstance().hasActiveSectionsWithGradesForCourse(conn, maMonHoc)) {
                throw AppException.of(ErrorCodes.ERR_EXAM_002,
                        "Môn học [" + maMonHoc + "] đã có lớp nhập điểm trong kỳ, không thể sửa tỷ trọng điểm.");
            }

            String finalPdf = uploadedGuid != null ? uploadedGuid
                    : (fallbackFileName != null && !fallbackFileName.isBlank()
                    ? fallbackFileName.trim() : (String) old.get("fileDeCuongPDF"));
            MasterDataDao.getInstance().updateCourseSyllabusAndWeights(conn, maMonHoc, newTyTrong, finalPdf);
            Map<String, Object> updated = MasterDataDao.getInstance().findCourseById(conn, maMonHoc);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật Đề cương PDF & Tỷ trọng điểm", "MON_HOC", maMonHoc,
                    Map.of("tyTrong", old.get("tyTrongQT_GK_CK"), "fileDeCuong", String.valueOf(old.get("fileDeCuongPDF"))),
                    Map.of("tyTrong", newTyTrong, "fileDeCuong", String.valueOf(finalPdf)),
                    "UC-16 / API-041.");
            return updated;
        });
    }

    // ==================== API-042, API-043, API-044: Curricula (BR-24 + 5 Dynamic Thresholds) ====================

    public List<Map<String, Object>> listCurricula(String maNganh, String nienKhoa) throws Exception {
        return MasterDataDao.getInstance().listCurricula(maNganh, nienKhoa);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> createCurriculum(AuthPrincipal actor, Map<String, Object> input) throws Exception {
        String maCTK = req(asStr(input.get("maCTK")), "maCTK").toUpperCase(Locale.ROOT);
        String maNganh = req(asStr(input.get("maNganh")), "maNganh").toUpperCase(Locale.ROOT);
        String nienKhoa = req(asStr(input.get("nienKhoaApDung")), "nienKhoaApDung").toUpperCase(Locale.ROOT);
        String phienBan = firstNonBlank(asStr(input.get("phienBan")), "v" + nienKhoa);
        int tongTC = parseIntOrDefault(input.get("tongTinChiChuan"), 135);
        int tyLeTienTN = parseIntOrDefault(input.get("tyLeTinChiTienTN"), 80);
        int soTCNoTienTN = parseIntOrDefault(input.get("soTinChiNoToiDaTienTN"), 8);
        BigDecimal cpaTienTN = firstDecimal(input, new BigDecimal("2.00"), "cpaToiThieuTienTN", "CPA_ToiThieuTienTN", "cpA_ToiThieuTienTN");
        BigDecimal cpaTN = firstDecimal(input, new BigDecimal("2.00"), "cpaToiThieuTN", "CPA_ToiThieuTN", "cpA_ToiThieuTN");
        BigDecimal ctxh = firstDecimal(input, new BigDecimal("10.0"), "soNgayCTXHToiThieu", "SoNgayCTXH_ToiThieu", "soNgayCTXH_ToiThieu");
        String trangThai = firstNonBlank(asStr(input.get("trangThai")), "Đang áp dụng");

        validateCurriculumThresholds(tongTC, tyLeTienTN, soTCNoTienTN, cpaTienTN, cpaTN, ctxh, trangThai);

        List<Map<String, Object>> courseItems = extractCurriculumItems(input);

        return DataSourceProvider.inTransaction(conn -> {
            if (MasterDataDao.getInstance().findCurriculumById(conn, maCTK) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã Chương trình khung [" + maCTK + "] đã tồn tại.");
            }
            if (MasterDataDao.getInstance().findMajorById(conn, maNganh) == null) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã ngành [" + maNganh + "] không tồn tại.");
            }
            if (MasterDataDao.getInstance().curriculumVersionTupleExists(conn, maNganh, nienKhoa, phienBan, null)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001,
                        "Phiên bản Chương trình khung (" + maNganh + ", " + nienKhoa + ", " + phienBan + ") đã tồn tại.");
            }

            MasterDataDao.getInstance().insertCurriculum(conn, maCTK, maNganh, nienKhoa, phienBan,
                    tongTC, tyLeTienTN, soTCNoTienTN, cpaTienTN, cpaTN, ctxh, trangThai);

            Set<String> seenCourses = new HashSet<>();
            for (Map<String, Object> item : courseItems) {
                String maMon = req(asStr(item.get("maMonHoc")), "maMonHoc").toUpperCase(Locale.ROOT);
                if (!seenCourses.add(maMon)) {
                    throw AppException.of(ErrorCodes.ERR_DATA_001, "Trùng mã môn [" + maMon + "] trong chi tiết CTK.");
                }
                if (MasterDataDao.getInstance().findCourseById(conn, maMon) == null) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã môn học [" + maMon + "] không tồn tại.");
                }
                int hkDuKien = parseIntOrDefault(item.get("hocKyDuKien"), 1);
                if (hkDuKien < 1 || hkDuKien > 12) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Học kỳ dự kiến của môn [" + maMon + "] phải trong [1..12].");
                }
                String loaiHP = firstNonBlank(asStr(item.get("loaiHocPhan")), "Bắt buộc");
                boolean tqKL = parseBool(item.get("coTienQuyetKL"));
                boolean ttTN = parseBool(item.get("coMonThayTheTN"));
                MasterDataDao.getInstance().upsertCurriculumCourse(conn, maCTK, maMon, hkDuKien, loaiHP, tqKL, ttTN);
            }

            Map<String, Object> created = MasterDataDao.getInstance().findCurriculumById(conn, maCTK);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Tạo phiên bản Chương trình khung", "CHUONG_TRINH_KHUNG", maCTK, null, created, "UC-17 / API-042.");
            return created;
        });
    }

    /**
     * API-042 (PUT): Updates a draft/unused Curriculum. Strictly blocks editing any CTK with >= 1 student (409 ERR-PLAN-003 - BR-24).
     */
    public Map<String, Object> updateCurriculum(AuthPrincipal actor, String maCTKRaw, Map<String, Object> input) throws Exception {
        String maCTK = req(maCTKRaw, "maCTK").toUpperCase(Locale.ROOT);
        List<Map<String, Object>> courseItems = extractCurriculumItems(input);

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findCurriculumById(conn, maCTK);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy Chương trình khung [" + maCTK + "].");
            }
            // BR-24 / AC-24: Block direct edit once active students are assigned to this curriculum version
            if (MasterDataDao.getInstance().countStudentsUsingCurriculum(conn, maCTK) > 0) {
                throw AppException.of(ErrorCodes.ERR_PLAN_003);
            }

            int tongTC = input.containsKey("tongTinChiChuan")
                    ? parseIntOrDefault(input.get("tongTinChiChuan"), 0) : ((Number) old.get("tongTinChiChuan")).intValue();
            int tyLeTienTN = input.containsKey("tyLeTinChiTienTN")
                    ? parseIntOrDefault(input.get("tyLeTinChiTienTN"), 0) : ((Number) old.get("tyLeTinChiTienTN")).intValue();
            int soTCNoTienTN = input.containsKey("soTinChiNoToiDaTienTN")
                    ? parseIntOrDefault(input.get("soTinChiNoToiDaTienTN"), -1) : ((Number) old.get("soTinChiNoToiDaTienTN")).intValue();
            BigDecimal cpaTienTN = firstDecimal(input, (BigDecimal) old.get("cpaToiThieuTienTN"), "cpaToiThieuTienTN", "CPA_ToiThieuTienTN", "cpA_ToiThieuTienTN");
            BigDecimal cpaTN = firstDecimal(input, (BigDecimal) old.get("cpaToiThieuTN"), "cpaToiThieuTN", "CPA_ToiThieuTN", "cpA_ToiThieuTN");
            BigDecimal ctxh = firstDecimal(input, (BigDecimal) old.get("soNgayCTXHToiThieu"), "soNgayCTXHToiThieu", "SoNgayCTXH_ToiThieu", "soNgayCTXH_ToiThieu");
            String trangThai = firstNonBlank(asStr(input.get("trangThai")), asStr(old.get("trangThai")));
            validateCurriculumThresholds(tongTC, tyLeTienTN, soTCNoTienTN, cpaTienTN, cpaTN, ctxh, trangThai);

            MasterDataDao.getInstance().updateCurriculum(conn, maCTK, tongTC, tyLeTienTN, soTCNoTienTN,
                    cpaTienTN, cpaTN, ctxh, trangThai);

            for (Map<String, Object> item : courseItems) {
                String maMon = req(asStr(item.get("maMonHoc")), "maMonHoc").toUpperCase(Locale.ROOT);
                if (MasterDataDao.getInstance().findCourseById(conn, maMon) == null) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã môn học [" + maMon + "] không tồn tại.");
                }
                int hkDuKien = parseIntOrDefault(item.get("hocKyDuKien"), 1);
                String loaiHP = firstNonBlank(asStr(item.get("loaiHocPhan")), "Bắt buộc");
                MasterDataDao.getInstance().upsertCurriculumCourse(conn, maCTK, maMon, hkDuKien, loaiHP,
                        parseBool(item.get("coTienQuyetKL")), parseBool(item.get("coMonThayTheTN")));
            }

            Map<String, Object> updated = MasterDataDao.getInstance().findCurriculumById(conn, maCTK);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật Chương trình khung (chưa có SV)", "CHUONG_TRINH_KHUNG", maCTK, old, updated, "UC-17 / API-042.");
            return updated;
        });
    }

    public Map<String, Object> addCourseToCurriculum(AuthPrincipal actor, String maCTKRaw, Map<String, Object> item) throws Exception {
        String maCTK = req(maCTKRaw, "maCTK").toUpperCase(Locale.ROOT);
        String maMon = req(asStr(item.get("maMonHoc")), "maMonHoc").toUpperCase(Locale.ROOT);
        int hkDuKien = parseIntOrDefault(item.get("hocKyDuKien"), 1);
        if (hkDuKien < 1 || hkDuKien > 12) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Học kỳ dự kiến phải nằm trong [1..12].");
        }
        String loaiHP = firstNonBlank(asStr(item.get("loaiHocPhan")), "Bắt buộc");
        if (!"Bắt buộc".equals(loaiHP) && !"Tự chọn".equals(loaiHP)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Loại học phần phải là 'Bắt buộc' hoặc 'Tự chọn'.");
        }
        boolean tqKL = parseBool(item.get("coTienQuyetKL"));
        boolean ttTN = parseBool(item.get("coMonThayTheTN"));

        return DataSourceProvider.inTransaction(conn -> {
            if (MasterDataDao.getInstance().findCurriculumById(conn, maCTK) == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
            }
            if (MasterDataDao.getInstance().countStudentsUsingCurriculum(conn, maCTK) > 0) {
                throw AppException.of(ErrorCodes.ERR_PLAN_003);
            }
            Map<String, Object> course = MasterDataDao.getInstance().findCourseById(conn, maMon);
            if (course == null) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã môn học [" + maMon + "] không tồn tại.");
            }
            MasterDataDao.getInstance().upsertCurriculumCourse(conn, maCTK, maMon, hkDuKien, loaiHP, tqKL, ttTN);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maCTK", maCTK);
            out.put("maMonHoc", maMon);
            out.put("tenMonHoc", course.get("tenMonHoc"));
            out.put("soTinChi", course.get("soTinChi"));
            out.put("hocKyDuKien", hkDuKien);
            out.put("loaiHocPhan", loaiHP);
            out.put("coTienQuyetKL", tqKL);
            out.put("coMonThayTheTN", ttTN);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Thêm môn vào Chương trình khung", "CT_CHUONG_TRINH_KHUNG", maCTK + ":" + maMon,
                    null, out, "UC-17 / API-042.");
            return out;
        });
    }

    /**
     * API-043: POST /api/v1/curricula/{maCTK}/clone — clones an existing CTK & all courses for a new cohort.
     */
    public Map<String, Object> cloneCurriculum(AuthPrincipal actor, String sourceMaCTKRaw, Map<String, Object> input) throws Exception {
        String sourceMaCTK = req(sourceMaCTKRaw, "sourceMaCTK").toUpperCase(Locale.ROOT);
        String newMaCTK = req(firstNonBlank(asStr(input.get("newMaCTK")), asStr(input.get("maCTK"))), "newMaCTK")
                .toUpperCase(Locale.ROOT);
        String newNienKhoa = req(firstNonBlank(asStr(input.get("newNienKhoa")), asStr(input.get("nienKhoaApDung"))), "newNienKhoa")
                .toUpperCase(Locale.ROOT);
        String newPhienBan = firstNonBlank(asStr(input.get("newPhienBan")), asStr(input.get("phienBan")), "v" + newNienKhoa);

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> src = MasterDataDao.getInstance().findCurriculumById(conn, sourceMaCTK);
            if (src == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy Chương trình khung nguồn [" + sourceMaCTK + "].");
            }
            if (MasterDataDao.getInstance().findCurriculumById(conn, newMaCTK) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã Chương trình khung mới [" + newMaCTK + "] đã tồn tại.");
            }
            String maNganh = asStr(src.get("maNganh"));
            if (MasterDataDao.getInstance().curriculumVersionTupleExists(conn, maNganh, newNienKhoa, newPhienBan, null)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001,
                        "Phiên bản CTK cho ngành [" + maNganh + "] niên khóa [" + newNienKhoa + "] đã tồn tại.");
            }

            int tongTC = input.containsKey("tongTinChiChuan")
                    ? parseIntOrDefault(input.get("tongTinChiChuan"), 0) : ((Number) src.get("tongTinChiChuan")).intValue();
            int tyLeTienTN = input.containsKey("tyLeTinChiTienTN")
                    ? parseIntOrDefault(input.get("tyLeTinChiTienTN"), 0) : ((Number) src.get("tyLeTinChiTienTN")).intValue();
            int soTCNoTienTN = input.containsKey("soTinChiNoToiDaTienTN")
                    ? parseIntOrDefault(input.get("soTinChiNoToiDaTienTN"), -1) : ((Number) src.get("soTinChiNoToiDaTienTN")).intValue();
            BigDecimal cpaTienTN = firstDecimal(input, (BigDecimal) src.get("cpaToiThieuTienTN"), "cpaToiThieuTienTN", "CPA_ToiThieuTienTN", "cpA_ToiThieuTienTN");
            BigDecimal cpaTN = firstDecimal(input, (BigDecimal) src.get("cpaToiThieuTN"), "cpaToiThieuTN", "CPA_ToiThieuTN", "cpA_ToiThieuTN");
            BigDecimal ctxh = firstDecimal(input, (BigDecimal) src.get("soNgayCTXHToiThieu"), "soNgayCTXHToiThieu", "SoNgayCTXH_ToiThieu", "soNgayCTXH_ToiThieu");
            String trangThai = firstNonBlank(asStr(input.get("trangThai")), "Đang áp dụng");

            validateCurriculumThresholds(tongTC, tyLeTienTN, soTCNoTienTN, cpaTienTN, cpaTN, ctxh, trangThai);

            MasterDataDao.getInstance().insertCurriculum(conn, newMaCTK, maNganh, newNienKhoa, newPhienBan,
                    tongTC, tyLeTienTN, soTCNoTienTN, cpaTienTN, cpaTN, ctxh, trangThai);
            int copiedCourses = MasterDataDao.getInstance().cloneCurriculumCourses(conn, sourceMaCTK, newMaCTK);

            Map<String, Object> cloned = MasterDataDao.getInstance().findCurriculumById(conn, newMaCTK);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Nhân bản phiên bản Chương trình khung", "CHUONG_TRINH_KHUNG", newMaCTK,
                    Map.of("sourceMaCTK", sourceMaCTK),
                    Map.of("newMaCTK", newMaCTK, "newNienKhoa", newNienKhoa, "copiedCourses", copiedCourses),
                    "Nhân bản CTK cho khóa mới theo BR-24 (UC-17 / API-043).");
            return cloned;
        });
    }

    /**
     * API-044: GET /api/v1/students/me/curriculum (JWT-pinned MaSV).
     */
    public Map<String, Object> getMyCurriculum(AuthPrincipal principal) throws Exception {
        Map<String, Object> data = MasterDataDao.getInstance().loadStudentCurriculumProgress(principal.getMaTaiKhoan());
        if (data == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy Chương trình khung của sinh viên.");
        }
        return data;
    }

    // ==================== API-045: Semesters (VAL-15 + Post-lock Deadline Audit) ====================

    public List<Map<String, Object>> listSemesters() throws Exception {
        return MasterDataDao.getInstance().listSemesters();
    }

    public Map<String, Object> createSemester(AuthPrincipal actor, Map<String, Object> input) throws Exception {
        String maHocKy = req(asStr(input.get("maHocKy")), "maHocKy").toUpperCase(Locale.ROOT);
        if (!ValidationUtil.isValidMaHocKy(maHocKy)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã học kỳ [" + maHocKy + "] không đúng quy chuẩn VAL-17 (VD: HK1_2627).");
        }
        String namHoc = req(asStr(input.get("namHoc")), "namHoc");
        String loaiKy = firstNonBlank(asStr(input.get("loaiKy")), "Chính");
        if (!SEMESTER_TYPES.contains(loaiKy)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Loại học kỳ chỉ chấp nhận 'Chính' hoặc 'Hè'.");
        }
        LocalDate ngayBatDau = ValidationUtil.parseIsoDateOrThrow(asStr(input.get("ngayBatDau")), "ngayBatDau");
        LocalDate ngayKetThuc = ValidationUtil.parseIsoDateOrThrow(asStr(input.get("ngayKetThuc")), "ngayKetThuc");
        if (!ngayBatDau.isBefore(ngayKetThuc)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Ngày bắt đầu học kỳ phải nhỏ hơn ngày kết thúc.");
        }
        LocalDateTime ngayChotSoDK = ValidationUtil.parseIsoDateTimeOrThrow(asStr(input.get("ngayChotSoDK")), "ngayChotSoDK", false);
        String hanHpStr = asStr(input.get("ngayHanChotHocPhi"));
        LocalDate ngayHanChotHP = hanHpStr.isEmpty() ? null : ValidationUtil.parseIsoDateOrThrow(hanHpStr, "ngayHanChotHocPhi");

        // VAL-15: Chính >= +14 days, Hè >= +5 days -> 422 ERR-PLAN-005
        if (ngayChotSoDK != null && ngayHanChotHP != null) {
            if (!ValidationUtil.isValidTuitionDeadline(ngayChotSoDK.toLocalDate(), ngayHanChotHP, loaiKy)) {
                throw AppException.of(ErrorCodes.ERR_PLAN_005);
            }
        }

        return DataSourceProvider.inTransaction(conn -> {
            if (MasterDataDao.getInstance().findSemesterById(conn, maHocKy) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã học kỳ [" + maHocKy + "] đã tồn tại.");
            }
            MasterDataDao.getInstance().insertSemester(conn, maHocKy, namHoc, ngayBatDau, ngayKetThuc,
                    loaiKy, ngayChotSoDK, ngayHanChotHP);
            Map<String, Object> created = MasterDataDao.getInstance().findSemesterById(conn, maHocKy);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Khởi tạo Năm học – Học kỳ", "NAM_HOC_HOC_KY", maHocKy, null, created, "UC-18 / API-045.");
            return created;
        });
    }

    public Map<String, Object> updateSemester(AuthPrincipal actor, String maHocKyRaw, Map<String, Object> input) throws Exception {
        String maHocKy = req(maHocKyRaw, "maHocKy").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findSemesterById(conn, maHocKy);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHocKy + "].");
            }
            boolean isLocked = "Đã khóa sổ đăng ký".equals(old.get("trangThaiDotDK"));

            String namHoc = firstNonBlank(asStr(input.get("namHoc")), asStr(old.get("namHoc")));
            String loaiKy = firstNonBlank(asStr(input.get("loaiKy")), asStr(old.get("loaiKy")));
            if (!SEMESTER_TYPES.contains(loaiKy)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Loại học kỳ chỉ chấp nhận 'Chính' hoặc 'Hè'.");
            }
            LocalDate ngayBatDau = ValidationUtil.parseIsoDateOrThrow(
                    firstNonBlank(asStr(input.get("ngayBatDau")), asStr(old.get("ngayBatDau"))), "ngayBatDau");
            LocalDate ngayKetThuc = ValidationUtil.parseIsoDateOrThrow(
                    firstNonBlank(asStr(input.get("ngayKetThuc")), asStr(old.get("ngayKetThuc"))), "ngayKetThuc");
            if (!ngayBatDau.isBefore(ngayKetThuc)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Ngày bắt đầu học kỳ phải nhỏ hơn ngày kết thúc.");
            }

            String chotStr = firstNonBlank(asStr(input.get("ngayChotSoDK")), asStr(old.get("ngayChotSoDK")));
            LocalDateTime ngayChotSoDK = chotStr.isEmpty() ? null
                    : ValidationUtil.parseIsoDateTimeOrThrow(chotStr, "ngayChotSoDK", false);

            String oldHanHpStr = asStr(old.get("ngayHanChotHocPhi"));
            String newHanHpStr = firstNonBlank(asStr(input.get("ngayHanChotHocPhi")), oldHanHpStr);
            LocalDate ngayHanChotHP = newHanHpStr.isEmpty() ? null
                    : ValidationUtil.parseIsoDateOrThrow(newHanHpStr, "ngayHanChotHocPhi");

            // VAL-15: Chính >= +14 days, Hè >= +5 days -> 422 ERR-PLAN-005
            if (ngayChotSoDK != null && ngayHanChotHP != null) {
                if (!ValidationUtil.isValidTuitionDeadline(ngayChotSoDK.toLocalDate(), ngayHanChotHP, loaiKy)) {
                    throw AppException.of(ErrorCodes.ERR_PLAN_005);
                }
            }

            boolean deadlineChanged = !newHanHpStr.equals(oldHanHpStr);
            String lyDo = asStr(input.get("lyDo"));
            if (isLocked && deadlineChanged && lyDo.isEmpty()) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Thay đổi hạn đóng học phí sau khi đã chốt sổ đăng ký bắt buộc phải nhập lý do (lyDo) để lưu AUDIT_LOG.");
            }

            MasterDataDao.getInstance().updateSemester(conn, maHocKy, namHoc, ngayBatDau, ngayKetThuc,
                    loaiKy, ngayChotSoDK, ngayHanChotHP);
            Map<String, Object> updated = MasterDataDao.getInstance().findSemesterById(conn, maHocKy);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    (isLocked && deadlineChanged) ? "Điều chỉnh hạn đóng học phí sau chốt sổ" : "Cập nhật Năm học – Học kỳ",
                    "NAM_HOC_HOC_KY", maHocKy,
                    Map.of("ngayHanChotHocPhi", oldHanHpStr, "ngayChotSoDK", asStr(old.get("ngayChotSoDK"))),
                    Map.of("ngayHanChotHocPhi", newHanHpStr, "ngayChotSoDK", chotStr),
                    lyDo.isEmpty() ? "Cập nhật thông tin học kỳ (UC-18 / API-045)." : lyDo);
            return updated;
        });
    }

    // ==================== API-046: Certificate Types (MaNganh + NienKhoaApDung) ====================

    public List<Map<String, Object>> listCertificateTypes(String maNganh, String nienKhoa,
                                                          String loaiCapPhat, String trangThai) throws Exception {
        return MasterDataDao.getInstance().listCertificateTypes(maNganh, nienKhoa, loaiCapPhat, trangThai);
    }

    public Map<String, Object> createCertificateType(AuthPrincipal actor, Map<String, Object> input) throws Exception {
        String maLoaiCC = req(asStr(input.get("maLoaiCC")), "maLoaiCC").toUpperCase(Locale.ROOT);
        String maNganh = req(asStr(input.get("maNganh")), "maNganh").toUpperCase(Locale.ROOT);
        String nienKhoa = req(asStr(input.get("nienKhoaApDung")), "nienKhoaApDung").toUpperCase(Locale.ROOT);
        String tenCC = req(asStr(input.get("tenChungChi")), "tenChungChi");
        String loaiCapPhat = firstNonBlank(asStr(input.get("loaiCapPhat")), "Quốc tế");
        if (!CERT_ISSUE_TYPES.contains(loaiCapPhat)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Loại cấp phát chỉ chấp nhận 'Quốc tế' hoặc 'Nội bộ'.");
        }
        String dieuKienDat = req(asStr(input.get("dieuKienDat")), "dieuKienDat");
        boolean coBatBuoc = input.containsKey("coBatBuoc") ? parseBool(input.get("coBatBuoc"))
                : (input.containsKey("batBuoc") ? parseBool(input.get("batBuoc")) : true);

        return DataSourceProvider.inTransaction(conn -> {
            if (MasterDataDao.getInstance().findCertificateTypeById(conn, maLoaiCC) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã loại chứng chỉ [" + maLoaiCC + "] đã tồn tại.");
            }
            if (MasterDataDao.getInstance().findMajorById(conn, maNganh) == null) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã ngành [" + maNganh + "] không tồn tại.");
            }
            if (MasterDataDao.getInstance().certificateTupleExists(conn, maNganh, nienKhoa, tenCC, null)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001,
                        "Tổ hợp chứng chỉ (" + maNganh + ", " + nienKhoa + ", " + tenCC + ") đã tồn tại.");
            }
            MasterDataDao.getInstance().insertCertificateType(conn, maLoaiCC, maNganh, nienKhoa, tenCC,
                    loaiCapPhat, dieuKienDat, coBatBuoc);
            Map<String, Object> created = MasterDataDao.getInstance().findCertificateTypeById(conn, maLoaiCC);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Tạo danh mục Chứng chỉ chuẩn đầu ra", "DANH_MUC_CHUNG_CHI", maLoaiCC, null, created, "UC-18 / API-046.");
            return created;
        });
    }

    public Map<String, Object> updateCertificateType(AuthPrincipal actor, String maLoaiCCRaw, Map<String, Object> input)
            throws Exception {
        String maLoaiCC = req(maLoaiCCRaw, "maLoaiCC").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findCertificateTypeById(conn, maLoaiCC);
            if (old == null) throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
            String maNganh = firstNonBlank(asStr(input.get("maNganh")), asStr(old.get("maNganh"))).toUpperCase(Locale.ROOT);
            if (MasterDataDao.getInstance().findMajorById(conn, maNganh) == null) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã ngành [" + maNganh + "] không tồn tại.");
            }
            String nienKhoa = firstNonBlank(asStr(input.get("nienKhoaApDung")), asStr(old.get("nienKhoaApDung"))).toUpperCase(Locale.ROOT);
            String tenCC = firstNonBlank(asStr(input.get("tenChungChi")), asStr(old.get("tenChungChi")));
            if (MasterDataDao.getInstance().certificateTupleExists(conn, maNganh, nienKhoa, tenCC, maLoaiCC)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Tổ hợp (Ngành, Niên khóa, Tên chứng chỉ) đã tồn tại.");
            }
            String loaiCapPhat = firstNonBlank(asStr(input.get("loaiCapPhat")), asStr(old.get("loaiCapPhat")));
            if (!CERT_ISSUE_TYPES.contains(loaiCapPhat)) throw AppException.of(ErrorCodes.ERR_VAL_001);
            String dieuKienDat = firstNonBlank(asStr(input.get("dieuKienDat")), asStr(old.get("dieuKienDat")));
            boolean coBatBuoc = input.containsKey("coBatBuoc") ? parseBool(input.get("coBatBuoc"))
                    : (input.containsKey("batBuoc") ? parseBool(input.get("batBuoc")) : Boolean.TRUE.equals(old.get("coBatBuoc")));
            String trangThai = firstNonBlank(asStr(input.get("trangThai")), asStr(old.get("trangThai")));
            if (!BASIC_STATUSES.contains(trangThai)) throw AppException.of(ErrorCodes.ERR_VAL_001);

            MasterDataDao.getInstance().updateCertificateType(conn, maLoaiCC, maNganh, nienKhoa, tenCC,
                    loaiCapPhat, dieuKienDat, coBatBuoc, trangThai);
            Map<String, Object> updated = MasterDataDao.getInstance().findCertificateTypeById(conn, maLoaiCC);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật Chứng chỉ chuẩn đầu ra", "DANH_MUC_CHUNG_CHI", maLoaiCC, old, updated, "UC-18 / API-046.");
            return updated;
        });
    }

    public Map<String, Object> toggleCertificateTypeStatus(AuthPrincipal actor, String maLoaiCCRaw, String requestedStatus)
            throws Exception {
        String maLoaiCC = req(maLoaiCCRaw, "maLoaiCC").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = MasterDataDao.getInstance().findCertificateTypeById(conn, maLoaiCC);
            if (old == null) throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
            String cur = asStr(old.get("trangThai"));
            String next = (requestedStatus != null && !requestedStatus.isBlank())
                    ? requestedStatus.trim()
                    : ("Đang áp dụng".equals(cur) ? "Ngừng áp dụng" : "Đang áp dụng");
            if (!BASIC_STATUSES.contains(next)) throw AppException.of(ErrorCodes.ERR_VAL_001);
            MasterDataDao.getInstance().updateCertificateType(conn, maLoaiCC, asStr(old.get("maNganh")),
                    asStr(old.get("nienKhoaApDung")), asStr(old.get("tenChungChi")), asStr(old.get("loaiCapPhat")),
                    asStr(old.get("dieuKienDat")), Boolean.TRUE.equals(old.get("coBatBuoc")), next);
            Map<String, Object> updated = MasterDataDao.getInstance().findCertificateTypeById(conn, maLoaiCC);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Đổi trạng thái Chứng chỉ ĐR (BR-22)", "DANH_MUC_CHUNG_CHI", maLoaiCC,
                    Map.of("trangThai", cur), Map.of("trangThai", next), "UC-18 / API-046.");
            return updated;
        });
    }

    // ==================== Private Validation Helpers ====================

    private static int[] extractAndValidateWeights(Map<String, Object> input, int defQt, int defGk, int defCk) {
        if (input.containsKey("tyTrongQT_GK_CK") && !asStr(input.get("tyTrongQT_GK_CK")).isEmpty()) {
            String[] p = asStr(input.get("tyTrongQT_GK_CK")).split("-");
            if (p.length != 3) {
                throw AppException.of(ErrorCodes.ERR_PLAN_004);
            }
            try {
                int qt = Integer.parseInt(p[0].trim());
                int gk = Integer.parseInt(p[1].trim());
                int ck = Integer.parseInt(p[2].trim());
                if (!ValidationUtil.isValidWeightSum(qt, gk, ck)) throw AppException.of(ErrorCodes.ERR_PLAN_004);
                return new int[]{qt, gk, ck};
            } catch (NumberFormatException ex) {
                throw AppException.of(ErrorCodes.ERR_PLAN_004);
            }
        }
        int qt = input.containsKey("tyTrongQT") ? parseIntOrDefault(input.get("tyTrongQT"), -1) : defQt;
        int gk = input.containsKey("tyTrongGK") ? parseIntOrDefault(input.get("tyTrongGK"), -1) : defGk;
        int ck = input.containsKey("tyTrongCK") ? parseIntOrDefault(input.get("tyTrongCK"), -1) : defCk;
        if (!ValidationUtil.isValidWeightSum(qt, gk, ck)) {
            throw AppException.of(ErrorCodes.ERR_PLAN_004);
        }
        return new int[]{qt, gk, ck};
    }

    private static void validateCurriculumThresholds(int tongTC, int tyLeTienTN, int soTCNoTienTN,
                                                     BigDecimal cpaTienTN, BigDecimal cpaTN, BigDecimal ctxh,
                                                     String trangThai) {
        if (tongTC <= 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tổng tín chỉ chuẩn (TongTinChiChuan) phải > 0.");
        }
        if (tyLeTienTN < 1 || tyLeTienTN > 100) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tỷ lệ tín chỉ Tiền tốt nghiệp phải trong [1..100]%.");
        }
        if (soTCNoTienTN < 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Số tín chỉ nợ tối đa Tiền tốt nghiệp phải >= 0.");
        }
        BigDecimal four = new BigDecimal("4.00");
        if (cpaTienTN == null || cpaTienTN.compareTo(BigDecimal.ZERO) < 0 || cpaTienTN.compareTo(four) > 0
                || cpaTN == null || cpaTN.compareTo(BigDecimal.ZERO) < 0 || cpaTN.compareTo(four) > 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Ngưỡng CPA tối thiểu phải nằm trong [0.00..4.00].");
        }
        if (ctxh == null || ctxh.compareTo(BigDecimal.ZERO) < 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Số ngày CTXH tối thiểu phải >= 0.");
        }
        if (!CTK_STATUSES.contains(trangThai)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Trạng thái Chương trình khung không hợp lệ.");
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> extractCurriculumItems(Map<String, Object> input) {
        Object raw = input.get("chiTietMon") != null ? input.get("chiTietMon") : input.get("courses");
        if (!(raw instanceof List<?>)) {
            return List.of();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : (List<?>) raw) {
            if (o instanceof Map<?, ?>) {
                Map<String, Object> m = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                    m.put(String.valueOf(e.getKey()), e.getValue());
                }
                out.add(m);
            }
        }
        return out;
    }

    private static List<Map<String, Object>> normalizeHolidayMaps(List<?> rawList, String maHK) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : rawList) {
            if (o instanceof Map<?, ?>) {
                Map<?, ?> src = (Map<?, ?>) o;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("maKyNghi", asStr(src.get("maKyNghi")));
                m.put("maHocKy", maHK);
                m.put("tenNgayLe", asStr(src.get("tenNgayLe")));
                m.put("tuNgay", normalizeDateToIso(asStr(src.get("tuNgay"))));
                m.put("denNgay", normalizeDateToIso(asStr(src.get("denNgay"))));
                out.add(m);
            }
        }
        return out;
    }

    private static String normalizeDateToIso(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.matches("^\\d{2}/\\d{2}/\\d{4}$")) {
            String[] parts = s.split("/");
            return parts[2] + "-" + parts[1] + "-" + parts[0];
        }
        return s;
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

    private static int parseIntOrDefault(Object o, int def) {
        if (o == null) return def;
        if (o instanceof Number) return ((Number) o).intValue();
        String s = String.valueOf(o).trim();
        if (s.isEmpty()) return def;
        try { return Integer.parseInt(s); }
        catch (NumberFormatException e) { throw AppException.of(ErrorCodes.ERR_VAL_001, "Giá trị số nguyên không hợp lệ: " + s); }
    }

    private static BigDecimal parseDecimalOrDefault(Object o, BigDecimal def) {
        if (o == null) return def;
        if (o instanceof BigDecimal) return (BigDecimal) o;
        if (o instanceof Number) return new BigDecimal(String.valueOf(o));
        String s = String.valueOf(o).trim();
        if (s.isEmpty()) return def;
        try { return new BigDecimal(s.replace(',', '.')); }
        catch (NumberFormatException e) { throw AppException.of(ErrorCodes.ERR_VAL_001, "Giá trị số thập phân không hợp lệ: " + s); }
    }

    private static BigDecimal firstDecimal(Map<String, Object> map, BigDecimal def, String... keys) {
        for (String k : keys) {
            if (map.containsKey(k) && map.get(k) != null && !asStr(map.get(k)).isEmpty()) {
                return parseDecimalOrDefault(map.get(k), def);
            }
        }
        return def;
    }

    private static boolean parseBool(Object o) {
        if (o instanceof Boolean) return (Boolean) o;
        if (o == null) return false;
        String s = String.valueOf(o).trim();
        return "true".equalsIgnoreCase(s) || "1".equals(s);
    }
}
