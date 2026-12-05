package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.NotificationAndFileDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Business service for 2-level PDF Notifications (BR-04) & Private File Download Authorization (UC-05 | API-014..017).
 */
public class NotificationAndFileService {

    private static volatile NotificationAndFileService instance;

    public static NotificationAndFileService getInstance() {
        if (instance == null) {
            synchronized (NotificationAndFileService.class) {
                if (instance == null) {
                    instance = new NotificationAndFileService();
                }
            }
        }
        return instance;
    }

    public static final class AuthorizedFileDownload {
        private final Path filePath;
        private final String displayName;
        private final String contentType;
        private final boolean inline;

        public AuthorizedFileDownload(Path filePath, String displayName, String contentType, boolean inline) {
            this.filePath = filePath;
            this.displayName = displayName;
            this.contentType = contentType;
            this.inline = inline;
        }

        public Path getFilePath() { return filePath; }
        public String getDisplayName() { return displayName; }
        public String getContentType() { return contentType; }
        public boolean isInline() { return inline; }
    }

    /**
     * API-014: GET /api/v1/notifications.
     */
    public List<Map<String, Object>> listNotifications(AuthPrincipal principal, String capThongBao,
                                                       String requestedMaKhoa, String keyword,
                                                       boolean includeHidden) throws Exception {
        boolean isSchoolManager = principal.hasPermission("NOTI_SCHOOL_MANAGE");
        boolean isFacultyManager = principal.hasPermission("NOTI_FACULTY_MANAGE");
        boolean canSeeHidden = includeHidden && (isSchoolManager || isFacultyManager);

        String effectiveMaKhoa = requestedMaKhoa;
        // Scope faculty notifications automatically to the user's MaKhoa unless school-level admin requests all
        if (!isSchoolManager && !principal.hasPermission("AUDIT_VIEW") && principal.getMaKhoa() != null) {
            effectiveMaKhoa = principal.getMaKhoa();
        }
        return NotificationAndFileDao.getInstance()
                .listNotifications(capThongBao, effectiveMaKhoa, keyword, canSeeHidden);
    }

    /**
     * API-015 (POST): Creates a 2-level PDF notification.
     * BR-04: CapThongBao & MaKhoa are rigidly locked from JWT Claims (never trusted from client payload).
     */
    public Map<String, Object> createNotification(AuthPrincipal principal, String tieuDeRaw, String tomTatRaw,
                                                  boolean coGhimTin, String clientCapThongBao, String clientMaKhoa,
                                                  String originalFileName, byte[] pdfBytes) throws Exception {
        if (tieuDeRaw == null || tieuDeRaw.trim().length() < 5 || tieuDeRaw.trim().length() > 250) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tiêu đề thông báo phải từ 5 đến 250 ký tự.");
        }
        String tieuDe = tieuDeRaw.trim();
        String tomTat = tomTatRaw == null ? "" : tomTatRaw.trim();

        ScopeResolution scope = resolveWriteScopeFromJwt(principal, clientCapThongBao, clientMaKhoa);

        // Enforce VAL-09: Magic Bytes %PDF- & <= 10MB + store GUID in Private Storage
        FileStorageService.StoredFile stored = FileStorageService.getInstance()
                .store(originalFileName, pdfBytes, FileStorageService.FileCategory.NOTIFICATION_PDF);

