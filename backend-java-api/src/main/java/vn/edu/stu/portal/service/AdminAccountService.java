package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ExcelReportUtil;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.AppConfig;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.RbacDao;
import vn.edu.stu.portal.dao.StaffAccountDao;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.security.PasswordUtil;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Business service for UC-03 (API-007 through API-010) and SystemAdmin overview.
 */
public class AdminAccountService {

    /** The 7 permitted staff roles per UC-03 Field Validation table. */
    private static final Set<String> ALLOWED_STAFF_ROLES = Set.of(
            "ROLE_GIAOVUKHOA",
            "ROLE_DAOTAO_CV",
            "ROLE_DAOTAO_TRUONG",
            "ROLE_KETOAN",
            "ROLE_CTSV",
            "ROLE_BANGIAMHIEU",
            "ROLE_ADMIN_IT"
    );

    private static volatile AdminAccountService instance;

    public static AdminAccountService getInstance() {
        if (instance == null) {
            synchronized (AdminAccountService.class) {
                if (instance == null) {
                    instance = new AdminAccountService();
                }
            }
        }
        return instance;
    }

    /**
     * API-007 (GET): Lists paginated staff profiles.
     */
    public Map<String, Object> listStaff(ValidationUtil.PageRequest pageReq, String trangThaiCongTac) throws Exception {
        StaffAccountDao.StaffPage page = StaffAccountDao.getInstance().listStaff(
                pageReq.getKeyword(), trangThaiCongTac, pageReq.getOffset(), pageReq.getPageSize(), pageReq.getSortDir()
        );
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", page.getItems());
        out.put("page", pageReq.getPage());
        out.put("pageSize", pageReq.getPageSize());
        out.put("totalItems", page.getTotalItems());
        out.put("totalPages", (long) Math.ceil(page.getTotalItems() / (double) pageReq.getPageSize()));
        return out;
    }

    /**
     * API-007 (POST): Creates TAI_KHOAN (CoDoiMK=0) + CAN_BO_NHAN_VIEN + TAI_KHOAN_VAI_TRO + AUDIT_LOG.
     */
    public Map<String, Object> createStaff(AuthPrincipal actor, String maCBNVRaw, String hoTenRaw,
                                           String emailRaw, String phongBanRaw, String chucDanhRaw,
                                           String maRoleRaw, String maKhoaRaw) throws Exception {
        String maCBNV = requireTrimmed(maCBNVRaw, "maCBNV").toUpperCase(Locale.ROOT);
        if (!ValidationUtil.isValidUsername(maCBNV)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã CBNV không hợp lệ (2–20 ký tự chữ/số/gạch dưới).");
        }
        String hoTen = requireTrimmed(hoTenRaw, "hoTen");
        if (hoTen.length() < 2 || hoTen.length() > 100) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Họ tên CBNV phải từ 2 đến 100 ký tự.");
        }
        String email = requireTrimmed(emailRaw, "emailTruong").toLowerCase(Locale.ROOT);
        if (!ValidationUtil.isValidSchoolEmail(email)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Email trường phải đúng định dạng @stu.edu.vn (VAL-04).");
        }
        String phongBan = requireTrimmed(phongBanRaw, "phongBan");
        String chucDanh = chucDanhRaw == null ? "" : chucDanhRaw.trim();
        String maRole = requireTrimmed(maRoleRaw, "maRole").toUpperCase(Locale.ROOT);
        if (!ALLOWED_STAFF_ROLES.contains(maRole)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Vai trò CBNV chỉ được chọn trong 7 nhóm nhân viên (GVK, CV.ĐT, TP.ĐT, KT, CTSV, BGH, IT).");
        }

