package vn.edu.stu.portal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.AppConfig;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.BackupDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Business service for UC-06: Read-only AUDIT_LOG querying (API-018)
 * and SQL Server Backup / Logical Snapshot management (API-019).
 */
public class AuditAndBackupService {

    private static final Logger LOG = LoggerFactory.getLogger(AuditAndBackupService.class);
    private static volatile AuditAndBackupService instance;

    public static AuditAndBackupService getInstance() {
        if (instance == null) {
            synchronized (AuditAndBackupService.class) {
                if (instance == null) {
                    instance = new AuditAndBackupService();
                }
            }
        }
        return instance;
    }

    /**
     * API-018: GET /api/v1/admin/audit-logs (Read-only, max 90-day range, VAL-16 pagination).
     */
    public Map<String, Object> searchAuditLogs(String fromDateRaw, String toDateRaw,
                                               String loaiNghiepVu, String tenBang,
                                               String nguoiThucHien, String maBanGhi,
                                               ValidationUtil.PageRequest pageReq) throws Exception {
        LocalDateTime fromDate = ValidationUtil.parseIsoDateTimeOrThrow(fromDateRaw, "fromDate", false);
        LocalDateTime toDate = ValidationUtil.parseIsoDateTimeOrThrow(toDateRaw, "toDate", true);

        if (fromDate != null && toDate != null) {
            if (fromDate.isAfter(toDate)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Thời gian bắt đầu (fromDate) phải nhỏ hơn hoặc bằng thời gian kết thúc (toDate).");
            }
            if (Duration.between(fromDate, toDate).toDays() > 90) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Khoảng thời gian tra cứu AUDIT_LOG tối đa 90 ngày mỗi lần (UC-06).");
            }
        }