        return DataSourceProvider.inTransaction(conn -> {
            int newId = NotificationAndFileDao.getInstance().insertNotification(
                    conn, principal.getMaTaiKhoan(), scope.maKhoa, tieuDe, tomTat,
                    stored.getGuidFileName(), stored.getOriginalFileName(), stored.getReadableSize(),
                    scope.capThongBao, coGhimTin
            );
            Map<String, Object> created = NotificationAndFileDao.getInstance().findNotificationById(conn, newId);
            AuditLogDao.getInstance().insert(conn, principal.getMaTaiKhoan(), null,
                    "Đăng thông báo PDF", "THONG_BAO", String.valueOf(newId),
                    null, created, "Đăng thông báo " + scope.capThongBao + " (BR-04 / API-015).");
            return created;
        });
    }

    /**
     * API-015 (PUT): Updates an existing notification's title/summary/pin and optional replacement PDF.
     */
    public Map<String, Object> updateNotification(AuthPrincipal principal, int maThongBao, String tieuDeRaw,
                                                  String tomTatRaw, Boolean coGhimTin,
                                                  String newFileName, byte[] newPdfBytes) throws Exception {
        if (tieuDeRaw == null || tieuDeRaw.trim().length() < 5 || tieuDeRaw.trim().length() > 250) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tiêu đề thông báo phải từ 5 đến 250 ký tự.");
        }
        FileStorageService.StoredFile stored = null;
        if (newPdfBytes != null && newPdfBytes.length > 0) {
            stored = FileStorageService.getInstance()
                    .store(newFileName, newPdfBytes, FileStorageService.FileCategory.NOTIFICATION_PDF);
        }
        final FileStorageService.StoredFile finalStored = stored;

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> existing = NotificationAndFileDao.getInstance().findNotificationById(conn, maThongBao);
            if (existing == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy thông báo #" + maThongBao + ".");
            }
            enforceNotificationOwnership(principal, existing);

            String tomTat = tomTatRaw != null ? tomTatRaw.trim() : String.valueOf(existing.get("tomTat"));
            boolean effectivePin = coGhimTin != null ? coGhimTin : Boolean.TRUE.equals(existing.get("coGhimTin"));
            NotificationAndFileDao.getInstance().updateNotification(
                    conn, maThongBao, tieuDeRaw.trim(), tomTat, effectivePin,
                    finalStored != null ? finalStored.getGuidFileName() : null,
                    finalStored != null ? finalStored.getOriginalFileName() : null,
                    finalStored != null ? finalStored.getReadableSize() : null
            );
            Map<String, Object> updated = NotificationAndFileDao.getInstance().findNotificationById(conn, maThongBao);
            AuditLogDao.getInstance().insert(conn, principal.getMaTaiKhoan(), null,
                    "Cập nhật thông báo PDF", "THONG_BAO", String.valueOf(maThongBao),
                    existing, updated, "Chỉnh sửa thông báo PDF (UC-05 / API-015).");
            return updated;
        });
    }

    /**
     * API-016: PATCH /api/v1/notifications/{id}/visibility (soft hide/show per BR-22).
     */
    public Map<String, Object> toggleOrSetVisibility(AuthPrincipal principal, int maThongBao,
                                                     String requestedTrangThai) throws Exception {
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> existing = NotificationAndFileDao.getInstance().findNotificationById(conn, maThongBao);
            if (existing == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy thông báo #" + maThongBao + ".");
            }
            enforceNotificationOwnership(principal, existing);

            String currentStatus = String.valueOf(existing.get("trangThai"));
            String nextStatus;
            if (requestedTrangThai != null && !requestedTrangThai.isBlank()) {
                nextStatus = requestedTrangThai.trim();
                if (!"Hiển thị".equals(nextStatus) && !"Đã ẩn".equals(nextStatus)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001,
                            "Trạng thái thông báo chỉ chấp nhận 'Hiển thị' hoặc 'Đã ẩn'.");
                }
            } else {
                nextStatus = "Hiển thị".equals(currentStatus) ? "Đã ẩn" : "Hiển thị";
            }

            NotificationAndFileDao.getInstance().updateVisibility(conn, maThongBao, nextStatus);
            Map<String, Object> updated = NotificationAndFileDao.getInstance().findNotificationById(conn, maThongBao);
            AuditLogDao.getInstance().insert(conn, principal.getMaTaiKhoan(), null,
                    "Ẩn/Hiện thông báo PDF", "THONG_BAO", String.valueOf(maThongBao),
                    Map.of("trangThai", currentStatus), Map.of("trangThai", nextStatus),
                    "Cập nhật trạng thái hiển thị thông báo (xóa mềm BR-22 – API-016).");
            return updated;
        });
    }

    /**
     * API-017: GET /api/v1/files/{guid} — verifies ownership & RBAC before streaming from Private Storage (NFR-02).
     */
    public AuthorizedFileDownload authorizeAndLocateFile(AuthPrincipal principal, String guidFileName) throws Exception {
        FileStorageService.validateSafeGuidFileName(guidFileName);

        // 1. Check generated Excel error reports (BaoCaoDongLoi_*.xlsx)
        String reportOwner = FileStorageService.getInstance().getGeneratedReportOwner(guidFileName);
        if (reportOwner != null) {
            boolean allowed = reportOwner.equalsIgnoreCase(principal.getMaTaiKhoan())
                    || principal.hasAnyPermission("USER_CBNV_MANAGE", "SV_PROFILE_MANAGE", "GV_PROFILE_MANAGE",
                    "MIG_IMPORT", "CTSV_DISCIPLINE_MANAGE", "CTSV_ACTIVITY_MANAGE");
            if (!allowed) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003);
            }
            Path p = FileStorageService.getInstance().locateExistingFile(guidFileName);
            if (p == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
            }
            return new AuthorizedFileDownload(p, "BaoCaoDongLoi.xlsx",
                    FileStorageService.contentTypeForExtension(".xlsx"), false);
        }

        // 2. Lookup file ownership across SQL Server tables
        NotificationAndFileDao.FileOwnershipRecord owner =
                NotificationAndFileDao.getInstance().resolveFileOwnership(guidFileName);
        if (owner == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy tệp tin yêu cầu trong hệ thống.");
        }

        // BR-23: Fee-locked students may ONLY download their own finance/BHYT documents
        if (principal.isFeeLocked() && !owner.financeRelated) {
            throw AppException.of(ErrorCodes.ERR_AUTH_006);
        }

        boolean authorized = evaluateFileAccess(principal, owner);
        if (!authorized) {
            throw AppException.of(ErrorCodes.ERR_RBAC_003,
                    "Bạn không có quyền truy cập tệp nhạy cảm này (ngoài phạm vi sở hữu).");
        }

        Path filePath = FileStorageService.getInstance().locateExistingFile(guidFileName);
        if (filePath == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001,
                    "Tệp [" + guidFileName + "] có trong CSDL nhưng chưa được lưu vật lý trong Private Storage.");
        }

        String ext = FileStorageService.extractExtension(guidFileName);
        String contentType = FileStorageService.contentTypeForExtension(ext);
        boolean inline = ".pdf".equals(ext) || ".jpg".equals(ext) || ".jpeg".equals(ext) || ".png".equals(ext);
        String displayName = (owner.displayFileName == null || owner.displayFileName.isBlank())
                ? guidFileName : owner.displayFileName;

        return new AuthorizedFileDownload(filePath, displayName, contentType, inline);
    }

    private boolean evaluateFileAccess(AuthPrincipal principal, NotificationAndFileDao.FileOwnershipRecord owner) throws Exception {
        String me = principal.getMaTaiKhoan();
        switch (owner.sourceTable) {
            case "THONG_BAO":
                if ("Đã ẩn".equals(owner.trangThai)) {
                    if (principal.hasPermission("NOTI_SCHOOL_MANAGE")) return true;
                    return principal.hasPermission("NOTI_FACULTY_MANAGE")
                            && owner.maKhoa != null && owner.maKhoa.equalsIgnoreCase(principal.getMaKhoa());
                }
                if (!principal.hasPermission("NOTI_VIEW")) return false;
                if ("Cấp Khoa".equals(owner.capThongBao)
                        && !principal.hasPermission("NOTI_SCHOOL_MANAGE")
                        && !principal.hasPermission("AUDIT_VIEW")) {
                    return principal.getMaKhoa() != null && principal.getMaKhoa().equalsIgnoreCase(owner.maKhoa);
                }
                return true;

            case "MON_HOC":
                return principal.hasAnyPermission("MASTER_VIEW", "MASTER_COURSE_MANAGE", "MASTER_SYLLABUS_MANAGE");

            case "SINH_VIEN":
                if (me.equalsIgnoreCase(owner.ownerMaSV)) return true;
                if (principal.hasAnyPermission("SV_PROFILE_MANAGE", "AUDIT_VIEW", "GRAD_EVAL_RUN")) return true;
                if (principal.hasPermission("SV_PROFILE_VIEW")) {
                    if (principal.hasRole("ROLE_CVHT") && !principal.hasRole("ROLE_DAOTAO_CV")
                            && !principal.hasRole("ROLE_DAOTAO_TRUONG") && !principal.hasRole("ROLE_CTSV")) {
                        return NotificationAndFileDao.getInstance().isAdvisorOfStudent(me, owner.ownerMaSV);
                    }
                    return true;
                }
                return false;

            case "GIAO_DICH_VIETQR":
            case "CONG_NO_HOC_KY":
                return me.equalsIgnoreCase(owner.ownerMaSV)
                        || principal.hasAnyPermission("FIN_VIETQR_RECONCILE", "FIN_REFUND_PROCESS", "AUDIT_VIEW");

            case "PHIEU_DIEM_REN_LUYEN":
                // VNeID & BHYT sensitive images: ONLY owner student or CTSV staff (BR-17 / NFR-02 / AC-26)
                return me.equalsIgnoreCase(owner.ownerMaSV)
                        || principal.hasAnyPermission("BHYT_EXEMPT_APPROVE", "CTSV_DISCIPLINE_MANAGE", "DRL_CTSV_LOCK");

            case "PHIEU_DIEM_REN_LUYEN_M5":
                // Optional DRL Section 5 achievement evidence: owner SV, assigned CVHT, or CTSV
                return me.equalsIgnoreCase(owner.ownerMaSV)
                        || (owner.nguoiLap != null && me.equalsIgnoreCase(owner.nguoiLap))
                        || principal.hasAnyPermission("CTSV_DISCIPLINE_MANAGE", "DRL_CTSV_LOCK");

            case "CHUNG_CHI_SINH_VIEN":
                return me.equalsIgnoreCase(owner.ownerMaSV)
                        || principal.hasAnyPermission("CERT_VERIFY_ISSUE", "GRAD_EVAL_RUN", "ACAD_EVAL_TPDT_APPROVE", "ACAD_EVAL_BGH_DECIDE");

            case "TO_TRINH_PHE_DUYET":
                return me.equalsIgnoreCase(owner.nguoiLap)
                        || principal.hasAnyPermission("SV_STATUS_APPROVE", "LHP_CANCEL_APPROVE",
                        "GRADE_UNLOCK_APPROVE", "ACAD_EVAL_TPDT_APPROVE", "ACAD_EVAL_BGH_DECIDE", "AUDIT_VIEW");

            default:
                return false;
        }
    }

    private static final class ScopeResolution {
        final String capThongBao;
        final String maKhoa;

        ScopeResolution(String capThongBao, String maKhoa) {
            this.capThongBao = capThongBao;
            this.maKhoa = maKhoa;
        }
    }

    /**
     * Enforces BR-04: CapThongBao & MaKhoa are derived strictly from JWT claims; any cross-scope attempt returns 403 ERR-RBAC-003.
     */
    private ScopeResolution resolveWriteScopeFromJwt(AuthPrincipal principal, String clientCap, String clientMaKhoa) {
        boolean canSchool = principal.hasPermission("NOTI_SCHOOL_MANAGE");
        boolean canFaculty = principal.hasPermission("NOTI_FACULTY_MANAGE");
        if (!canSchool && !canFaculty) {
            throw AppException.of(ErrorCodes.ERR_RBAC_001);
        }

        if (canSchool && !canFaculty) {
            return new ScopeResolution("Cấp Trường", null);
        }
        if (canFaculty && !canSchool) {
            if (principal.getMaKhoa() == null || principal.getMaKhoa().isBlank()) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Tài khoản Giáo vụ Khoa chưa được gắn mã Khoa quản lý.");
            }
            // Reject explicit tampering attempts trying to post School-level or another Faculty's notice
            if (clientCap != null && !clientCap.isBlank() && !"Cấp Khoa".equalsIgnoreCase(clientCap.trim())) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Giáo vụ Khoa không được phép đăng thông báo Cấp Trường (BR-04).");
            }
            if (clientMaKhoa != null && !clientMaKhoa.isBlank()
                    && !principal.getMaKhoa().equalsIgnoreCase(clientMaKhoa.trim())) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Giáo vụ Khoa không được phép đăng thông báo cho Khoa khác (BR-04).");
            }
            return new ScopeResolution("Cấp Khoa", principal.getMaKhoa());
        }

        // User holds both school & faculty permissions (rare concurrent role)
        if ("Cấp Khoa".equalsIgnoreCase(clientCap) && principal.getMaKhoa() != null) {
            return new ScopeResolution("Cấp Khoa", principal.getMaKhoa());
        }
        return new ScopeResolution("Cấp Trường", null);
    }

    private void enforceNotificationOwnership(AuthPrincipal principal, Map<String, Object> existing) {
        String cap = String.valueOf(existing.get("capThongBao"));
        String maKhoa = (String) existing.get("maKhoa");
        if ("Cấp Trường".equals(cap)) {
            if (!principal.hasPermission("NOTI_SCHOOL_MANAGE")) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Bạn không có quyền chỉnh sửa hoặc ẩn thông báo Cấp Trường (BR-04).");
            }
        } else {
            if (principal.hasPermission("NOTI_SCHOOL_MANAGE")) {
                return;
            }
            if (!principal.hasPermission("NOTI_FACULTY_MANAGE")
                    || principal.getMaKhoa() == null
                    || !principal.getMaKhoa().equalsIgnoreCase(maKhoa)) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Giáo vụ Khoa chỉ được thao tác trên thông báo của đúng Khoa mình quản lý (BR-04).");
            }
        }
    }
}