        String maKhoa = null;
        if ("ROLE_GIAOVUKHOA".equals(maRole)) {
            if (maKhoaRaw == null || maKhoaRaw.isBlank()) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Bắt buộc chọn Khoa quản lý (maKhoa) đối với vai trò Giáo vụ Khoa (BR-04).");
            }
            maKhoa = maKhoaRaw.trim().toUpperCase(Locale.ROOT);
        }

        final String finalMaKhoa = maKhoa;
        String defaultHash = PasswordUtil.hash(AppConfig.getInstance().getDefaultPassword());

        return DataSourceProvider.inTransaction(conn -> {
            if (StaffAccountDao.getInstance().accountExists(conn, maCBNV)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã CBNV [" + maCBNV + "] đã tồn tại.");
            }
            if (StaffAccountDao.getInstance().emailExists(conn, email, null)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Email trường [" + email + "] đã được sử dụng.");
            }
            if (!StaffAccountDao.getInstance().roleExistsAndActive(conn, maRole)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Vai trò [" + maRole + "] chưa được kích hoạt trong VAI_TRO.");
            }
            if (finalMaKhoa != null && !StaffAccountDao.getInstance().facultyExistsAndActive(conn, finalMaKhoa)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã Khoa [" + finalMaKhoa + "] không tồn tại hoặc đã ngừng áp dụng.");
            }

            StaffAccountDao.getInstance().insertStaff(conn, maCBNV, defaultHash, hoTen, email, phongBan, chucDanh, maRole, finalMaKhoa);
            Map<String, Object> created = StaffAccountDao.getInstance().findStaffById(conn, maCBNV);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Tạo tài khoản CBNV mới", "CAN_BO_NHAN_VIEN", maCBNV,
                    null, created, "IT tạo hồ sơ CBNV và cấp tài khoản mặc định CoDoiMK=0 (UC-03 / API-007).");
            return created;
        });
    }

    /**
     * API-007 (PUT): Updates CBNV profile & optional school email change (strictly audited).
     */
    public Map<String, Object> updateStaff(AuthPrincipal actor, String maCBNVRaw, String hoTenRaw,
                                           String emailRaw, String phongBanRaw, String chucDanhRaw,
                                           String maKhoaRaw, String lyDo) throws Exception {
        String maCBNV = requireTrimmed(maCBNVRaw, "maCBNV").toUpperCase(Locale.ROOT);

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> oldStaff = StaffAccountDao.getInstance().findStaffById(conn, maCBNV);
            if (oldStaff == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy cán bộ nhân viên [" + maCBNV + "].");
            }
            String hoTen = (hoTenRaw == null || hoTenRaw.isBlank()) ? String.valueOf(oldStaff.get("hoTen")) : hoTenRaw.trim();
            String email = (emailRaw == null || emailRaw.isBlank()) ? String.valueOf(oldStaff.get("emailTruong")) : emailRaw.trim().toLowerCase(Locale.ROOT);
            String phongBan = (phongBanRaw == null || phongBanRaw.isBlank()) ? String.valueOf(oldStaff.get("phongBan")) : phongBanRaw.trim();
            String chucDanh = chucDanhRaw != null ? chucDanhRaw.trim() : String.valueOf(oldStaff.get("chucDanh"));
            String maKhoa = maKhoaRaw != null ? (maKhoaRaw.isBlank() ? null : maKhoaRaw.trim().toUpperCase(Locale.ROOT))
                    : (String) oldStaff.get("maKhoa");

            if (!ValidationUtil.isValidSchoolEmail(email)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Email trường phải đúng định dạng @stu.edu.vn (VAL-04).");
            }
            if (StaffAccountDao.getInstance().emailExists(conn, email, maCBNV)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Email trường [" + email + "] đã tồn tại trên tài khoản khác.");
            }
            if (maKhoa != null && !StaffAccountDao.getInstance().facultyExistsAndActive(conn, maKhoa)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã Khoa [" + maKhoa + "] không tồn tại hoặc đã ngừng áp dụng.");
            }

            StaffAccountDao.getInstance().updateStaff(conn, maCBNV, hoTen, email, phongBan, chucDanh, maKhoa);
            Map<String, Object> updated = StaffAccountDao.getInstance().findStaffById(conn, maCBNV);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật thông tin CBNV", "CAN_BO_NHAN_VIEN", maCBNV,
                    oldStaff, updated,
                    (lyDo == null || lyDo.isBlank()) ? "Cập nhật hồ sơ CBNV / Email trường (UC-03 / API-007)." : lyDo.trim());
            return updated;
        });
    }

    /**
     * API-008: POST /api/v1/admin/staff/import (Apache POI Partial Commit + BaoCaoDongLoi.xlsx).
     */
    public Map<String, Object> importStaffExcel(AuthPrincipal actor, String fileName, byte[] xlsxBytes) throws Exception {
        FileStorageService.getInstance().validateBytes(fileName, xlsxBytes, FileStorageService.FileCategory.EXCEL_STAFF_LECTURERS);
        List<ExcelReportUtil.ExcelRowData> rows = ExcelReportUtil.readFirstSheetRows(
                xlsxBytes, FileStorageService.FileCategory.EXCEL_STAFF_LECTURERS.getMaxRows()
        );

        List<Map<String, Object>> normalizedRows = new ArrayList<>();
        for (ExcelReportUtil.ExcelRowData row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("rowNumber", row.getExcelRowNumber());
            item.put("maCBNV", row.get(0));
            item.put("hoTen", row.get(1));
            item.put("emailTruong", row.get(2));
            item.put("phongBan", row.get(3));
            item.put("chucDanh", row.get(4));
            item.put("maRole", row.get(5));
            item.put("maKhoa", row.get(6));
            normalizedRows.add(item);
        }
        return importStaffRowsPartialCommit(actor, fileName, normalizedRows);
    }

    /**
     * Executes row-by-row Partial Commit for staff import (supports both multipart Excel and JSON fallback).
     */
    public Map<String, Object> importStaffRowsPartialCommit(AuthPrincipal actor, String fileName,
                                                            List<Map<String, Object>> rows) throws Exception {
        if (rows == null || rows.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tệp import không có dòng dữ liệu nào.");
        }
        if (rows.size() > FileStorageService.FileCategory.EXCEL_STAFF_LECTURERS.getMaxRows()) {
            throw AppException.of(ErrorCodes.ERR_FILE_002, "Danh sách import CBNV vượt quá giới hạn tối đa 1.000 dòng/lần nạp.");
        }
        

        int successCount = 0;
        int tontai=0;
        List<String> tontaiCode= new ArrayList<String>();
        List<ExcelReportUtil.ImportErrorRow> errorRows = new ArrayList<>();

        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> r = rows.get(i);
            int rowNum = r.get("rowNumber") instanceof Number ? ((Number) r.get("rowNumber")).intValue() : (i + 2);
            String maCBNV = asStr(r.get("maCBNV"));
            String hoTen = asStr(r.get("hoTen"));
            String email = asStr(r.get("emailTruong"));
            String phongBan = asStr(r.get("phongBan"));
            String chucDanh = asStr(r.get("chucDanh"));
            String maRole = asStr(r.get("maRole"));
            if ((maRole == null || maRole.isBlank()) && r.get("roles") instanceof List<?>) {
                List<?> rl = (List<?>) r.get("roles");
                if (!rl.isEmpty()) {
                    maRole = asStr(rl.get(0));
                }
            }
            String maKhoa = asStr(r.get("maKhoa"));
            
            try {
                createStaff(actor, maCBNV, hoTen, email, phongBan, chucDanh, maRole, maKhoa);
                successCount++;
            } catch (AppException ex) {
            	if(ErrorCodes.ERR_DATA_001.getCode().equals(ex.getCode())) {
            		tontai++;
            		 if (!maCBNV.isEmpty()) {
                         tontaiCode.add(maCBNV.toUpperCase(Locale.ROOT));
                     }
            	}
            	 errorRows.add(new ExcelReportUtil.ImportErrorRow(rowNum, maCBNV, phongBan, ex.getCode(), ex.getMessage()));
            } catch (Exception ex) {
                errorRows.add(new ExcelReportUtil.ImportErrorRow(rowNum, maCBNV, phongBan,
                        ErrorCodes.ERR_VAL_001.getCode(), "Lỗi dữ liệu dòng: " + ex.getMessage()));
            }
        }

        String errorReportGuid = null;
        String errorReportUrl = null;
        if (!errorRows.isEmpty()) {
            byte[] reportBytes = ExcelReportUtil.buildErrorReportXlsx("Import CBNV", errorRows);
            FileStorageService.StoredFile stored = FileStorageService.getInstance()
                    .storeGeneratedReport(reportBytes, "BaoCaoDongLoi.xlsx", actor.getMaTaiKhoan());
            errorReportGuid = stored.getGuidFileName();
            errorReportUrl = "/api/v1/files/" + errorReportGuid;
        }
        int otherErrors = errorRows.size() - tontai;
        String summaryMessage = "Import CBNV: thêm mới " + successCount + "/" + rows.size() + " dòng"
                + (tontai > 0
                ? (" — Đã có CBNV (" + tontai + " mã: " + String.join(", ", tontaiCode) + ")")
                : "")
                + (errorRows.isEmpty() ? "." : (", lỗi " + errorRows.size() + " dòng."));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fileName", fileName == null ? "Import_CBNV.xlsx" : fileName);
        result.put("totalRows", rows.size());
        result.put("successRows", successCount);
        result.put("errorRows", errorRows.size());
        result.put("skippedDuplicates", 0);
        result.put("errorReportFileGuid", errorReportGuid);
        result.put("errorReportFileUrl", errorReportUrl);
        result.put("errors", errorRows.stream().map(ExcelReportUtil.ImportErrorRow::toMap).collect(Collectors.toList()));
        return result;
    }

    /**
     * API-009a: POST /api/v1/admin/accounts/provision-requests (P.ĐT creates YEU_CAU_CAP_TK for IT).
     */
    public Map<String, Object> createProvisionRequest(AuthPrincipal actor, String doiTuong, String ghiChu) throws Exception {
        return DataSourceProvider.inTransaction(conn -> {
            List<StaffAccountDao.PendingProvisionAccount> pending =
                    StaffAccountDao.getInstance().listPendingProvisionAccounts(conn, doiTuong);
            if (pending.isEmpty()) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Không có hồ sơ Sinh viên / Giảng viên nào đang ở trạng thái chờ cấp tài khoản.");
            }
            String codes = pending.stream().map(p -> p.maTaiKhoan).collect(Collectors.joining(","));
            String tieuDe = "Yêu cầu kích hoạt " + pending.size() + " tài khoản mới ("
                    + (doiTuong == null || doiTuong.isBlank() ? "SV & GV" : doiTuong) + ")";
            String lyDo = (ghiChu == null || ghiChu.isBlank())
                    ? "Phòng Đào tạo đã hoàn tất nạp hồ sơ gốc, đề nghị Trung tâm CNTT kích hoạt tài khoản."
                    : ghiChu.trim();

            int maToTrinh = StaffAccountDao.getInstance().insertProvisionRequest(
                    conn, actor.getMaTaiKhoan(), codes, tieuDe,
                    "Danh sách mã chờ cấp: " + codes, lyDo
            );
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Gửi yêu cầu cấp tài khoản SV/GV", "TO_TRINH_PHE_DUYET", String.valueOf(maToTrinh),
                    null, Map.of("maToTrinh", maToTrinh, "pendingCount", pending.size(), "accounts", codes),
                    lyDo);

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("maToTrinh", maToTrinh);
            res.put("loaiToTrinh", "YEU_CAU_CAP_TK");
            res.put("pendingCount", pending.size());
            res.put("trangThai", "Chờ IT cấp tài khoản");
            res.put("accounts", pending.stream().map(StaffAccountDao.PendingProvisionAccount::toMap).collect(Collectors.toList()));
            return res;
        });
    }

    /**
     * API-009b: POST /api/v1/admin/accounts/bulk-provision (IT activates pending SV/GV accounts with BCrypt & Roles).
     */
    public Map<String, Object> bulkProvisionAccounts(AuthPrincipal actor, String doiTuongFilter,
                                                     List<String> explicitAccounts) throws Exception {
        String defaultPlain = AppConfig.getInstance().getDefaultPassword();
        String defaultHash = PasswordUtil.hash(defaultPlain);

        return DataSourceProvider.inTransaction(conn -> {
            List<StaffAccountDao.PendingProvisionAccount> pending =
                    StaffAccountDao.getInstance().listPendingProvisionAccounts(conn, doiTuongFilter);

            if (explicitAccounts != null && !explicitAccounts.isEmpty()) {
                Set<String> filterSet = explicitAccounts.stream()
                        .map(s -> s.trim().toUpperCase(Locale.ROOT))
                        .collect(Collectors.toSet());
                pending = pending.stream().filter(p -> filterSet.contains(p.maTaiKhoan.toUpperCase(Locale.ROOT)))
                        .collect(Collectors.toList());
            }

            if (pending.isEmpty()) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Không còn hồ sơ sinh viên hoặc giảng viên nào đang chờ cấp tài khoản.");
            }

            List<String> activatedCodes = new ArrayList<>();
            for (StaffAccountDao.PendingProvisionAccount p : pending) {
                StaffAccountDao.getInstance().activateProvisionedAccount(conn, p.maTaiKhoan, defaultHash, p.defaultRole);
                activatedCodes.add(p.maTaiKhoan);
            }
            int completedProposals = StaffAccountDao.getInstance().markProvisionRequestsCompletedIfNoPendingLeft(conn);

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cấp tài khoản hàng loạt SV/GV", "TAI_KHOAN", "BULK_" + activatedCodes.size(),
                    Map.of("status", "Chờ cấp tài khoản"),
                    Map.of("activatedCount", activatedCodes.size(), "accounts", activatedCodes, "coDoiMK", false),
                    "IT kích hoạt hàng loạt tài khoản SV/GV, sinh mật khẩu BCrypt mặc định (CoDoiMK=0) và gán vai trò (UC-03 / API-009).");

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("provisionedCount", activatedCodes.size());
            out.put("completedProvisionRequests", completedProposals);
            out.put("activatedAccounts", activatedCodes);
            out.put("forceChangePassword", true);
            return out;
        });
    }

    /**
     * API-010: PATCH /api/v1/admin/accounts/{maTK}/status (syncs CAN_BO_NHAN_VIEN 'Đã nghỉ' <-> 'Đã vô hiệu hóa').
     */
    public Map<String, Object> toggleOrSetAccountStatus(AuthPrincipal actor, String maTKRaw,
                                                        String requestedTrangThaiTK, String lyDo) throws Exception {
        String maTK = requireTrimmed(maTKRaw, "maTK").toUpperCase(Locale.ROOT);

        return DataSourceProvider.inTransaction(conn -> {
            StaffAccountDao.AccountStatusRecord rec = StaffAccountDao.getInstance().findAccountStatusRecord(conn, maTK);
            if (rec == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy tài khoản [" + maTK + "].");
            }

            String nextTkStatus;
            if (requestedTrangThaiTK != null && !requestedTrangThaiTK.isBlank()) {
                nextTkStatus = requestedTrangThaiTK.trim();
                if (!"Đang hoạt động".equals(nextTkStatus) && !"Đã vô hiệu hóa".equals(nextTkStatus)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Trạng thái tài khoản chỉ chấp nhận 'Đang hoạt động' hoặc 'Đã vô hiệu hóa'.");
                }
            } else {
                nextTkStatus = "Đang hoạt động".equals(rec.trangThaiTK) ? "Đã vô hiệu hóa" : "Đang hoạt động";
            }

            // Anti-lockout guard: cannot disable the sole active IT admin holding RBAC_ROLE_MANAGE
            if ("Đã vô hiệu hóa".equals(nextTkStatus) && "Đang hoạt động".equals(rec.trangThaiTK)) {
                int remaining = RbacDao.getInstance()
                        .countActiveAccountsWithPermissionExcludingAccount(conn, RbacService.CRITICAL_RBAC_PERMISSION, maTK);
                if (remaining <= 0) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Không thể vô hiệu hóa tài khoản IT duy nhất đang giữ quyền RBAC_ROLE_MANAGE.");
                }
            }

            String nextStaffStatus = rec.isStaff
                    ? ("Đang hoạt động".equals(nextTkStatus) ? "Đang công tác" : "Đã nghỉ")
                    : null;

            StaffAccountDao.getInstance().updateAccountStatus(conn, maTK, nextTkStatus, rec.isStaff, nextStaffStatus);

            Map<String, Object> oldData = new LinkedHashMap<>();
            oldData.put("trangThaiTK", rec.trangThaiTK);
            if (rec.isStaff) oldData.put("trangThaiCongTac", rec.trangThaiCongTac);

            Map<String, Object> newData = new LinkedHashMap<>();
            newData.put("trangThaiTK", nextTkStatus);
            if (rec.isStaff) newData.put("trangThaiCongTac", nextStaffStatus);

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật trạng thái tài khoản", "TAI_KHOAN", maTK,
                    oldData, newData,
                    (lyDo == null || lyDo.isBlank()) ? "Đồng bộ trạng thái tài khoản / tình trạng công tác CBNV (UC-03 / API-010)." : lyDo.trim());

            Map<String, Object> staff = StaffAccountDao.getInstance().findStaffById(conn, maTK);
            if (staff != null) {
                return staff;
            }
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("maTaiKhoan", maTK);
            res.put("trangThaiTK", nextTkStatus);
            return res;
        });
    }

    /**
     * Aggregated overview endpoint for Portal 2 Admin MVC SystemAdminController (GET /api/v1/admin/overview).
     */
    public Map<String, Object> getSystemAdminOverview(String auditKeyword, String auditAction) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            List<Map<String, Object>> pendingAccounts = StaffAccountDao.getInstance()
                    .listPendingProvisionAccounts(conn, "ALL")
                    .stream().map(StaffAccountDao.PendingProvisionAccount::toMap).collect(Collectors.toList());
            StaffAccountDao.StaffPage staffPage = StaffAccountDao.getInstance().listStaff("", null, 0, 200, "ASC");
            List<Map<String, Object>> lecturers = StaffAccountDao.getInstance().listLecturersForOverview(conn);
            List<Map<String, Object>> roles = RbacDao.getInstance().listRolesWithDetails(conn);
            List<Map<String, Object>> allPermissions = RbacDao.getInstance().listAllPermissions(conn);
            AuditLogDao.AuditPage auditPage = AuditLogDao.getInstance().search(
                    null, null, auditAction, null, null, null, auditKeyword, 0, 100, "DESC"
            );
            Map<String, Object> migrationStatus = MigrationService.getInstance().getMigrationStatus();
            List<Map<String, Object>> backups = AuditAndBackupService.getInstance().listBackups();

            Map<String, Object> vm = new LinkedHashMap<>();
            vm.put("pendingAccounts", pendingAccounts);
            vm.put("staffs", staffPage.getItems());
            vm.put("lecturers", lecturers);
            vm.put("roles", roles);
            vm.put("allPermissions", allPermissions);
            vm.put("auditLogs", auditPage.getItems());
            vm.put("migrationLocked", migrationStatus.get("migrationLocked"));
            vm.put("cpaReconciled", migrationStatus.get("cpaReconciled"));
            vm.put("tpdtApprovedMigration", migrationStatus.get("tpdtApprovedMigration"));
            vm.put("soBienBanNghiemThu", migrationStatus.get("soBienBanNghiemThu"));
            vm.put("migrationSteps", migrationStatus.get("migrationSteps"));
            vm.put("backups", backups);
            return vm;
        }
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
}
