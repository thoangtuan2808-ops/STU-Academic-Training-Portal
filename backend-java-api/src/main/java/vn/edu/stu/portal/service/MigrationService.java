package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ExcelReportUtil;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.common.GradeCalculationUtil;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.MigrationDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * Business service for UC-07: 6-step Go-live Historical Data Migration (BR-25 | API-020..022).
 * Persists step completion, CPA reconciliation, TP.ĐT approval, and permanent lock durably in AUDIT_LOG
 * (keeping exact 37-table ERD v7.1 schema without extra tables).
 */
public class MigrationService {

    private static final String TABLE_MIG = "MIGRATION_TOOL";
    private static final String RECORD_LOCK = "MIGRATION_LOCK";
    private static final String RECORD_RECALC = "MIGRATION_RECALC_CPA";
    private static final String RECORD_APPROVE = "MIGRATION_TPDT_APPROVE";

    private static final String[] STEP_NAMES = {
            "",
            "Danh mục nền & Phiên bản Chương trình khung",
            "Hồ sơ gốc Sinh viên các khóa đang học (VAL-17)",
            "Điểm tổng kết lịch sử các học phần",
            "Số dư Ngày CTXH & Lịch sử Điểm rèn luyện",
            "Chứng chỉ chuẩn đầu ra đã đạt",
            "Số dư Công nợ / Khấu trừ kỳ trước"
    };

    private static final String[] STEP_OWNERS = {
            "", "Phòng Đào tạo", "Phòng Đào tạo", "Phòng Đào tạo",
            "Phòng CTSV", "Phòng Đào tạo", "Phòng Kế toán"
    };

    private static final String[] STEP_OWNER_ROLES = {
            "", "ROLE_DAOTAO_CV", "ROLE_DAOTAO_CV", "ROLE_DAOTAO_CV",
            "ROLE_CTSV", "ROLE_DAOTAO_CV", "ROLE_KETOAN"
    };

    private static volatile MigrationService instance;
    private final AtomicBoolean lockedCache = new AtomicBoolean(false);

    public static MigrationService getInstance() {
        if (instance == null) {
            synchronized (MigrationService.class) {
                if (instance == null) {
                    instance = new MigrationService();
                }
            }
        }
        return instance;
    }

    public boolean isLocked() throws Exception {
        if (lockedCache.get()) {
            return true;
        }
        boolean dbLocked = AuditLogDao.getInstance().existsByTableAndRecord(TABLE_MIG, RECORD_LOCK);
        if (dbLocked) {
            lockedCache.set(true);
        }
        return dbLocked;
    }

    private void assertNotLocked(AuthPrincipal actor, String attemptedAction) throws Exception {
        if (isLocked()) {
            try {
                AuditLogDao.getInstance().insertAutoCommit(
                        actor.getMaTaiKhoan(), null,
                        "Cảnh báo truy cập Migration sau khi khóa", TABLE_MIG, "BLOCKED_ACCESS",
                        null, Map.of("attemptedAction", attemptedAction),
                        "Bị chặn cứng (403 ERR-MIG-001) do công cụ Migration đã khóa vĩnh viễn sau Go-live (BR-25)."
                );
            } catch (Exception ignored) {
                // do not hide ERR-MIG-001
            }
            throw AppException.of(ErrorCodes.ERR_MIG_001);
        }
    }

