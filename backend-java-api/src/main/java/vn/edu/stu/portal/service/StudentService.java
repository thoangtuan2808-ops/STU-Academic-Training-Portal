package vn.edu.stu.portal.service;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ExcelReportUtil;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.ApprovalDao;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.StaffAccountDao;
import vn.edu.stu.portal.dao.StudentDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Business service for Module 2: Students, Advisor Class Tracking & Student Status Requests
 * (UC-08, UC-09, UC-10, UC-11 | API-023..030).
 */
public class StudentService {

    public static final Set<String> VALID_ACADEMIC_STATUSES = Set.of(
            "Đang học",
            "Cảnh báo học vụ",
            "Bảo lưu",
            "Thôi học",
            "Đủ điều kiện tốt nghiệp",
            "Đã tốt nghiệp"
    );

    private static volatile StudentService instance;

    public static StudentService getInstance() {
        if (instance == null) {
            synchronized (StudentService.class) {
                if (instance == null) {
                    instance = new StudentService();
                }
            }
        }
        return instance;
    }

    // ==================== Reusable VAL-17 & Freeze Guards (Unit-Testable) ====================

    /**
     * Enforces VAL-17 on student INSERT ONLY:
     * MaSV must match ^[A-Z]{2}[0-9]{8}$ AND LEFT(MaSV, 5) == KyHieuBacHe + MaSoKhoa + RIGHT(NienKhoa, 2).
     * Throws 422 ERR-VAL-002 on mismatch.
     */
    public static void validateStudentCodeOnInsert(String maSV, String maLopHC,
                                                   String kyHieuBacHe, String maSoKhoa, String nienKhoa) {
        if (maSV == null || maSV.isBlank()
                || !ValidationUtil.isValidMaSVFormat(maSV)
                || !ValidationUtil.matchesMaSVPrefix(maSV, kyHieuBacHe, maSoKhoa, nienKhoa)) {
            throw AppException.of(ErrorCodes.ERR_VAL_002,
                    "Mã sinh viên " + (maSV == null ? "" : maSV.trim().toUpperCase(Locale.ROOT))
                            + " không khớp quy ước Bậc/Hệ, Khoa và Niên khóa của lớp hành chính " + maLopHC + ".");
        }
    }

    /**
     * Enforces BR-21 permanent freeze on 'Đã tốt nghiệp' (409 ERR-GRAD-002) and blocks direct academic status edit.
     * Deliberately exempts VAL-17 when MaLopHC changes on UPDATE so students keep their original MaSV.
     */
    public static void validateStudentUpdateEligibility(String currentTrangThaiHocVu, String requestedTrangThaiHocVu) {
        if ("Đã tốt nghiệp".equals(currentTrangThaiHocVu)) {
            throw AppException.of(ErrorCodes.ERR_GRAD_002);
        }
        if (requestedTrangThaiHocVu != null && !requestedTrangThaiHocVu.isBlank()
                && !requestedTrangThaiHocVu.trim().equals(currentTrangThaiHocVu)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Không được sửa trực tiếp Trạng thái học vụ tại hồ sơ gốc. Vui lòng lập tờ trình qua UC-11 (API-029).");
        }
    }

