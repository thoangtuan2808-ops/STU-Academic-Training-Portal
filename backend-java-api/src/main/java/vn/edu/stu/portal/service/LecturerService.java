package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ExcelReportUtil;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.LecturerDao;
import vn.edu.stu.portal.dao.StaffAccountDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Business service for Lecturer management, HR Excel Upsert Import (Partial Commit) & Self Profile
 * (UC-12 | API-031..033).
 */
public class LecturerService {

    public static final Set<String> VALID_DEGREES = Set.of(
            "Cử nhân/Kỹ sư", "Cử nhân", "Kỹ sư", "Thạc sĩ", "Tiến sĩ", "Phó Giáo sư", "Giáo sư"
    );

    public static final Set<String> VALID_LECTURER_STATUSES = Set.of(
            "Đang giảng dạy", "Ngừng giảng dạy"
    );

    private static volatile LecturerService instance;

    public static LecturerService getInstance() {
        if (instance == null) {
            synchronized (LecturerService.class) {
                if (instance == null) {
                    instance = new LecturerService();
                }
            }
        }
        return instance;
    }

    public Object listLecturers(String maKhoa, String trangThaiGV, String keyword,
                                String pageParam, String pageSizeParam, String sortDirParam) throws Exception {
        boolean wantPaged = (pageParam != null && !pageParam.isBlank()) || (pageSizeParam != null && !pageSizeParam.isBlank());
        if (wantPaged) {
            ValidationUtil.PageRequest pr = ValidationUtil.parsePagination(pageParam, pageSizeParam, keyword, sortDirParam);
            LecturerDao.LecturerPage page = LecturerDao.getInstance().listLecturers(
                    maKhoa, trangThaiGV, pr.getKeyword(), pr.getOffset(), pr.getPageSize(), pr.getSortDir()
            );
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", page.getItems());
            out.put("page", pr.getPage());
            out.put("pageSize", pr.getPageSize());
            out.put("totalItems", page.getTotalItems());
            out.put("totalPages", (long) Math.ceil(page.getTotalItems() / (double) pr.getPageSize()));
            return out;
        }
        return LecturerDao.getInstance().listLecturers(maKhoa, trangThaiGV, keyword, null, null, sortDirParam).getItems();
    }

    public Map<String, Object> createLecturer(AuthPrincipal actor, Map<String, Object> input) throws Exception {
        String maGV = requireTrimmed(asStr(input.get("maGV")), "maGV").toUpperCase(Locale.ROOT);
        if (!ValidationUtil.isValidUsername(maGV)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã giảng viên không hợp lệ (2–20 ký tự chữ/số/gạch dưới).");
        }
        String maKhoa = requireTrimmed(asStr(input.get("maKhoa")), "maKhoa").toUpperCase(Locale.ROOT);
        String hoTen = requireTrimmed(asStr(input.get("hoTen")), "hoTen");
        if (hoTen.length() < 2 || hoTen.length() > 100) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Họ tên giảng viên phải từ 2 đến 100 ký tự.");
        }
        String email = requireTrimmed(firstNonBlank(asStr(input.get("emailTruong")), asStr(input.get("email"))), "emailTruong")
                .toLowerCase(Locale.ROOT);
        if (!ValidationUtil.isValidSchoolEmail(email)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Email trường phải đúng định dạng @stu.edu.vn (VAL-04).");
        }
        String hocVi = validateDegree(firstNonBlank(asStr(input.get("hocVi")), "Thạc sĩ"));
        String boMon = asStr(input.get("boMon"));
        String dienThoai = firstNonBlank(asStr(input.get("dienThoai")), asStr(input.get("soDienThoai")));
        String trangThaiGV = firstNonBlank(asStr(input.get("trangThaiGV")), "Đang giảng dạy");
        if (!VALID_LECTURER_STATUSES.contains(trangThaiGV)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Trạng thái giảng viên chỉ chấp nhận 'Đang giảng dạy' hoặc 'Ngừng giảng dạy'.");
        }