    /**
     * Returns full 6-step status, CPA reconciliation flag, TP.ĐT approval, and permanent lock status.
     */
    public Map<String, Object> getMigrationStatus() throws Exception {
        boolean locked = isLocked();
        List<Map<String, Object>> logs = AuditLogDao.getInstance().findByTable(TABLE_MIG, 200);

        Map<Integer, Map<String, Object>> latestStepInfo = new LinkedHashMap<>();
        boolean cpaReconciled = false;
        boolean tpdtApproved = false;
        String soBienBan = null;

        // logs are ordered newest first
        for (Map<String, Object> row : logs) {
            String rec = String.valueOf(row.get("maBanGhi"));
            Map<String, Object> payload = parseJsonSafe(String.valueOf(row.get("duLieuMoi")));

            if (RECORD_LOCK.equals(rec) && soBienBan == null && payload.get("soBienBan") != null) {
                soBienBan = String.valueOf(payload.get("soBienBan"));
            } else if (RECORD_APPROVE.equals(rec)) {
                tpdtApproved = true;
                if (soBienBan == null && payload.get("soBienBan") != null) {
                    soBienBan = String.valueOf(payload.get("soBienBan"));
                }
            } else if (RECORD_RECALC.equals(rec)) {
                cpaReconciled = true;
            } else if (rec.startsWith("STEP_")) {
                try {
                    int stepNum = Integer.parseInt(rec.substring(5));
                    latestStepInfo.putIfAbsent(stepNum, payload);
                } catch (NumberFormatException ignored) {
                    // ignore non-numeric
                }
            }
        }

        List<Map<String, Object>> steps = new ArrayList<>();
        for (int s = 1; s <= 6; s++) {
            Map<String, Object> info = latestStepInfo.get(s);
            Map<String, Object> st = new LinkedHashMap<>();
            st.put("stepNumber", s);
            st.put("name", STEP_NAMES[s]);
            st.put("owner", STEP_OWNERS[s]);
            st.put("ownerRole", STEP_OWNER_ROLES[s]);
            st.put("completed", info != null);
            st.put("loadedRecords", info != null && info.get("successRows") instanceof Number
                    ? ((Number) info.get("successRows")).intValue() : 0);
            st.put("lastImportedFile", info != null && info.get("fileName") != null
                    ? String.valueOf(info.get("fileName")) : "");
            st.put("status", info != null ? String.valueOf(info.getOrDefault("statusText", "Đã nạp hợp lệ")) : "Chưa nạp");
            steps.add(st);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("migrationLocked", locked);
        out.put("cpaReconciled", cpaReconciled);
        out.put("tpdtApprovedMigration", tpdtApproved);
        out.put("soBienBanNghiemThu", soBienBan);
        out.put("migrationSteps", steps);
        return out;
    }

    /**
     * API-020: POST /api/v1/migration/step/{1..6}/import (multipart .xlsx with Partial Commit & step-order lock).
     */
    public Map<String, Object> importStepExcel(AuthPrincipal actor, int stepNumber, String nienKhoa,
                                               String fileName, byte[] xlsxBytes) throws Exception {
        assertNotLocked(actor, "IMPORT_STEP_" + stepNumber);
        validateStepNumberAndOrder(stepNumber);

        FileStorageService.FileCategory cat = (stepNumber == 2)
                ? FileStorageService.FileCategory.EXCEL_MIGRATION_STUDENTS
                : FileStorageService.FileCategory.EXCEL_MIGRATION;
        FileStorageService.getInstance().validateBytes(fileName, xlsxBytes, cat);

        List<ExcelReportUtil.ExcelRowData> rows = ExcelReportUtil.readFirstSheetRows(xlsxBytes, cat.getMaxRows());
        if (rows.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tệp Excel Migration Bước " + stepNumber + " không có dữ liệu.");
        }

        int successRows = 0;
        List<ExcelReportUtil.ImportErrorRow> errorRows = new ArrayList<>();

        for (ExcelReportUtil.ExcelRowData row : rows) {
            try {
                DataSourceProvider.inTransaction(conn -> {
                    executeSingleMigrationRow(conn, stepNumber, nienKhoa, row);
                    return null;
                });
                successRows++;
            } catch (AppException ex) {
                errorRows.add(new ExcelReportUtil.ImportErrorRow(
                        row.getExcelRowNumber(), row.get(0), row.get(1), ex.getCode(), ex.getMessage()));
            } catch (Exception ex) {
                errorRows.add(new ExcelReportUtil.ImportErrorRow(
                        row.getExcelRowNumber(), row.get(0), row.get(1), ErrorCodes.ERR_VAL_001.getCode(), ex.getMessage()));
            }
        }

        String errorReportGuid = null;
        String errorReportUrl = null;
        if (!errorRows.isEmpty()) {
            byte[] errBytes = ExcelReportUtil.buildErrorReportXlsx("Migration Bước " + stepNumber, errorRows);
            FileStorageService.StoredFile stored = FileStorageService.getInstance()
                    .storeGeneratedReport(errBytes, "BaoCaoDongLoi_Migration_B" + stepNumber + ".xlsx", actor.getMaTaiKhoan());
            errorReportGuid = stored.getGuidFileName();
            errorReportUrl = "/api/v1/files/" + errorReportGuid;
        }

        String statusText = "Đã nạp (" + (nienKhoa == null || nienKhoa.isBlank() ? "Toàn khóa" : nienKhoa.trim())
                + ") – " + successRows + "/" + rows.size() + " dòng hợp lệ";

        Map<String, Object> auditPayload = new LinkedHashMap<>();
        auditPayload.put("stepNumber", stepNumber);
        auditPayload.put("nienKhoa", nienKhoa);
        auditPayload.put("fileName", fileName);
        auditPayload.put("totalRows", rows.size());
        auditPayload.put("successRows", successRows);
        auditPayload.put("errorRows", errorRows.size());
        auditPayload.put("statusText", statusText);

        AuditLogDao.getInstance().insertAutoCommit(
                actor.getMaTaiKhoan(), null,
                "Nạp dữ liệu Migration Bước " + stepNumber, TABLE_MIG, "STEP_" + stepNumber,
                null, auditPayload, "Partial Commit BR-25: " + STEP_NAMES[stepNumber]
        );

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("stepNumber", stepNumber);
        res.put("name", STEP_NAMES[stepNumber]);
        res.put("owner", STEP_OWNERS[stepNumber]);
        res.put("ownerRole", STEP_OWNER_ROLES[stepNumber]);
        res.put("nienKhoa", nienKhoa);
        res.put("fileName", fileName);
        res.put("lastImportedFile", fileName);
        res.put("totalRows", rows.size());
        res.put("loadedRecords", successRows);
        res.put("successRows", successRows);
        res.put("errorRows", errorRows.size());
        res.put("status", statusText);
        res.put("errorReportFileGuid", errorReportGuid);
        res.put("errorReportFileUrl", errorReportUrl);
        res.put("errors", errorRows.stream().map(ExcelReportUtil.ImportErrorRow::toMap).collect(Collectors.toList()));
        return res;
    }

    /**
     * JSON-mode fallback for API-020 when invoked by Portal 2 Admin MVC BFF metadata payload.
     */
    public Map<String, Object> recordStepImportMetadata(AuthPrincipal actor, int stepNumber,
                                                        String nienKhoa, String fileName, int rowCount) throws Exception {
        assertNotLocked(actor, "IMPORT_STEP_" + stepNumber);
        validateStepNumberAndOrder(stepNumber);
        if (fileName == null || !fileName.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw AppException.of(ErrorCodes.ERR_FILE_001, "Tệp dữ liệu Migration bắt buộc có định dạng .xlsx (OOXML).");
        }
        int safeCount = Math.max(0, rowCount);
        String statusText = "Đã nạp (" + (nienKhoa == null || nienKhoa.isBlank() ? "Toàn khóa" : nienKhoa.trim()) + ") – Hợp lệ";

        Map<String, Object> auditPayload = new LinkedHashMap<>();
        auditPayload.put("stepNumber", stepNumber);
        auditPayload.put("nienKhoa", nienKhoa);
        auditPayload.put("fileName", fileName);
        auditPayload.put("totalRows", safeCount);
        auditPayload.put("successRows", safeCount);
        auditPayload.put("errorRows", 0);
        auditPayload.put("statusText", statusText);

        AuditLogDao.getInstance().insertAutoCommit(
                actor.getMaTaiKhoan(), null,
                "Nạp dữ liệu Migration Bước " + stepNumber, TABLE_MIG, "STEP_" + stepNumber,
                null, auditPayload, "Nạp dữ liệu Migration Bước " + stepNumber + " (BR-25)."
        );

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("stepNumber", stepNumber);
        res.put("name", STEP_NAMES[stepNumber]);
        res.put("owner", STEP_OWNERS[stepNumber]);
        res.put("ownerRole", STEP_OWNER_ROLES[stepNumber]);
        res.put("loadedRecords", safeCount);
        res.put("lastImportedFile", fileName);
        res.put("status", statusText);
        return res;
    }

    /**
     * API-021: POST /api/v1/migration/recalculate-cpa (Recalculates TinChiTichLuy & CPA_ToanKhoa per BR-14).
     */
    public Map<String, Object> recalculateCpa(AuthPrincipal actor) throws Exception {
        assertNotLocked(actor, "RECALCULATE_CPA");

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> summary = MigrationDao.getInstance().recalculateAllStudentsCpa(conn);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Recalculate CPA & Tín chỉ tích lũy", TABLE_MIG, RECORD_RECALC,
                    null, Map.of("totalStudentsInDb", summary.get("totalStudentsInDb"),
                            "recalculatedStudents", summary.get("recalculatedStudents")),
                    "Tính lại toàn bộ CPA_ToanKhoa (MAX DiemHe4) và TinChiTichLuy đối soát Go-live (BR-14 / BR-25 / API-021).");
            return summary;
        });
    }

    /**
     * TP.ĐT approval step before IT permanently locks Migration (requires MIG_APPROVE).
     */
    public Map<String, Object> approveMigration(AuthPrincipal actor, String soBienBanRaw) throws Exception {
        assertNotLocked(actor, "APPROVE_MIGRATION");
        if (soBienBanRaw == null || soBienBanRaw.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng nhập Số biên bản nghiệm thu giữa P.ĐT, Kế toán và CTSV.");
        }
        String soBienBan = soBienBanRaw.trim();
        AuditLogDao.getInstance().insertAutoCommit(
                actor.getMaTaiKhoan(), actor.getMaTaiKhoan(),
                "TP.ĐT nghiệm thu Migration 6 bước", TABLE_MIG, RECORD_APPROVE,
                null, Map.of("approved", true, "soBienBan", soBienBan),
                "Trưởng Phòng Đào tạo xác nhận nghiệm thu đối soát CPA Go-live (BR-25)."
        );
        return Map.of("approved", true, "soBienBanNghiemThu", soBienBan);
    }

    /**
     * API-022: POST /api/v1/migration/lock (Permanent lock persisted in AUDIT_LOG; all future calls -> 403 ERR-MIG-001).
     */
    public Map<String, Object> lockMigrationPermanently(AuthPrincipal actor, String soBienBanRaw) throws Exception {
        if (isLocked()) {
            throw AppException.of(ErrorCodes.ERR_MIG_001);
        }
        if (soBienBanRaw == null || soBienBanRaw.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Vui lòng nhập Số biên bản nghiệm thu (soBienBanNghiemThu) trước khi khóa công cụ Migration.");
        }
        String soBienBan = soBienBanRaw.trim();
        AuditLogDao.getInstance().insertAutoCommit(
                actor.getMaTaiKhoan(), null,
                "Khóa vĩnh viễn công cụ Migration", TABLE_MIG, RECORD_LOCK,
                Map.of("migrationLocked", false),
                Map.of("migrationLocked", true, "soBienBan", soBienBan),
                "Quản trị viên IT khóa vĩnh viễn công cụ chuyển đổi dữ liệu sau Go-live theo biên bản " + soBienBan + " (BR-25 / API-022)."
        );
        lockedCache.set(true);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("migrationLocked", true);
        out.put("soBienBanNghiemThu", soBienBan);
        return out;
    }

    private void validateStepNumberAndOrder(int stepNumber) throws Exception {
        if (stepNumber < 1 || stepNumber > 6) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Số bước Migration chỉ hợp lệ từ Bước 1 đến Bước 6.");
        }
        if (stepNumber > 1) {
            boolean prevDone = AuditLogDao.getInstance().existsByTableAndRecord(TABLE_MIG, "STEP_" + (stepNumber - 1));
            if (!prevDone) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Không được nạp nhảy cóc! Vui lòng hoàn tất nạp Bước " + (stepNumber - 1)
                                + " (" + STEP_NAMES[stepNumber - 1] + ") trước khi thực hiện Bước " + stepNumber + " (BR-25).");
            }
        }
    }

    private static final BigDecimal MAX_HE_SO_HOC_PHI = new BigDecimal("9.99");
    private static final Locale VI_LOCALE = Locale.forLanguageTag("vi-VN");

    /**
     * Parsed and validated representation of a Migration Step 1 Excel row (columns 0..13),
     * backward-compatible with legacy 6-column spreadsheets (columns 0..5).
     */
    public static final class Step1CurriculumRow {
        private final String maCTK;
        private final String maNganh;
        private final String nienKhoa;
        private final String maMonHoc;
        private final int soTinChi;
        private final String tenMonHoc;
        private final int hocKyDuKien;
        private final String loaiHocPhan;
        private final int soTietLT;
        private final int soTietTH;
        private final BigDecimal heSoHocPhi;
        private final String tyTrongQtGkCk;
        private final boolean coTienQuyetKL;
        private final boolean coMonThayTheTN;

        public Step1CurriculumRow(String maCTK, String maNganh, String nienKhoa,
                                  String maMonHoc, int soTinChi, String tenMonHoc,
                                  int hocKyDuKien, String loaiHocPhan,
                                  int soTietLT, int soTietTH,
                                  BigDecimal heSoHocPhi, String tyTrongQtGkCk,
                                  boolean coTienQuyetKL, boolean coMonThayTheTN) {
            this.maCTK = maCTK;
            this.maNganh = maNganh;
            this.nienKhoa = nienKhoa;
            this.maMonHoc = maMonHoc;
            this.soTinChi = soTinChi;
            this.tenMonHoc = tenMonHoc;
            this.hocKyDuKien = hocKyDuKien;
            this.loaiHocPhan = loaiHocPhan;
            this.soTietLT = soTietLT;
            this.soTietTH = soTietTH;
            this.heSoHocPhi = heSoHocPhi;
            this.tyTrongQtGkCk = tyTrongQtGkCk;
            this.coTienQuyetKL = coTienQuyetKL;
            this.coMonThayTheTN = coMonThayTheTN;
        }

        public String getMaCTK() { return maCTK; }
        public String getMaNganh() { return maNganh; }
        public String getNienKhoa() { return nienKhoa; }
        public String getMaMonHoc() { return maMonHoc; }
        public int getSoTinChi() { return soTinChi; }
        public String getTenMonHoc() { return tenMonHoc; }
        public int getHocKyDuKien() { return hocKyDuKien; }
        public String getLoaiHocPhan() { return loaiHocPhan; }
        public int getSoTietLT() { return soTietLT; }
        public int getSoTietTH() { return soTietTH; }
        public BigDecimal getHeSoHocPhi() { return heSoHocPhi; }
        public String getTyTrongQtGkCk() { return tyTrongQtGkCk; }
        public boolean isCoTienQuyetKL() { return coTienQuyetKL; }
        public boolean isCoMonThayTheTN() { return coMonThayTheTN; }
    }

    /**
     * Parses and validates Migration Step 1 columns 0..13 (with 100% backward compatibility for 6-column files).
     */
    public static Step1CurriculumRow parseStep1Row(ExcelReportUtil.ExcelRowData row, String defaultNienKhoa) {
        // Columns 0..5: MaCTK | MaNganh | NienKhoa | MaMonHoc | SoTinChi | [TenMonHoc]
        // Columns 6..13: [HocKyDuKien] | [LoaiHocPhan] | [SoTietLT] | [SoTietTH] | [HeSoHocPhi] | [TyTrongQT_GK_CK] | [CoTienQuyetKL] | [CoMonThayTheTN]
        String maCTK = reqCol(row, 0, "MaCTK").toUpperCase(Locale.ROOT);
        String maNganh = reqCol(row, 1, "MaNganh").toUpperCase(Locale.ROOT);
        String nkFallback = (defaultNienKhoa == null || defaultNienKhoa.isBlank()) ? "D23" : defaultNienKhoa.trim();
        String nk = row.get(2).isEmpty() ? nkFallback : row.get(2);
        String maMon = reqCol(row, 3, "MaMonHoc").toUpperCase(Locale.ROOT);
        int soTC = parseStep1SoTinChi(row.get(4));
        String tenMon = row.get(5);

        int hocKyDuKien = parseStep1HocKyDuKien(row.get(6));
        String loaiHocPhan = parseStep1LoaiHocPhan(row.get(7));

        String rawLt = row.get(8);
        String rawTh = row.get(9);
        int soTietLT;
        int soTietTH;
        if (rawLt.isEmpty() && rawTh.isEmpty()) {
            soTietLT = soTC * 15;
            soTietTH = 0;
        } else {
            soTietLT = rawLt.isEmpty() ? 0 : parseStep1NonNegativeInt(rawLt, "SoTietLT");
            soTietTH = rawTh.isEmpty() ? 0 : parseStep1NonNegativeInt(rawTh, "SoTietTH");
            if (soTietLT + soTietTH <= 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Tổng số tiết lý thuyết và thực hành (SoTietLT + SoTietTH) phải lớn hơn 0 (CK_MON_HOC_SoTiet).");
            }
        }

        BigDecimal heSoHocPhi = parseStep1HeSoHocPhi(row.get(10));
        String tyTrongQtGkCk = parseStep1Weights(row.get(11));
        boolean coTienQuyetKL = parseStep1BooleanFlag(row.get(12), "CoTienQuyetKL");
        boolean coMonThayTheTN = parseStep1BooleanFlag(row.get(13), "CoMonThayTheTN");

        return new Step1CurriculumRow(
                maCTK, maNganh, nk, maMon, soTC, tenMon,
                hocKyDuKien, loaiHocPhan, soTietLT, soTietTH,
                heSoHocPhi, tyTrongQtGkCk, coTienQuyetKL, coMonThayTheTN
        );
    }

    private void executeSingleMigrationRow(java.sql.Connection conn, int step, String nienKhoa,
                                           ExcelReportUtil.ExcelRowData row) throws Exception {
        switch (step) {
            case 1: {
                // Template (0..13): MaCTK | MaNganh | NienKhoa | MaMonHoc | SoTinChi | [TenMonHoc]
                //                 | [HocKyDuKien] | [LoaiHocPhan] | [SoTietLT] | [SoTietTH]
                //                 | [HeSoHocPhi] | [TyTrongQT_GK_CK] | [CoTienQuyetKL] | [CoMonThayTheTN]
                Step1CurriculumRow item = parseStep1Row(row, nienKhoa);
                MigrationDao.getInstance().upsertStep1CurriculumItem(
                        conn,
                        item.getMaCTK(),
                        item.getMaNganh(),
                        item.getNienKhoa(),
                        item.getMaMonHoc(),
                        item.getSoTinChi(),
                        item.getTenMonHoc(),
                        item.getHocKyDuKien(),
                        item.getLoaiHocPhan(),
                        item.getSoTietLT(),
                        item.getSoTietTH(),
                        item.getHeSoHocPhi(),
                        item.getTyTrongQtGkCk(),
                        item.isCoTienQuyetKL(),
                        item.isCoMonThayTheTN()
                );
                break;
            }
            case 2: {
                // Template: MaSV | HoTen | EmailTruong | MaLopHC | MaCTK | TrangThaiHocVu | [NgaySinh] | [SoCCCD] | [SoLanCanhBao] | [CoCBKyTruoc]
                String maSV = reqCol(row, 0, "MaSV").toUpperCase(Locale.ROOT);
                String hoTen = reqCol(row, 1, "HoTen");
                String email = reqCol(row, 2, "EmailTruong").toLowerCase(Locale.ROOT);
                if (!ValidationUtil.isValidSchoolEmail(email)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Email sinh viên [" + email + "] không hợp lệ (@stu.edu.vn).");
                }
                String maLopHC = reqCol(row, 3, "MaLopHC").toUpperCase(Locale.ROOT);
                String maCTK = reqCol(row, 4, "MaCTK").toUpperCase(Locale.ROOT);
                String trangThai = row.get(5).isEmpty() ? "Đang học" : row.get(5);
                LocalDate ngaySinh = row.get(6).isEmpty()
                        ? LocalDate.of(2005, 1, 1)
                        : ValidationUtil.parseIsoDateOrThrow(row.get(6), "NgaySinh");
                String cccd = row.get(7).isEmpty() ? synthesizeDeterministicCccd(maSV) : row.get(7);
                if (!ValidationUtil.isValidCccd(cccd)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Số CCCD [" + cccd + "] phải gồm đúng 12 chữ số (VAL-04).");
                }
                int soLanCB = parseNonNegInt(row.get(8), 0);
                boolean coCBKyTruoc = "1".equals(row.get(9)) || "true".equalsIgnoreCase(row.get(9));
                MigrationDao.getInstance().upsertStep2Student(
                        conn, maSV, hoTen, email, maLopHC, maCTK, trangThai, ngaySinh, cccd, soLanCB, coCBKyTruoc
                );
                break;
            }
            case 3: {
                // Template: MaSV | MaHocKy | MaMonHoc | DiemQT | DiemGK | DiemCK | [DiemTongKet]
                String maSV = reqCol(row, 0, "MaSV").toUpperCase(Locale.ROOT);
                String maHK = reqCol(row, 1, "MaHocKy").toUpperCase(Locale.ROOT);
                String maMon = reqCol(row, 2, "MaMonHoc").toUpperCase(Locale.ROOT);
                BigDecimal qt = parseScore(row.get(3), "DiemQT", true);
                BigDecimal gk = parseScore(row.get(4), "DiemGK", true);
                BigDecimal ck = parseScore(row.get(5), "DiemCK", true);
                BigDecimal tk = row.get(6).isEmpty() ? null : parseScore(row.get(6), "DiemTongKet", false);
                MigrationDao.getInstance().upsertStep3HistoricalGrade(conn, maSV, maHK, maMon, qt, gk, ck, tk);
                break;
            }
            case 4: {
                // Template: MaSV | MaHocKy | DiemDRL_Chot | SoNgayCTXH_TichLuy
                String maSV = reqCol(row, 0, "MaSV").toUpperCase(Locale.ROOT);
                String maHK = reqCol(row, 1, "MaHocKy").toUpperCase(Locale.ROOT);
                int drl = parseNonNegInt(reqCol(row, 2, "DiemDRL_Chot"), 70);
                if (drl < 0 || drl > 100) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm rèn luyện phải nằm trong [0..100] (VAL-07).");
                }
                BigDecimal ctxh = row.get(3).isEmpty() ? null : new BigDecimal(row.get(3));
                MigrationDao.getInstance().upsertStep4DrlAndCtxh(conn, maSV, maHK, drl, ctxh);
                break;
            }
            case 5: {
                // Template: MaSV | MaLoaiCC | SoHieu | KetQua | TrangThai | [NgayCap]
                String maSV = reqCol(row, 0, "MaSV").toUpperCase(Locale.ROOT);
                String maLoaiCC = reqCol(row, 1, "MaLoaiCC").toUpperCase(Locale.ROOT);
                String soHieu = reqCol(row, 2, "SoHieu");
                String ketQua = row.get(3);
                String trangThai = row.get(4);
                LocalDate ngayCap = row.get(5).isEmpty() ? null : ValidationUtil.parseIsoDateOrThrow(row.get(5), "NgayCap");
                MigrationDao.getInstance().insertStep5Certificate(conn, maSV, maLoaiCC, soHieu, ketQua, trangThai, ngayCap);
                break;
            }
            case 6: {
                // Template: MaSV | MaHocKy | SoTienNoTon | [KhauTruKyTruoc]
                String maSV = reqCol(row, 0, "MaSV").toUpperCase(Locale.ROOT);
                String maHK = reqCol(row, 1, "MaHocKy").toUpperCase(Locale.ROOT);
                BigDecimal noTon = new BigDecimal(reqCol(row, 2, "SoTienNoTon").replace(",", ""));
                BigDecimal khauTru = (row.get(3).isEmpty() || !row.get(3).matches("^[0-9.,]+$"))
                        ? BigDecimal.ZERO
                        : new BigDecimal(row.get(3).replace(",", ""));
                MigrationDao.getInstance().upsertStep6DebtBalance(conn, maSV, maHK, noTon, khauTru);
                break;
            }
            default:
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Bước Migration không hợp lệ.");
        }
    }

    private static String reqCol(ExcelReportUtil.ExcelRowData row, int idx, String colName) {
        String v = row.get(idx);
        if (v.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu giá trị bắt buộc tại cột [" + colName + "].");
        }
        return v;
    }

    private static BigDecimal parseScore(String raw, String field, boolean required) {
        if (raw == null || raw.isBlank()) {
            if (required) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu điểm [" + field + "].");
            }
            return null;
        }
        try {
            BigDecimal val = new BigDecimal(raw.trim().replace(',', '.'));
            if (!ValidationUtil.isValidScoreRange(val)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm [" + field + "] phải nằm trong [0.00..10.00] (VAL-05).");
            }
            return val;
        } catch (NumberFormatException e) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm [" + field + "] không đúng định dạng số.");
        }
    }

    private static int parseStep1SoTinChi(String raw) {
        if (raw == null || raw.isBlank()) {
            return 3;
        }
        try {
            int n = Integer.parseInt(raw.trim());
            if (n <= 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Số tín chỉ [SoTinChi] phải là số nguyên dương (> 0), giá trị nhận được: [" + raw.trim() + "].");
            }
            return n;
        } catch (NumberFormatException e) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Số tín chỉ [SoTinChi] phải là số nguyên dương (> 0), giá trị nhận được: [" + raw.trim() + "].");
        }
    }

    private static int parseStep1HocKyDuKien(String raw) {
        if (raw == null || raw.isBlank()) {
            return 1;
        }
        try {
            int hk = Integer.parseInt(raw.trim());
            if (hk < 1 || hk > 12) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Học kỳ dự kiến [HocKyDuKien] phải là số nguyên trong khoảng [1..12], giá trị nhận được: [" + raw.trim() + "].");
            }
            return hk;
        } catch (NumberFormatException e) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Học kỳ dự kiến [HocKyDuKien] phải là số nguyên trong khoảng [1..12], giá trị nhận được: [" + raw.trim() + "].");
        }
    }

    private static String parseStep1LoaiHocPhan(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Bắt buộc";
        }
        String normalized = Normalizer.normalize(raw.trim().replaceAll("\\s+", " "), Normalizer.Form.NFC)
                .toLowerCase(VI_LOCALE);
        if ("bắt buộc".equals(normalized)) {
            return "Bắt buộc";
        }
        if ("tự chọn".equals(normalized)) {
            return "Tự chọn";
        }
        throw AppException.of(ErrorCodes.ERR_VAL_001,
                "Loại học phần [LoaiHocPhan] chỉ chấp nhận 'Bắt buộc' hoặc 'Tự chọn', giá trị nhận được: [" + raw.trim() + "].");
    }

    private static int parseStep1NonNegativeInt(String raw, String colName) {
        try {
            int n = Integer.parseInt(raw.trim());
            if (n < 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Cột [" + colName + "] phải là số nguyên >= 0, giá trị nhận được: [" + raw.trim() + "].");
            }
            return n;
        } catch (NumberFormatException e) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Cột [" + colName + "] phải là số nguyên >= 0, giá trị nhận được: [" + raw.trim() + "].");
        }
    }

    private static BigDecimal parseStep1HeSoHocPhi(String raw) {
        if (raw == null || raw.isBlank()) {
            return new BigDecimal("1.00");
        }
        String normalized = raw.trim().replace(',', '.');
        try {
            BigDecimal val = new BigDecimal(normalized);
            if (val.compareTo(BigDecimal.ONE) < 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Hệ số học phí [HeSoHocPhi] phải >= 1.00, giá trị nhận được: [" + raw.trim() + "].");
            }
            if (val.compareTo(MAX_HE_SO_HOC_PHI) > 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Hệ số học phí [HeSoHocPhi] không được vượt quá 9.99 (DECIMAL(3,2)), giá trị nhận được: [" + raw.trim() + "].");
            }
            return val.setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Hệ số học phí [HeSoHocPhi] không đúng định dạng số thập phân >= 1.00, giá trị nhận được: [" + raw.trim() + "].");
        }
    }

    private static String parseStep1Weights(String raw) {
        if (raw == null || raw.isBlank()) {
            return "20-30-50";
        }
        GradeCalculationUtil.GradeWeights weights = GradeCalculationUtil.parseWeights(raw.trim());
        return weights.getQt() + "-" + weights.getGk() + "-" + weights.getCk();
    }

    private static boolean parseStep1BooleanFlag(String raw, String colName) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if ("1".equals(normalized) || "true".equals(normalized)) {
            return true;
        }
        if ("0".equals(normalized) || "false".equals(normalized)) {
            return false;
        }
        throw AppException.of(ErrorCodes.ERR_VAL_001,
                "Cột [" + colName + "] chỉ chấp nhận 0, 1, true hoặc false, giá trị nhận được: [" + raw.trim() + "].");
    }

    private static int parseNonNegInt(String raw, int fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            int n = Integer.parseInt(raw.trim());
            return Math.max(0, n);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String synthesizeDeterministicCccd(String maSV) {
        String digits = maSV.replaceAll("[^0-9]", "");
        if (digits.length() >= 8) {
            return "0792" + digits.substring(digits.length() - 8);
        }
        return String.format(Locale.ROOT, "0792%08d", Math.abs(maSV.hashCode()) % 100_000_000);
    }

    private static Map<String, Object> parseJsonSafe(String json) {
        try {
            return JsonUtil.fromJsonToMap(json);
        } catch (Exception e) {
            return Map.of();
        }
    }
}