    public static int calculateDynamicAge(LocalDate ngaySinh, LocalDate referenceDate) {
        if (ngaySinh == null || referenceDate == null) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Ngày sinh không hợp lệ.");
        }
        return referenceDate.getYear() - ngaySinh.getYear();
    }

    // ==================== API-023: GET / POST / PUT /api/v1/students ====================

    public Object listStudents(AuthPrincipal principal, String keyword, String trangThaiHocVu, String maLopHC,
                               String requestedMaKhoa, String pageParam, String pageSizeParam, String sortDirParam)
            throws Exception {
        String maKhoaScope = requestedMaKhoa;
        String maCvhtScope = null;

        boolean hasSchoolScope = principal.hasAnyPermission("SV_PROFILE_MANAGE", "AUDIT_VIEW", "GRAD_EVAL_RUN",
                "ACAD_EVAL_RUN", "ACAD_EVAL_TPDT_APPROVE", "ACAD_EVAL_BGH_DECIDE", "CTSV_DISCIPLINE_MANAGE",
                "FIN_VIETQR_RECONCILE");
        if (!hasSchoolScope) {
            if (principal.hasRole("ROLE_CVHT") && !principal.hasRole("ROLE_GIAOVUKHOA")) {
                maCvhtScope = principal.getMaTaiKhoan();
            } else if (principal.hasRole("ROLE_GIAOVUKHOA") && principal.getMaKhoa() != null) {
                maKhoaScope = principal.getMaKhoa();
            }
        }

        boolean wantPaged = (pageParam != null && !pageParam.isBlank()) || (pageSizeParam != null && !pageSizeParam.isBlank());
        if (wantPaged) {
            ValidationUtil.PageRequest pr = ValidationUtil.parsePagination(pageParam, pageSizeParam, keyword, sortDirParam);
            StudentDao.StudentPage page = StudentDao.getInstance().listStudents(
                    pr.getKeyword(), trangThaiHocVu, maLopHC, maKhoaScope, maCvhtScope,
                    pr.getOffset(), pr.getPageSize(), pr.getSortDir()
            );
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", page.getItems());
            out.put("page", pr.getPage());
            out.put("pageSize", pr.getPageSize());
            out.put("totalItems", page.getTotalItems());
            out.put("totalPages", (long) Math.ceil(page.getTotalItems() / (double) pr.getPageSize()));
            return out;
        }

        StudentDao.StudentPage page = StudentDao.getInstance().listStudents(
                keyword, trangThaiHocVu, maLopHC, maKhoaScope, maCvhtScope, null, null, sortDirParam
        );
        return page.getItems();
    }

    public Map<String, Object> getStudentDetail(AuthPrincipal principal, String maSVRaw) throws Exception {
        String maSV = requireTrimmed(maSVRaw, "maSV").toUpperCase(Locale.ROOT);
        Map<String, Object> student = StudentDao.getInstance().findStudentById(maSV);
        if (student == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy sinh viên [" + maSV + "].");
        }
        boolean hasSchoolScope = principal.hasAnyPermission("SV_PROFILE_MANAGE", "AUDIT_VIEW", "GRAD_EVAL_RUN",
                "ACAD_EVAL_RUN", "CTSV_DISCIPLINE_MANAGE", "FIN_VIETQR_RECONCILE");
        if (!hasSchoolScope) {
            if (principal.hasRole("ROLE_CVHT") && !principal.hasRole("ROLE_GIAOVUKHOA")) {
                String cvht = (String) student.get("maCVHT");
                if (cvht == null || !cvht.equalsIgnoreCase(principal.getMaTaiKhoan())) {
                    throw AppException.of(ErrorCodes.ERR_RBAC_003);
                }
            } else if (principal.hasRole("ROLE_GIAOVUKHOA")) {
                String khoa = (String) student.get("maKhoa");
                if (principal.getMaKhoa() == null || !principal.getMaKhoa().equalsIgnoreCase(khoa)) {
                    throw AppException.of(ErrorCodes.ERR_RBAC_003);
                }
            }
        }
        return student;
    }

    public Map<String, Object> createStudent(AuthPrincipal actor, Map<String, Object> input,
                                             String avatarFileName, byte[] avatarBytes) throws Exception {
        String maSV = requireTrimmed(asStr(input.get("maSV")), "maSV").toUpperCase(Locale.ROOT);
        String hoTen = requireTrimmed(asStr(input.get("hoTen")), "hoTen");
        if (hoTen.length() < 2 || hoTen.length() > 100) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Họ tên sinh viên phải từ 2 đến 100 ký tự.");
        }
        LocalDate ngaySinh = ValidationUtil.parseIsoDateOrThrow(asStr(input.get("ngaySinh")), "ngaySinh");
        int age = calculateDynamicAge(ngaySinh, TimeUtil.today());
        if (age < 16 || age > 80) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Ngày sinh không hợp lệ (độ tuổi sinh viên phải >= 16).");
        }

        String soCCCD = requireTrimmed(asStr(input.get("soCCCD")), "soCCCD");
        if (!ValidationUtil.isValidCccd(soCCCD)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Số CCCD phải gồm đúng 12 chữ số (VAL-04).");
        }
        String email = requireTrimmed(firstNonBlank(asStr(input.get("emailTruong")), asStr(input.get("email"))), "emailTruong")
                .toLowerCase(Locale.ROOT);
        if (!ValidationUtil.isValidSchoolEmail(email)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Email trường phải đúng định dạng @stu.edu.vn (VAL-04).");
        }
        String maLopHC = requireTrimmed(asStr(input.get("maLopHC")), "maLopHC").toUpperCase(Locale.ROOT);
        String explicitMaCTK = asStr(input.get("maCTK"));
        String gioiTinh = asStr(input.get("gioiTinh"));
        String dienThoai = firstNonBlank(asStr(input.get("dienThoai")), asStr(input.get("soDienThoai")));
        String noiSinh = asStr(input.get("noiSinh"));
        String danToc = asStr(input.get("danToc"));
        String tonGiao = asStr(input.get("tonGiao"));
        String quocTich = asStr(input.get("quocTich"));
        String diaChiThuongTru = asStr(input.get("diaChiThuongTru"));
        String diaChiTamTru = asStr(input.get("diaChiTamTru"));

        String anhTheGuid = null;
        if (avatarBytes != null && avatarBytes.length > 0) {
            FileStorageService.StoredFile stored = FileStorageService.getInstance()
                    .store(avatarFileName, avatarBytes, FileStorageService.FileCategory.STUDENT_AVATAR);
            anhTheGuid = stored.getGuidFileName();
        }
        final String finalAnhTheGuid = anhTheGuid;

        return DataSourceProvider.inTransaction(conn -> {
            StudentDao.AdminClassContext clsCtx = StudentDao.getInstance().findClassContext(conn, maLopHC);
            if (clsCtx == null) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã lớp hành chính [" + maLopHC + "] không tồn tại.");
            }

            // Mandatory VAL-17 cross-table check ON INSERT ONLY
            validateStudentCodeOnInsert(maSV, maLopHC, clsCtx.kyHieuBacHe, clsCtx.maSoKhoa, clsCtx.nienKhoa);

            if (StaffAccountDao.getInstance().accountExists(conn, maSV)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã sinh viên [" + maSV + "] đã tồn tại trong hệ thống.");
            }
            if (StudentDao.getInstance().cccdExists(conn, soCCCD, null)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Số CCCD [" + soCCCD + "] đã tồn tại trên hồ sơ khác.");
            }
            if (StaffAccountDao.getInstance().emailExists(conn, email, null)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Email trường [" + email + "] đã được sử dụng.");
            }

            String maCTK;
            if (!explicitMaCTK.isEmpty()) {
                maCTK = explicitMaCTK.toUpperCase(Locale.ROOT);
                if (!StudentDao.getInstance().curriculumExists(conn, maCTK)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã Chương trình khung [" + maCTK + "] không tồn tại.");
                }
            } else {
                maCTK = StudentDao.getInstance().findDefaultCurriculumForCohort(conn, clsCtx.maNganh, clsCtx.nienKhoa);
                if (maCTK == null) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Chưa thiết lập phiên bản Chương trình khung cho ngành [" + clsCtx.maNganh
                                    + "] khóa [" + clsCtx.nienKhoa + "].");
                }
            }

            StudentDao.getInstance().insertStudentWithPendingAccount(
                    conn, maSV, maLopHC, maCTK, hoTen, ngaySinh, gioiTinh, soCCCD, email,
                    dienThoai, noiSinh, danToc, tonGiao, quocTich, diaChiThuongTru, diaChiTamTru, finalAnhTheGuid
            );
            Map<String, Object> created = StudentDao.getInstance().findStudentById(conn, maSV);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Thêm mới hồ sơ gốc Sinh viên", "SINH_VIEN", maSV,
                    null, created, "Tạo hồ sơ gốc SV thỏa VAL-17, chờ IT cấp tài khoản (UC-08 / API-023).");
            return created;
        });
    }

    /**
     * API-023 (PUT): Updates Student profile.
     * - Blocks editing 'Đã tốt nghiệp' students -> 409 ERR-GRAD-002.
     * - Explicitly EXEMPTS VAL-17 when changing MaLopHC (keeps original MaSV on Bảo lưu / major transfer).
     */
    public Map<String, Object> updateStudent(AuthPrincipal actor, String maSVRaw, Map<String, Object> input,
                                             String avatarFileName, byte[] avatarBytes) throws Exception {
        String maSV = requireTrimmed(maSVRaw, "maSV").toUpperCase(Locale.ROOT);

        String newAnhTheGuid = null;
        if (avatarBytes != null && avatarBytes.length > 0) {
            FileStorageService.StoredFile stored = FileStorageService.getInstance()
                    .store(avatarFileName, avatarBytes, FileStorageService.FileCategory.STUDENT_AVATAR);
            newAnhTheGuid = stored.getGuidFileName();
        }
        final String uploadedAvatarGuid = newAnhTheGuid;

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> oldSv = StudentDao.getInstance().findStudentById(conn, maSV);
            if (oldSv == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ sinh viên [" + maSV + "].");
            }

            // Block frozen graduated profile (409 ERR-GRAD-002) and direct academic status changes
            validateStudentUpdateEligibility(
                    asStr(oldSv.get("trangThaiHocVu")),
                    asStr(input.get("trangThaiHocVu"))
            );

            String hoTen = firstNonBlank(asStr(input.get("hoTen")), asStr(oldSv.get("hoTen")));
            if (hoTen.length() < 2 || hoTen.length() > 100) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Họ tên sinh viên phải từ 2 đến 100 ký tự.");
            }
            String ngaySinhRaw = firstNonBlank(asStr(input.get("ngaySinh")), asStr(oldSv.get("ngaySinh")));
            LocalDate ngaySinh = ValidationUtil.parseIsoDateOrThrow(ngaySinhRaw, "ngaySinh");
            int age = calculateDynamicAge(ngaySinh, TimeUtil.today());
            if (age < 16 || age > 80) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Ngày sinh không hợp lệ (độ tuổi sinh viên phải >= 16).");
            }

            String maLopHC = firstNonBlank(asStr(input.get("maLopHC")), asStr(oldSv.get("maLopHC"))).toUpperCase(Locale.ROOT);
            // Verify new MaLopHC exists, while EXEMPTING VAL-17 prefix check on UPDATE!
            if (StudentDao.getInstance().findClassContext(conn, maLopHC) == null) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã lớp hành chính [" + maLopHC + "] không tồn tại.");
            }

            String soCCCD = firstNonBlank(asStr(input.get("soCCCD")), asStr(oldSv.get("soCCCD")));
            if (!ValidationUtil.isValidCccd(soCCCD)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Số CCCD phải gồm đúng 12 chữ số (VAL-04).");
            }
            if (StudentDao.getInstance().cccdExists(conn, soCCCD, maSV)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Số CCCD [" + soCCCD + "] đã tồn tại trên sinh viên khác.");
            }

            String email = firstNonBlank(asStr(input.get("emailTruong")), asStr(input.get("email")), asStr(oldSv.get("emailTruong")))
                    .toLowerCase(Locale.ROOT);
            if (!ValidationUtil.isValidSchoolEmail(email)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Email trường phải đúng định dạng @stu.edu.vn (VAL-04).");
            }
            if (StaffAccountDao.getInstance().emailExists(conn, email, maSV)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Email trường [" + email + "] đã thuộc về tài khoản khác.");
            }

            String gioiTinh = input.containsKey("gioiTinh") ? asStr(input.get("gioiTinh")) : asStr(oldSv.get("gioiTinh"));
            String dienThoai = (input.containsKey("dienThoai") || input.containsKey("soDienThoai"))
                    ? firstNonBlank(asStr(input.get("dienThoai")), asStr(input.get("soDienThoai")))
                    : asStr(oldSv.get("dienThoai"));
            String noiSinh = input.containsKey("noiSinh") ? asStr(input.get("noiSinh")) : asStr(oldSv.get("noiSinh"));
            String danToc = input.containsKey("danToc") ? asStr(input.get("danToc")) : asStr(oldSv.get("danToc"));
            String tonGiao = input.containsKey("tonGiao") ? asStr(input.get("tonGiao")) : asStr(oldSv.get("tonGiao"));
            String quocTich = input.containsKey("quocTich") ? asStr(input.get("quocTich")) : asStr(oldSv.get("quocTich"));
            String diaChiThuongTru = input.containsKey("diaChiThuongTru") ? asStr(input.get("diaChiThuongTru")) : asStr(oldSv.get("diaChiThuongTru"));
            String diaChiTamTru = input.containsKey("diaChiTamTru") ? asStr(input.get("diaChiTamTru")) : asStr(oldSv.get("diaChiTamTru"));
            String finalAvatar = uploadedAvatarGuid != null ? uploadedAvatarGuid : (String) oldSv.get("anhTheGuid");

            StudentDao.getInstance().updateStudent(
                    conn, maSV, maLopHC, hoTen, ngaySinh, gioiTinh, soCCCD, email,
                    dienThoai, noiSinh, danToc, tonGiao, quocTich, diaChiThuongTru, diaChiTamTru, finalAvatar
            );
            Map<String, Object> updated = StudentDao.getInstance().findStudentById(conn, maSV);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật hồ sơ gốc Sinh viên", "SINH_VIEN", maSV,
                    oldSv, updated, "Cập nhật hồ sơ SV (miễn trừ VAL-17 khi đổi MaLopHC – UC-08 / API-023).");
            return updated;
        });
    }

    // ==================== API-024: POST /api/v1/students/import (Partial Commit) ====================

    public Map<String, Object> importStudentsExcel(AuthPrincipal actor, String fileName, byte[] xlsxBytes) throws Exception {
        FileStorageService.getInstance().validateBytes(fileName, xlsxBytes, FileStorageService.FileCategory.EXCEL_STUDENTS);
        List<ExcelReportUtil.ExcelRowData> rows = ExcelReportUtil.readFirstSheetRows(
                xlsxBytes, FileStorageService.FileCategory.EXCEL_STUDENTS.getMaxRows()
        );
        List<Map<String, Object>> normalized = new ArrayList<>();
        for (ExcelReportUtil.ExcelRowData r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("rowNumber", r.getExcelRowNumber());
            m.put("maSV", r.get(0));
            m.put("hoTen", r.get(1));
            m.put("ngaySinh", r.get(2));
            m.put("gioiTinh", r.get(3));
            m.put("soCCCD", r.get(4));
            m.put("emailTruong", r.get(5));
            m.put("maLopHC", r.get(6));
            m.put("dienThoai", r.get(7));
            m.put("noiSinh", r.get(8));
            m.put("danToc", r.get(9));
            m.put("tonGiao", r.get(10));
            m.put("quocTich", r.get(11));
            m.put("diaChiThuongTru", r.get(12));
            m.put("diaChiTamTru", r.get(13));
            normalized.add(m);
        }
        return importStudentsRowsPartialCommit(actor, fileName, normalized);
    }

    public Map<String, Object> importStudentsRowsPartialCommit(AuthPrincipal actor, String fileName,
                                                               List<Map<String, Object>> rows) throws Exception {
        if (rows == null || rows.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tệp import tân sinh viên không có dòng dữ liệu nào.");
        }
        if (rows.size() > FileStorageService.FileCategory.EXCEL_STUDENTS.getMaxRows()) {
            throw AppException.of(ErrorCodes.ERR_FILE_002,
                    "Tệp import sinh viên vượt quá giới hạn tối đa 5.000 dòng/lần nạp (VAL-11).");
        }

        int successCount = 0;
        List<ExcelReportUtil.ImportErrorRow> errorRows = new ArrayList<>();

        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> r = rows.get(i);
            int rowNum = r.get("rowNumber") instanceof Number ? ((Number) r.get("rowNumber")).intValue() : (i + 2);
            String maSV = asStr(r.get("maSV"));
            String maLopHC = asStr(r.get("maLopHC"));
            try {
                createStudent(actor, r, null, null);
                successCount++;
            } catch (AppException ex) {
                errorRows.add(new ExcelReportUtil.ImportErrorRow(rowNum, maSV, maLopHC, ex.getCode(), ex.getMessage()));
            } catch (Exception ex) {
                errorRows.add(new ExcelReportUtil.ImportErrorRow(rowNum, maSV, maLopHC,
                        ErrorCodes.ERR_VAL_001.getCode(), "Lỗi nạp dòng dữ liệu: " + ex.getMessage()));
            }
        }

        String errorReportGuid = null;
        String errorReportUrl = null;
        if (!errorRows.isEmpty()) {
            byte[] reportBytes = ExcelReportUtil.buildErrorReportXlsx("Import Tân Sinh viên", errorRows);
            FileStorageService.StoredFile stored = FileStorageService.getInstance()
                    .storeGeneratedReport(reportBytes, "BaoCaoDongLoi.xlsx", actor.getMaTaiKhoan());
            errorReportGuid = stored.getGuidFileName();
            errorReportUrl = "/api/v1/files/" + errorReportGuid;
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("fileName", (fileName == null || fileName.isBlank()) ? "Import_TanSinhVien.xlsx" : fileName);
        res.put("totalRows", rows.size());
        res.put("successRows", successCount);
        res.put("errorRows", errorRows.size());
        res.put("skippedDuplicates", 0);
        res.put("errorReportFileGuid", errorReportGuid);
        res.put("errorReportFileUrl", errorReportUrl);
        res.put("errors", errorRows.stream().map(ExcelReportUtil.ImportErrorRow::toMap).collect(Collectors.toList()));
        return res;
    }

    // ==================== API-025: GET /api/v1/students/import-template ====================

    public byte[] buildStudentImportTemplateXlsx() {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("MauImportTanSV");
            CellStyle headerStyle = wb.createCellStyle();
            Font font = wb.createFont();
            font.setBold(true);
            headerStyle.setFont(font);

            String[] headers = {
                    "MaSV*", "HoTen*", "NgaySinh* (YYYY-MM-DD)", "GioiTinh", "SoCCCD* (12 số)",
                    "EmailTruong* (@stu.edu.vn)", "MaLopHC*", "DienThoai", "NoiSinh",
                    "DanToc", "TonGiao", "QuocTich", "DiaChiThuongTru", "DiaChiTamTru"
            };
            Row hRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell c = hRow.createCell(i);
                c.setCellValue(headers[i]);
                c.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, 5400);
            }

            Row sample = sheet.createRow(1);
            String[] values = {
                    "DH52600101", "Nguyễn Văn An", "2008-05-15", "Nam", "079208001234",
                    "dh52600101@stu.edu.vn", "D26_TH01", "0901234567", "TP. Hồ Chí Minh",
                    "Kinh", "Không", "Việt Nam", "180 Cao Lỗ, P.4, Q.8, TP.HCM", "180 Cao Lỗ, P.4, Q.8, TP.HCM"
            };
            for (int i = 0; i < values.length; i++) {
                sample.createCell(i).setCellValue(values[i]);
            }

            wb.write(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new AppException(500, "ERR-SYS-500", "Không thể tạo tệp biểu mẫu Excel import tân sinh viên.");
        }
    }

    // ==================== API-026: GET /api/v1/students/me/profile ====================

    public Map<String, Object> getMyProfile(AuthPrincipal principal) throws Exception {
        // Anti-IDOR: strictly use MaSV from authenticated JWT claim
        String maSV = principal.getMaTaiKhoan();
        Map<String, Object> profile = StudentDao.getInstance().findStudentById(maSV);
        if (profile == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ sinh viên [" + maSV + "].");
        }
        profile.put("readOnly", true);
        return profile;
    }

    // ==================== API-027 & API-028: Advisor Class Tracking ====================

    public List<Map<String, Object>> listMyAdvisorClasses(AuthPrincipal principal) throws Exception {
        return StudentDao.getInstance().listAdvisorClasses(principal.getMaTaiKhoan());
    }

    public Map<String, Object> listAdvisorClassStudents(AuthPrincipal principal, String maLopHCRaw,
                                                        String trangThaiHocVu, String keyword, String maHocKy) throws Exception {
        String maLopHC = requireTrimmed(maLopHCRaw, "maLopHC").toUpperCase(Locale.ROOT);
        Map<String, Object> header = StudentDao.getInstance().findAdminClassHeader(maLopHC);
        if (header == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy lớp hành chính [" + maLopHC + "].");
        }
        String maCVHT = (String) header.get("maCVHT");
        if (maCVHT == null || !maCVHT.equalsIgnoreCase(principal.getMaTaiKhoan())) {
            throw AppException.of(ErrorCodes.ERR_RBAC_003,
                    "Bạn không có quyền tra cứu sinh viên lớp [" + maLopHC + "] không do mình làm Cố vấn học tập.");
        }

        List<Map<String, Object>> students = StudentDao.getInstance()
                .listAdvisorClassStudents(maLopHC, trangThaiHocVu, keyword, maHocKy);
        Map<String, Object> res = new LinkedHashMap<>(header);
        res.put("totalStudents", students.size());
        res.put("students", students);
        return res;
    }

    // ==================== API-029 & API-030: Student Status Proposals ====================

    public Map<String, Object> createStudentStatusRequest(AuthPrincipal actor, String maSVRaw, String trangThaiMoiRaw,
                                                          String soQuyetDinhRaw, String lyDoRaw,
                                                          String evidenceFileName, byte[] evidenceBytes,
                                                          String fallbackFileRef) throws Exception {
        String maSV = requireTrimmed(maSVRaw, "maSV").toUpperCase(Locale.ROOT);
        String trangThaiMoi = requireTrimmed(trangThaiMoiRaw, "trangThaiMoi");
        if (!VALID_ACADEMIC_STATUSES.contains(trangThaiMoi)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Trạng thái học vụ mới không hợp lệ. Phải thuộc 6 trạng thái chuẩn.");
        }
        String soQuyetDinh = requireTrimmed(soQuyetDinhRaw, "soQuyetDinh");
        if (soQuyetDinh.length() > 50) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Số quyết định tối đa 50 ký tự.");
        }
        String lyDo = requireTrimmed(lyDoRaw, "lyDo");
        if (lyDo.length() < 10 || lyDo.length() > 500) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Lý do thay đổi trạng thái học vụ phải từ 10 đến 500 ký tự.");
        }

        String fileRef = (fallbackFileRef != null && !fallbackFileRef.isBlank()) ? fallbackFileRef.trim() : null;
        if (evidenceBytes != null && evidenceBytes.length > 0) {
            FileStorageService.StoredFile stored = FileStorageService.getInstance()
                    .store(evidenceFileName, evidenceBytes, FileStorageService.FileCategory.EXAM_EVIDENCE);
            fileRef = stored.getGuidFileName();
        }
        final String finalFileRef = fileRef;

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
            if (sv == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy sinh viên [" + maSV + "].");
            }
            String currentStatus = asStr(sv.get("trangThaiHocVu"));
            if ("Đã tốt nghiệp".equals(currentStatus)) {
                throw AppException.of(ErrorCodes.ERR_GRAD_002);
            }
            if (currentStatus.equals(trangThaiMoi)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Trạng thái học vụ đề xuất phải khác trạng thái hiện tại [" + currentStatus + "].");
            }

            String tieuDe = "Đề nghị sửa tay trạng thái học vụ SV " + maSV + " (" + currentStatus + " -> " + trangThaiMoi + ")";
            int maToTrinh = ApprovalDao.getInstance().insertProposal(
                    conn, actor.getMaTaiKhoan(), "DOI_TRANG_THAI_SV", maSV, tieuDe,
                    currentStatus, trangThaiMoi, lyDo, finalFileRef, soQuyetDinh, "Chờ Trưởng P.ĐT duyệt"
            );
            Map<String, Object> created = ApprovalDao.getInstance().findById(conn, maToTrinh);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Lập tờ trình sửa tay trạng thái học vụ SV", "TO_TRINH_PHE_DUYET", String.valueOf(maToTrinh),
                    Map.of("maSV", maSV, "trangThaiCu", currentStatus),
                    Map.of("maSV", maSV, "trangThaiDeXuat", trangThaiMoi, "soQuyetDinh", soQuyetDinh),
                    lyDo);
            return created;
        });
    }

    public Object listApprovals(String typeFilter, String stageFilter, String keyword,
                                String pageParam, String pageSizeParam, String sortDirParam) throws Exception {
        boolean wantPaged = (pageParam != null && !pageParam.isBlank()) || (pageSizeParam != null && !pageSizeParam.isBlank());
        if (wantPaged) {
            ValidationUtil.PageRequest pr = ValidationUtil.parsePagination(pageParam, pageSizeParam, keyword, sortDirParam);
            ApprovalDao.ApprovalPage page = ApprovalDao.getInstance().listProposals(
                    typeFilter, stageFilter, pr.getKeyword(), pr.getOffset(), pr.getPageSize(), pr.getSortDir()
            );
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", page.getItems());
            out.put("page", pr.getPage());
            out.put("pageSize", pr.getPageSize());
            out.put("totalItems", page.getTotalItems());
            out.put("totalPages", (long) Math.ceil(page.getTotalItems() / (double) pr.getPageSize()));
            return out;
        }
        ApprovalDao.ApprovalPage page = ApprovalDao.getInstance().listProposals(
                typeFilter, stageFilter, keyword, null, null, sortDirParam
        );
        return page.getItems();
    }

    public Map<String, Object> getApprovalById(int maToTrinh) throws Exception {
        Map<String, Object> rec = ApprovalDao.getInstance().findById(maToTrinh);
        if (rec == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy tờ trình phê duyệt #" + maToTrinh + ".");
        }
        return rec;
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
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return "";
    }
}