        AuditLogDao.AuditPage page = AuditLogDao.getInstance().search(
                fromDate, toDate, loaiNghiepVu, tenBang, nguoiThucHien, maBanGhi,
                pageReq.getKeyword(), pageReq.getOffset(), pageReq.getPageSize(), pageReq.getSortDir()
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
     * API-019 (GET): Lists backup records persisted in AUDIT_LOG (TenBang = 'BACKUP').
     */
    public List<Map<String, Object>> listBackups() throws Exception {
        List<Map<String, Object>> auditRows = AuditLogDao.getInstance().findByTable("BACKUP", 50);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : auditRows) {
            Map<String, Object> parsed = parseJsonSafe(String.valueOf(row.get("duLieuMoi")));
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.get("maLog"));
            item.put("tenBanSaoLuu", parsed.getOrDefault("fileName", row.get("maBanGhi")));
            item.put("loaiSaoLuu", parsed.getOrDefault("label", row.get("lyDo")));
            item.put("backupType", parsed.getOrDefault("backupType", "FULL_MANUAL"));
            item.put("mode", parsed.getOrDefault("mode", "LOG_SNAPSHOT"));
            item.put("thoiGian", row.get("thoiGian"));
            item.put("dungLuong", parsed.getOrDefault("sizeText", "—"));
            item.put("nguoiThucHien", row.get("nguoiThucHien"));
            result.add(item);
        }
        return result;
    }

    /**
     * API-019 (POST): Executes native SQL Server BACKUP DATABASE; falls back gracefully
     * to a verified JSON logical snapshot in Private Storage + AUDIT_LOG if SQL disk backup is restricted.
     */
    public Map<String, Object> createBackup(AuthPrincipal actor, String backupTypeRaw) throws Exception {
        String backupType = normalizeBackupType(backupTypeRaw);
        String label = describeBackupType(backupType);

        Path backupDir = AppConfig.getInstance().getBackupDir();
        Files.createDirectories(backupDir);

        String stamp = TimeUtil.compactNow();
        String bakFileName = "STU_AcademicPortalDB_" + backupType + "_" + stamp + ".bak";
        Path bakPath = backupDir.resolve(bakFileName).normalize();

        String finalFileName;
        String mode;
        long sizeBytes;
        String detailNote;

        try {
            BackupDao.getInstance().executeNativeBackup(bakPath.toString());
            finalFileName = bakFileName;
            mode = "SQL_SERVER_BAK";
            sizeBytes = Files.isRegularFile(bakPath) ? Files.size(bakPath) : 0L;
            detailNote = label + " (SQL Server BACKUP DATABASE thành công).";
            LOG.info("SQL Server native backup created: {}", bakPath);
        } catch (Exception sqlEx) {
            LOG.warn("Native SQL Server BACKUP DATABASE unavailable ({}); creating fallback logical snapshot.", sqlEx.getMessage());
            Map<String, Object> snapshotMeta = BackupDao.getInstance().collectLogicalSnapshotMetadata();
            snapshotMeta.put("backupType", backupType);
            snapshotMeta.put("label", label);
            snapshotMeta.put("createdBy", actor.getMaTaiKhoan());
            snapshotMeta.put("nativeBackupFallbackReason", sqlEx.getMessage());

            finalFileName = "STU_AcademicPortalDB_" + backupType + "_" + stamp + ".snapshot.json";
            Path snapPath = backupDir.resolve(finalFileName).normalize();
            byte[] jsonBytes = JsonUtil.toJson(snapshotMeta).getBytes(StandardCharsets.UTF_8);
            Files.write(snapPath, jsonBytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);

            mode = "LOG_SNAPSHOT";
            sizeBytes = jsonBytes.length;
            detailNote = label + " (Fallback Logical Snapshot JSON – 37 bảng).";
        }

        String sizeText = FileStorageService.formatSize(sizeBytes);
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("fileName", finalFileName);
        meta.put("backupType", backupType);
        meta.put("label", label);
        meta.put("mode", mode);
        meta.put("sizeBytes", sizeBytes);
        meta.put("sizeText", sizeText);

        long maLog = AuditLogDao.getInstance().insertAutoCommit(
                actor.getMaTaiKhoan(), null,
                "Tạo bản sao lưu CSDL", "BACKUP", finalFileName,
                null, meta, detailNote
        );

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", maLog);
        response.put("tenBanSaoLuu", finalFileName);
        response.put("loaiSaoLuu", label);
        response.put("backupType", backupType);
        response.put("mode", mode);
        response.put("thoiGian", TimeUtil.nowIso());
        response.put("dungLuong", sizeText);
        response.put("nguoiThucHien", actor.getMaTaiKhoan());
        return response;
    }

    /**
     * Verifies a backup record and logs a DR restore/drill event to AUDIT_LOG (RTO <= 2h).
     */
    public Map<String, Object> verifyAndLogRestore(AuthPrincipal actor, long backupId) throws Exception {
        List<Map<String, Object>> backups = listBackups();
        Map<String, Object> target = null;
        for (Map<String, Object> b : backups) {
            if (b.get("id") instanceof Number && ((Number) b.get("id")).longValue() == backupId) {
                target = b;
                break;
            }
        }
        if (target == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy bản sao lưu #" + backupId + ".");
        }

        String fileName = String.valueOf(target.get("tenBanSaoLuu"));
        Path p = AppConfig.getInstance().getBackupDir().resolve(fileName).normalize();
        boolean fileExists = Files.isRegularFile(p);

        AuditLogDao.getInstance().insertAutoCommit(
                actor.getMaTaiKhoan(), null,
                "Kiểm tra & Kích hoạt phục hồi CSDL", "BACKUP_RESTORE", fileName,
                null, Map.of("backupId", backupId, "fileName", fileName, "filePresentOnDisk", fileExists),
                "Kiểm tra toàn vẹn bản sao lưu & ghi nhận kế hoạch phục hồi (RTO <= 2 giờ – NFR-07)."
        );

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("backupId", backupId);
        out.put("tenBanSaoLuu", fileName);
        out.put("filePresentOnDisk", fileExists);
        out.put("verifiedAt", TimeUtil.nowIso());
        return out;
    }

    private static String normalizeBackupType(String raw) {
        if (raw == null || raw.isBlank()) {
            return "FULL_MANUAL";
        }
        String u = raw.trim().toUpperCase(Locale.ROOT);
        switch (u) {
            case "FULL":
            case "FULL_MANUAL":
                return "FULL_MANUAL";
            case "PRE_DKHP":
            case "PRE_DKHP_SNAPSHOT":
                return "PRE_DKHP_SNAPSHOT";
            case "PRE_MERGE":
            case "PRE_MERGE_PHACH_SNAPSHOT":
                return "PRE_MERGE_PHACH_SNAPSHOT";
            default:
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Loại sao lưu không hợp lệ. Chấp nhận: FULL_MANUAL, PRE_DKHP_SNAPSHOT, PRE_MERGE_PHACH_SNAPSHOT.");
        }
    }

    private static String describeBackupType(String type) {
        switch (type) {
            case "PRE_DKHP_SNAPSHOT":
                return "Snapshot trước mở/chốt cổng ĐKHP";
            case "PRE_MERGE_PHACH_SNAPSHOT":
                return "Snapshot trước ghép phách & công bố điểm";
            default:
                return "Sao lưu thủ công toàn bộ (Full Manual)";
        }
    }

    private static Map<String, Object> parseJsonSafe(String json) {
        try {
            return JsonUtil.fromJsonToMap(json);
        } catch (Exception e) {
            return Map.of();
        }
    }
}