        return DataSourceProvider.inTransaction(conn -> {
            if (!StaffAccountDao.getInstance().facultyExistsAndActive(conn, maKhoa)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã Khoa [" + maKhoa + "] không tồn tại hoặc đã ngừng áp dụng.");
            }
            if (StaffAccountDao.getInstance().accountExists(conn, maGV)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã giảng viên [" + maGV + "] đã tồn tại.");
            }
            if (StaffAccountDao.getInstance().emailExists(conn, email, null)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Email trường [" + email + "] đã được sử dụng.");
            }

            LecturerDao.getInstance().insertLecturerWithPendingAccount(
                    conn, maGV, maKhoa, hoTen, email, hocVi, boMon, dienThoai, trangThaiGV
            );
            Map<String, Object> created = LecturerDao.getInstance().findLecturerById(conn, maGV);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Thêm mới hồ sơ Giảng viên", "GIANG_VIEN", maGV,
                    null, created, "Tạo hồ sơ giảng viên chờ IT cấp tài khoản (UC-12 / API-031).");
            return created;
        });
    }

    public Map<String, Object> updateLecturer(AuthPrincipal actor, String maGVRaw, Map<String, Object> input) throws Exception {
        String maGV = requireTrimmed(maGVRaw, "maGV").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> oldGv = LecturerDao.getInstance().findLecturerById(conn, maGV);
            if (oldGv == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy giảng viên [" + maGV + "].");
            }
            String maKhoa = firstNonBlank(asStr(input.get("maKhoa")), asStr(oldGv.get("maKhoa"))).toUpperCase(Locale.ROOT);
            if (!StaffAccountDao.getInstance().facultyExistsAndActive(conn, maKhoa)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã Khoa [" + maKhoa + "] không tồn tại hoặc đã ngừng áp dụng.");
            }
            String hoTen = firstNonBlank(asStr(input.get("hoTen")), asStr(oldGv.get("hoTen")));
            String email = firstNonBlank(asStr(input.get("emailTruong")), asStr(input.get("email")), asStr(oldGv.get("emailTruong")))
                    .toLowerCase(Locale.ROOT);
            if (!ValidationUtil.isValidSchoolEmail(email)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Email trường phải đúng định dạng @stu.edu.vn (VAL-04).");
            }
            if (StaffAccountDao.getInstance().emailExists(conn, email, maGV)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Email trường [" + email + "] đã thuộc tài khoản khác.");
            }
            String hocVi = validateDegree(firstNonBlank(asStr(input.get("hocVi")), asStr(oldGv.get("hocVi"))));
            String boMon = input.containsKey("boMon") ? asStr(input.get("boMon")) : asStr(oldGv.get("boMon"));
            String dienThoai = (input.containsKey("dienThoai") || input.containsKey("soDienThoai"))
                    ? firstNonBlank(asStr(input.get("dienThoai")), asStr(input.get("soDienThoai")))
                    : asStr(oldGv.get("dienThoai"));
            String trangThaiGV = firstNonBlank(asStr(input.get("trangThaiGV")), asStr(oldGv.get("trangThaiGV")));
            if (!VALID_LECTURER_STATUSES.contains(trangThaiGV)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Trạng thái giảng viên chỉ chấp nhận 'Đang giảng dạy' hoặc 'Ngừng giảng dạy'.");
            }

            LecturerDao.getInstance().updateLecturer(conn, maGV, maKhoa, hoTen, email, hocVi, boMon, dienThoai, trangThaiGV);
            Map<String, Object> updated = LecturerDao.getInstance().findLecturerById(conn, maGV);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật thông tin Giảng viên", "GIANG_VIEN", maGV,
                    oldGv, updated, "Cập nhật hồ sơ giảng viên (UC-12 / API-031).");
            return updated;
        });
    }

    public Map<String, Object> toggleOrSetLecturerStatus(AuthPrincipal actor, String maGVRaw, String requestedStatus)
            throws Exception {
        String maGV = requireTrimmed(maGVRaw, "maGV").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> oldGv = LecturerDao.getInstance().findLecturerById(conn, maGV);
            if (oldGv == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy giảng viên [" + maGV + "].");
            }
            String cur = asStr(oldGv.get("trangThaiGV"));
            String next;
            if (requestedStatus != null && !requestedStatus.isBlank()) {
                next = requestedStatus.trim();
                if (!VALID_LECTURER_STATUSES.contains(next)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Trạng thái giảng viên chỉ chấp nhận 'Đang giảng dạy' hoặc 'Ngừng giảng dạy'.");
                }
            } else {
                next = "Đang giảng dạy".equals(cur) ? "Ngừng giảng dạy" : "Đang giảng dạy";
            }

            LecturerDao.getInstance().updateLecturerStatus(conn, maGV, next);
            Map<String, Object> updated = LecturerDao.getInstance().findLecturerById(conn, maGV);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật trạng thái giảng dạy GV", "GIANG_VIEN", maGV,
                    Map.of("trangThaiGV", cur), Map.of("trangThaiGV", next),
                    "Xóa mềm / kích hoạt lại giảng viên theo BR-03 & BR-22 (UC-12 / API-031).");
            return updated;
        });
    }

    /**
     * API-032: Import Excel .xlsx (<= 5MB, <= 1.000 rows) Upsert by MaGV + Partial Commit + BaoCaoDongLoi.xlsx.
     */
    public Map<String, Object> importLecturersExcel(AuthPrincipal actor, String fileName, byte[] xlsxBytes) throws Exception {
        FileStorageService.getInstance().validateBytes(fileName, xlsxBytes, FileStorageService.FileCategory.EXCEL_STAFF_LECTURERS);
        List<ExcelReportUtil.ExcelRowData> rows = ExcelReportUtil.readFirstSheetRows(
                xlsxBytes, FileStorageService.FileCategory.EXCEL_STAFF_LECTURERS.getMaxRows()
        );
        List<Map<String, Object>> normalized = new ArrayList<>();
        for (ExcelReportUtil.ExcelRowData r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("rowNumber", r.getExcelRowNumber());
            m.put("maGV", r.get(0));
            m.put("maKhoa", r.get(1));
            m.put("hoTen", r.get(2));
            m.put("emailTruong", r.get(3));
            m.put("hocVi", r.get(4));
            m.put("boMon", r.get(5));
            m.put("dienThoai", r.get(6));
            if (!r.get(7).isEmpty()) {
                m.put("trangThaiGV", r.get(7));
            }
            normalized.add(m);
        }
        return importLecturersRowsPartialCommit(actor, fileName, normalized);
    }

    public Map<String, Object> importLecturersRowsPartialCommit(AuthPrincipal actor, String fileName,
                                                                List<Map<String, Object>> rows) throws Exception {
        if (rows == null || rows.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tệp import giảng viên không có dòng dữ liệu nào.");
        }
        if (rows.size() > FileStorageService.FileCategory.EXCEL_STAFF_LECTURERS.getMaxRows()) {
            throw AppException.of(ErrorCodes.ERR_FILE_002,
                    "Tệp import giảng viên vượt quá giới hạn tối đa 1.000 dòng/lần nạp (VAL-11).");
        }

        int successCount = 0;
        int insertedCount = 0;
        int updatedCount = 0;
        List<ExcelReportUtil.ImportErrorRow> errorRows = new ArrayList<>();

        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> r = rows.get(i);
            int rowNum = r.get("rowNumber") instanceof Number ? ((Number) r.get("rowNumber")).intValue() : (i + 2);
            String maGV = asStr(r.get("maGV")).toUpperCase(Locale.ROOT);
            String maKhoa = asStr(r.get("maKhoa"));
            try {
                if (maGV.isEmpty()) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu mã giảng viên (MaGV).");
                }
                Map<String, Object> existing = LecturerDao.getInstance().findLecturerById(maGV);
                if (existing != null) {
                    updateLecturer(actor, maGV, r);
                    updatedCount++;
                } else {
                    createLecturer(actor, r);
                    insertedCount++;
                }
                successCount++;
            } catch (AppException ex) {
                errorRows.add(new ExcelReportUtil.ImportErrorRow(rowNum, maGV, maKhoa, ex.getCode(), ex.getMessage()));
            } catch (Exception ex) {
                errorRows.add(new ExcelReportUtil.ImportErrorRow(rowNum, maGV, maKhoa,
                        ErrorCodes.ERR_VAL_001.getCode(), "Lỗi đồng bộ giảng viên: " + ex.getMessage()));
            }
        }

        String errorReportGuid = null;
        String errorReportUrl = null;
        if (!errorRows.isEmpty()) {
            byte[] reportBytes = ExcelReportUtil.buildErrorReportXlsx("Import Giảng viên", errorRows);
            FileStorageService.StoredFile stored = FileStorageService.getInstance()
                    .storeGeneratedReport(reportBytes, "BaoCaoDongLoi.xlsx", actor.getMaTaiKhoan());
            errorReportGuid = stored.getGuidFileName();
            errorReportUrl = "/api/v1/files/" + errorReportGuid;
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("fileName", (fileName == null || fileName.isBlank()) ? "Import_GiangVien.xlsx" : fileName);
        res.put("totalRows", rows.size());
        res.put("successRows", successCount);
        res.put("insertedRows", insertedCount);
        res.put("updatedRows", updatedCount);
        res.put("errorRows", errorRows.size());
        res.put("skippedDuplicates", 0);
        res.put("errorReportFileGuid", errorReportGuid);
        res.put("errorReportFileUrl", errorReportUrl);
        res.put("errors", errorRows.stream().map(ExcelReportUtil.ImportErrorRow::toMap).collect(Collectors.toList()));
        return res;
    }

    /**
     * API-033: GET /api/v1/lecturers/me/profile (JWT-pinned MaGV anti-IDOR).
     */
    public Map<String, Object> getMyProfile(AuthPrincipal principal) throws Exception {
        String maGV = principal.getMaTaiKhoan();
        Map<String, Object> profile = LecturerDao.getInstance().findLecturerById(maGV);
        if (profile == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ giảng viên [" + maGV + "].");
        }
        profile.put("vaiTroHienTai", new ArrayList<>(principal.getRoles()));
        profile.put("stats", LecturerDao.getInstance().loadLecturerSelfStats(maGV));
        return profile;
    }

    private static String validateDegree(String raw) {
        if (raw == null || raw.isBlank() || !VALID_DEGREES.contains(raw.trim())) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Học vị giảng viên không hợp lệ (Cử nhân/Kỹ sư, Thạc sĩ, Tiến sĩ, Phó Giáo sư, Giáo sư).");
        }
        return raw.trim();
    }

    private static String requireTrimmed(String val, String fieldName) {
        if (val == null || val.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Trường bắt buộc [" + fieldName + "] không được để trống.");
        }
        return val.trim();
    }

    private static String asStr(Object obj) {
        return obj == null ? "" : String.valueOf(obj).trim();
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v.trim();
        }
        return "";
    }
}
