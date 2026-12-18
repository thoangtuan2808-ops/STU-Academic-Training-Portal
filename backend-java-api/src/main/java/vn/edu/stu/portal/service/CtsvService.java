package vn.edu.stu.portal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ExcelReportUtil;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.CtsvDao;
import vn.edu.stu.portal.dao.StudentDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Business service for Module 7 Part A: CTSV Discipline (Floor 70, SHCD/Health Check, Residence VNeID),
 * Social Work Activities (CTXH / BR-19), 3-Level DRL (BR-17, BR-18, VAL-07, BM-CTSV-01),
 * and overdue Level-1 Auto-Transition Background Job (UC-38..UC-39 | API-090..API-095).
 */
public class CtsvService {

    private static final Logger LOG = LoggerFactory.getLogger(CtsvService.class);
    private static final Set<String> EDITABLE_LEVEL1_STATUSES = Set.of(
            "Khởi tạo sàn 70đ", "SV đang chấm", "Sinh viên đang chấm"
    );
    private static final BigDecimal MIN_CTXH_ACTIVITY = new BigDecimal("0.5");
    private static final BigDecimal MAX_CTXH_ACTIVITY = new BigDecimal("2.0");

    private static volatile CtsvService instance;

    public static CtsvService getInstance() {
        if (instance == null) {
            synchronized (CtsvService.class) {
                if (instance == null) {
                    instance = new CtsvService();
                }
            }
        }
        return instance;
    }

    // ==================== Overview, Period Config & Floor 70 Init ====================

    public Map<String, Object> getCtsvOverview(String maHocKyParam) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            String maHK = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHocKyParam);
            if (maHK == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ đang hoạt động.");
            }
            Map<String, Object> periodConfig = buildDrlPeriodConfigMap(conn, maHK);
            List<Map<String, Object>> forms = CtsvDao.getInstance().listDrlForms(conn, maHK, null, null, null);
            List<Map<String, Object>> bhytQueue = CtsvDao.getInstance().listBhytQueue(conn, maHK);
            List<Map<String, Object>> policyExemptions = CtsvDao.getInstance().listPolicyExemptionsForOverview(conn, maHK);
            List<Map<String, Object>> activities = CtsvDao.getInstance().listActivities(conn, maHK, null);

            Map<String, Object> vm = new LinkedHashMap<>();
            vm.put("maHocKy", maHK);
            vm.put("periodConfig", periodConfig);
            vm.put("disciplineList", forms);
            vm.put("drlQueue", forms);
            vm.put("bhytQueue", bhytQueue);
            vm.put("policyExemptions", policyExemptions);
            vm.put("activities", activities);
            return vm;
        }
    }

    public Map<String, Object> getDrlPeriodConfig(String maHocKyRaw) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            String maHK = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHocKyRaw);
            if (maHK == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHocKyRaw + "].");
            }
            return buildDrlPeriodConfigMap(conn, maHK);
        }
    }

    public Map<String, Object> saveDrlPeriodConfig(AuthPrincipal actor, String maHocKyRaw,
                                                   String hanCuTruRaw, String hanCap1Raw,
                                                   String hanCap2Raw, String hanCap3Raw) throws Exception {
        String maHK = req(maHocKyRaw, "maHocKy").toUpperCase(Locale.ROOT);
        LocalDate hanCuTru = parseOptionalDate(hanCuTruRaw, "hanCuTru");
        LocalDate hanCap1 = parseOptionalDate(hanCap1Raw, "hanCap1SV");
        LocalDate hanCap2 = parseOptionalDate(hanCap2Raw, "hanCap2CVHT");
        LocalDate hanCap3 = parseOptionalDate(hanCap3Raw, "hanCap3CTSV");

        if (hanCap1 != null && hanCap2 != null && hanCap2.isBefore(hanCap1)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Hạn duyệt Cấp 2 (CVHT) không được sớm hơn hạn tự chấm Cấp 1 (SV).");
        }
        if (hanCap2 != null && hanCap3 != null && hanCap3.isBefore(hanCap2)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Hạn chốt Cấp 3 (CTSV) không được sớm hơn hạn duyệt Cấp 2 (CVHT).");
        }
        if (hanCap1 != null && hanCap3 != null && hanCap3.isBefore(hanCap1)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Hạn chốt Cấp 3 (CTSV) không được sớm hơn hạn tự chấm Cấp 1 (SV).");
        }

        return DataSourceProvider.inTransaction(conn -> {
            String resolved = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHK);
            if (resolved == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHK + "].");
            }
            String existingRaw = CtsvDao.getInstance().loadMocDkhpDrlJson(conn, resolved);
            Map<String, Object> merged = CtsvDao.parseJsonMap(existingRaw);
            if (hanCuTru != null) merged.put("hanCuTru", TimeUtil.DATE_FORMATTER.format(hanCuTru));
            if (hanCap1 != null) merged.put("hanCap1SV", TimeUtil.DATE_FORMATTER.format(hanCap1));
            if (hanCap2 != null) merged.put("hanCap2CVHT", TimeUtil.DATE_FORMATTER.format(hanCap2));
            if (hanCap3 != null) merged.put("hanCap3CTSV", TimeUtil.DATE_FORMATTER.format(hanCap3));

            String updatedJson = JsonUtil.toJson(merged);
            CtsvDao.getInstance().updateMocDkhpDrlJson(conn, resolved, updatedJson);

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cấu hình hạn Cư trú & 3 cấp ĐRL", "NAM_HOC_HOC_KY", resolved,
                    existingRaw, updatedJson, "Cập nhật mốc thời gian Cư trú và 3 cấp ĐRL trên MocDKHP_DRL_JSON (UC-38).");
            return buildDrlPeriodConfigMap(conn, resolved);
        });
    }

    /**
     * Batch initializes PHIEU_DIEM_REN_LUYEN with 70-point floor for active students (anti-duplicate UNIQUE(MaSV, MaHocKy)).
     */
    public Map<String, Object> initFloor70(AuthPrincipal actor, String maHocKyRaw, boolean openLevel1Immediately)
            throws Exception {
        return DataSourceProvider.inTransaction(conn -> {
            String maHK = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHocKyRaw);
            if (maHK == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHocKyRaw + "].");
            }
            int beforeCount = CtsvDao.getInstance().countDrlFormsInSemester(conn, maHK);
            String initStatus = openLevel1Immediately ? "Sinh viên đang chấm" : "Khởi tạo sàn 70đ";
            int inserted = CtsvDao.getInstance().batchInitFloor70(conn, maHK, initStatus);
            int totalAfter = CtsvDao.getInstance().countDrlFormsInSemester(conn, maHK);

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Khởi tạo lô Phiếu ĐRL sàn 70đ", "PHIEU_DIEM_REN_LUYEN", maHK,
                    Map.of("existingForms", beforeCount),
                    Map.of("insertedForms", inserted, "totalForms", totalAfter, "diemSan", 70, "trangThaiDRL", initStatus),
                    "Khởi tạo điểm sàn 70đ đầu kỳ chống trùng UNIQUE(MaSV, MaHocKy) (UC-38 / BR-17).");

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("maHocKy", maHK);
            res.put("diemSan", 70);
            res.put("insertedCount", inserted);
            res.put("existingCount", beforeCount);
            res.put("totalForms", totalAfter);
            res.put("trangThaiDRL", initStatus);
            return res;
        });
    }

    // ==================== API-090: Import SHCD (-10) & Health Check (-5) Excel (Partial Commit) ====================

    public Map<String, Object> importDisciplineExcel(AuthPrincipal actor, String maHocKyRaw,
                                                     String fileName, byte[] xlsxBytes) throws Exception {
        FileStorageService.getInstance().validateBytes(fileName, xlsxBytes, FileStorageService.FileCategory.EXCEL_DISCIPLINE);
        List<ExcelReportUtil.ExcelRowData> excelRows = ExcelReportUtil.readFirstSheetRows(
                xlsxBytes, FileStorageService.FileCategory.EXCEL_DISCIPLINE.getMaxRows());

        List<Map<String, Object>> normalized = new ArrayList<>(excelRows.size());
        for (ExcelReportUtil.ExcelRowData r : excelRows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("rowNumber", r.getExcelRowNumber());
            m.put("maSV", r.get(0));
            m.put("kqSHCD", r.get(1));
            m.put("kqKhamSK", r.get(2));
            normalized.add(m);
        }
        return importDisciplineRowsPartialCommit(actor, maHocKyRaw, fileName, normalized);
    }

    public Map<String, Object> importDisciplineRowsPartialCommit(AuthPrincipal actor, String maHocKyRaw,
                                                                 String fileName, List<Map<String, Object>> rows)
            throws Exception {
        if (rows == null || rows.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tệp dữ liệu SHCD & Khám sức khỏe không có dòng dữ liệu nào.");
        }
        if (rows.size() > FileStorageService.FileCategory.EXCEL_DISCIPLINE.getMaxRows()) {
            throw AppException.of(ErrorCodes.ERR_FILE_002,
                    "Vượt giới hạn tối đa 5.000 dòng/lần nạp kết quả SHCD & Khám SK (VAL-11).");
        }

        String resolvedHk;
        LocalDate hanCuTru;
        try (Connection conn = DataSourceProvider.getConnection()) {
            resolvedHk = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHocKyRaw);
            if (resolvedHk == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHocKyRaw + "].");
            }
            Map<String, Object> cfg = CtsvDao.parseJsonMap(CtsvDao.getInstance().loadMocDkhpDrlJson(conn, resolvedHk));
            hanCuTru = parseDateQuiet(strObj(cfg.get("hanCuTru")));
        }

        final String maHK = resolvedHk;
        final boolean residenceDeadlinePassed = hanCuTru != null && TimeUtil.today().isAfter(hanCuTru);
        List<ExcelReportUtil.ImportErrorRow> errors = new ArrayList<>();
        int successRows = 0;

        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> r = rows.get(i);
            int rowNum = r.get("rowNumber") instanceof Number ? ((Number) r.get("rowNumber")).intValue() : (i + 2);
            String maSV = strObj(r.get("maSV"), r.get("Item1"), r.get("item1")).toUpperCase(Locale.ROOT);
            if (maSV.isEmpty() || !ValidationUtil.isValidMaSVFormat(maSV)) {
                errors.add(new ExcelReportUtil.ImportErrorRow(rowNum, maSV, maHK,
                        ErrorCodes.ERR_VAL_001.getCode(), "Mã sinh viên trống hoặc sai định dạng (VAL-17)."));
                continue;
            }
            Boolean kqShcd = parsePassFailFlag(firstNonNull(r.get("kqSHCD"), r.get("shcd"), r.get("Item2"), r.get("item2")));
            Boolean kqSk = parsePassFailFlag(firstNonNull(r.get("kqKhamSK"), r.get("khamSk"), r.get("Item3"), r.get("item3")));
            if (kqShcd == null || kqSk == null) {
                errors.add(new ExcelReportUtil.ImportErrorRow(rowNum, maSV, maHK,
                        ErrorCodes.ERR_VAL_001.getCode(), "Giá trị kết quả SHCD / Khám SK không hợp lệ (chỉ nhận Đạt / Không đạt / 1 / 0)."));
                continue;
            }

            try {
                DataSourceProvider.inTransaction(conn -> {
                    Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
                    if (sv == null) {
                        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Sinh viên [" + maSV + "] chưa tồn tại trong hệ thống.");
                    }
                    if ("Đã tốt nghiệp".equals(sv.get("trangThaiHocVu"))) {
                        throw AppException.of(ErrorCodes.ERR_GRAD_002);
                    }
                    long maPhieu = CtsvDao.getInstance().ensureDrlFormExists(conn, maSV, maHK);
                    Map<String, Object> drl = CtsvDao.getInstance().findDrlById(conn, maPhieu);
                    if ("Đã chốt cấp Trường".equals(drl.get("trangThaiDRL"))) {
                        throw new AppException(409, ErrorCodes.ERR_CTSV_001.getCode(),
                                "Phiếu ĐRL đã chốt cấp Trường, không thể ghi đè kết quả SHCD/Khám SK.");
                    }
                    boolean daKhaiBaoCuTru = Boolean.TRUE.equals(drl.get("daKhaiBaoCuTru"));
                    int prevTru = ((Number) drl.get("diemTruMuc2")).intValue();
                    boolean prevHadResidencePenalty = !daKhaiBaoCuTru && (residenceDeadlinePassed || prevTru >= 10 && prevTru % 10 == 0 && Boolean.TRUE.equals(drl.get("kqSHCD")));
                    boolean applyResidencePenalty = !daKhaiBaoCuTru && (residenceDeadlinePassed || prevHadResidencePenalty);
                    // BR-17: ONLY SHCD (-10), Health Check (-5), Residence (-10) — NEVER tuition/BHYT!
                    int diemTruMuc2 = DrlAndEvaluationUtil.calculateDiemTruMuc2(kqShcd, kqSk, applyResidencePenalty);
                    CtsvDao.getInstance().updateDisciplineResult(conn, maPhieu, kqShcd, kqSk, diemTruMuc2);
                    return null;
                });
                successRows++;
            } catch (AppException ex) {
                errors.add(new ExcelReportUtil.ImportErrorRow(rowNum, maSV, maHK, ex.getCode(), ex.getMessage()));
            } catch (Exception ex) {
                errors.add(new ExcelReportUtil.ImportErrorRow(rowNum, maSV, maHK, "ERR-SYS-500", "Lỗi ghi CSDL cho dòng " + rowNum + "."));
            }
        }

        String errorReportGuid = null;
        if (!errors.isEmpty()) {
            byte[] errXlsx = ExcelReportUtil.buildErrorReportXlsx("Import SHCD & Kham SK " + maHK, errors);
            errorReportGuid = FileStorageService.getInstance()
                    .storeGeneratedReport(errXlsx, "BaoCaoDongLoi_SHCD_SK.xlsx", actor.getMaTaiKhoan())
                    .getGuidFileName();
        }

        final int finalSuccess = successRows;
        DataSourceProvider.inTransaction(conn -> {
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Import Excel kết quả SHCD & Khám SK", "PHIEU_DIEM_REN_LUYEN", maHK,
                    null, Map.of("fileName", fileName == null ? "import.xlsx" : fileName,
                            "totalRows", rows.size(), "successRows", finalSuccess, "errorRows", errors.size()),
                    "Nạp kết quả Tuần SHCD (-10đ) & Khám SK (-5đ) (Partial Commit – BR-17 / API-090).");
            return null;
        });

        List<Map<String, Object>> errMaps = new ArrayList<>();
        for (ExcelReportUtil.ImportErrorRow e : errors) errMaps.add(e.toMap());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("maHocKy", maHK);
        out.put("fileName", fileName == null ? "SHCD_KhamSK.xlsx" : fileName);
        out.put("totalRows", rows.size());
        out.put("successRows", successRows);
        out.put("errorRows", errors.size());
        out.put("skippedDuplicates", 0);
        out.put("errors", errMaps);
        out.put("errorReportGuid", errorReportGuid);
        out.put("errorReportUrl", errorReportGuid == null ? null : ("/api/v1/files/" + errorReportGuid));
        return out;
    }

    // ==================== API-091: Student Residence Declaration + VNeID (Private Storage) ====================

    public Map<String, Object> getMyCtsvOverview(AuthPrincipal principal, String maHocKyRaw) throws Exception {
        String maSV = principal.getMaTaiKhoan();
        try (Connection conn = DataSourceProvider.getConnection()) {
            Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
            if (sv == null) {
                throw AppException.of(ErrorCodes.ERR_RBAC_001, "Chỉ tài khoản Sinh viên mới có quyền truy cập mục CTSV sinh viên.");
            }
            List<Map<String, Object>> drlHistory = CtsvDao.getInstance().listStudentDrlHistory(conn, maSV);
            Map<String, Object> drlSummary = DrlAndEvaluationUtil.computeDrlSummary(
                    drlHistory, (BigDecimal) sv.get("tongNgayCTXH"));

            boolean explicitSemester = maHocKyRaw != null && !maHocKyRaw.isBlank();
            String maHK = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHocKyRaw);
            if (maHK == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ đang hoạt động.");
            }

            Map<String, Object> drlForm = CtsvDao.getInstance().findDrlByStudentAndSemester(conn, maSV, maHK);
            if (!explicitSemester && drlForm == null && !drlHistory.isEmpty()) {
                maHK = String.valueOf(drlHistory.get(0).get("maHocKy"));
                drlForm = drlHistory.get(0);
            }

            List<Map<String, Object>> activities = CtsvDao.getInstance().listStudentActivities(conn, maSV, maHK);
            List<Map<String, Object>> allActivities = CtsvDao.getInstance().listStudentActivities(conn, maSV, "ALL");
            Map<String, Object> cfg = buildDrlPeriodConfigMap(conn, maHK);

            int rawM3 = 0;
            BigDecimal ctxhKyNay = BigDecimal.ZERO;
            for (Map<String, Object> a : activities) {
                rawM3 += ((Number) a.get("diemCongMuc3")).intValue();
                BigDecimal d = (BigDecimal) a.get("soNgayCTXH");
                if (d != null) ctxhKyNay = ctxhKyNay.add(d);
            }
            int diemCongMuc3 = Math.min(20, rawM3);
            if (drlForm != null && drlForm.get("diemCongMuc3") instanceof Number) {
                diemCongMuc3 = Math.max(diemCongMuc3, ((Number) drlForm.get("diemCongMuc3")).intValue());
            }

            Map<String, Object> residence = null;
            if (drlForm != null && drlForm.get("loaiCuTru") != null) {
                residence = new LinkedHashMap<>();
                residence.put("maHocKy", maHK);
                residence.put("hanKhaiBao", cfg.get("hanCuTru"));
                residence.put("loaiCuTru", drlForm.get("loaiCuTru"));
                residence.put("diaChiCuTru", drlForm.get("diaChiCuTru"));
                residence.put("anhVNeID", drlForm.get("anhVNeID"));
                residence.put("anhVNeIDUrl", drlForm.get("anhVNeIDUrl"));
                residence.put("trangThai", drlForm.get("trangThaiCuTru"));
            }

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maHocKy", maHK);
            out.put("student", sv);
            out.put("periodConfig", cfg);
            out.put("residence", residence);
            out.put("activities", activities);
            out.put("allActivities", allActivities);
            out.put("diemCongMuc3", diemCongMuc3);
            out.put("ctxhKyNay", ctxhKyNay);
            out.put("tongNgayCTXH", sv.get("tongNgayCTXH"));
            out.put("drlForm", drlForm);
            out.put("currentDrl", drlForm);
            out.put("drl", drlForm);
            out.put("drlHistory", drlHistory);
            out.put("drlSummary", drlSummary);
            out.put("hanChamCap1", cfg.get("hanCap1SV"));
            return out;
        }
    }

    public Map<String, Object> submitMyResidence(AuthPrincipal principal, String requestedMaSvCheck,
                                                 String maHocKyRaw, String loaiCuTruRaw, String diaChiCuTruRaw,
                                                 String imageFileName, byte[] imageBytes) throws Exception {
        String maSV = principal.getMaTaiKhoan();
        // Cross-access protection: block any attempt to declare/overwrite another student's residence -> 403 ERR-RBAC-003
        if (requestedMaSvCheck != null && !requestedMaSvCheck.isBlank()
                && !maSV.equalsIgnoreCase(requestedMaSvCheck.trim())) {
            throw AppException.of(ErrorCodes.ERR_RBAC_003,
                    "Bạn không được phép khai báo hoặc truy cập thông tin cư trú / ảnh VNeID của sinh viên khác.");
        }

        String loaiCuTru = normalizeLoaiCuTru(loaiCuTruRaw);
        String diaChi = req(diaChiCuTruRaw, "diaChiCuTru");
        if (diaChi.length() < 5 || diaChi.length() > 250) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Địa chỉ cư trú phải dài từ 5 đến 250 ký tự.");
        }

        // Enforce VAL-10: VNeID image (.jpg/.png, <= 5MB, Magic Bytes) -> GUID Private Storage.
        // If updating an already-declared residence without uploading a new file, preserve existing AnhVNeID in DB.
        String uploadedGuid = null;
        if (imageBytes != null && imageBytes.length > 0) {
            FileStorageService.StoredFile stored = FileStorageService.getInstance()
                    .store(imageFileName == null ? "vneid.png" : imageFileName,
                            imageBytes, FileStorageService.FileCategory.VNEID_RESIDENCE);
            uploadedGuid = stored.getGuidFileName();
        }
        final String finalUploadedGuid = uploadedGuid;

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
            if (sv == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ sinh viên [" + maSV + "].");
            }
            if ("Đã tốt nghiệp".equals(sv.get("trangThaiHocVu"))) {
                throw AppException.of(ErrorCodes.ERR_GRAD_002);
            }
            String maHK = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHocKyRaw);
            if (maHK == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHocKyRaw + "].");
            }

            Map<String, Object> cfg = CtsvDao.parseJsonMap(CtsvDao.getInstance().loadMocDkhpDrlJson(conn, maHK));
            LocalDate hanCuTru = parseDateQuiet(strObj(cfg.get("hanCuTru")));
            if (hanCuTru != null && TimeUtil.today().isAfter(hanCuTru)) {
                throw new AppException(422, ErrorCodes.ERR_VAL_001.getCode(),
                        "Đã quá thời hạn khai báo cư trú (" + TimeUtil.DATE_FORMATTER.format(hanCuTru) + ").");
            }

            long maPhieu = CtsvDao.getInstance().ensureDrlFormExists(conn, maSV, maHK);
            Map<String, Object> drl = CtsvDao.getInstance().findDrlById(conn, maPhieu);
            if ("Đã chốt cấp Trường".equals(drl.get("trangThaiDRL"))) {
                throw new AppException(409, ErrorCodes.ERR_CTSV_001.getCode(),
                        "Phiếu ĐRL đã chốt cấp Trường, không thể cập nhật khai báo cư trú.");
            }
            String existingAnhVNeId = strObj(drl.get("anhVNeID"));
            if (finalUploadedGuid == null && existingAnhVNeId.isEmpty()) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Bắt buộc tải lên tệp ảnh minh chứng cư trú VNeID (.jpg / .png <= 5MB – VAL-10).");
            }
            String effectiveAnhVNeId = finalUploadedGuid != null ? finalUploadedGuid : existingAnhVNeId;
            boolean kqSHCD = Boolean.TRUE.equals(drl.get("kqSHCD"));
            boolean kqKhamSK = Boolean.TRUE.equals(drl.get("kqKhamSK"));
            // Residence now declared -> remove -10 residence penalty immediately (BR-17)
            int newTruM2 = DrlAndEvaluationUtil.calculateDiemTruMuc2(kqSHCD, kqKhamSK, false);

            CtsvDao.getInstance().updateResidenceDeclaration(conn, maPhieu, loaiCuTru, diaChi, finalUploadedGuid, newTruM2);
            Map<String, Object> updated = CtsvDao.getInstance().findDrlById(conn, maPhieu);

            AuditLogDao.getInstance().insert(conn, maSV, null,
                    "Sinh viên khai báo Cư trú (VNeID)", "PHIEU_DIEM_REN_LUYEN", String.valueOf(maPhieu),
                    Map.of("trangThaiCuTru", String.valueOf(drl.get("trangThaiCuTru")), "diemTruMuc2", drl.get("diemTruMuc2")),
                    Map.of("loaiCuTru", loaiCuTru, "trangThaiCuTru", "Đạt", "anhVNeID", effectiveAnhVNeId, "diemTruMuc2", newTruM2),
                    "Khai báo Nội/Ngoại trú kèm ảnh VNeID lưu Private Storage (API-091 / NFR-02).");
            return updated;
        });
    }

    // ==================== API-092: CTSV Activities & Participants Import (BR-19) ====================

    public List<Map<String, Object>> listActivities(String maHocKy, String trangThai) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return CtsvDao.getInstance().listActivities(conn, maHocKy, trangThai);
        }
    }

    public Map<String, Object> createActivity(AuthPrincipal actor, String maHoatDongRaw, String maHocKyRaw,
                                              String tenHoatDongRaw, String ngayToChucRaw,
                                              Integer diemCongMuc3, BigDecimal soNgayCTXH) throws Exception {
        String maHD = req(maHoatDongRaw, "maHoatDong").toUpperCase(Locale.ROOT);
        if (maHD.length() > 20 || !maHD.matches("^[A-Z0-9_-]{3,20}$")) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã hoạt động phải dài 3–20 ký tự (chữ hoa, số, gạch dưới/ngang).");
        }
        String tenHD = req(tenHoatDongRaw, "tenHoatDong");
        if (tenHD.length() > 200) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tên hoạt động tối đa 200 ký tự.");
        }
        if (diemCongMuc3 == null || diemCongMuc3 < 3 || diemCongMuc3 > 5) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm cộng Mục 3 của hoạt động phải nằm trong [3..5] điểm (FRS UC-38).");
        }
        if (soNgayCTXH == null || soNgayCTXH.compareTo(MIN_CTXH_ACTIVITY) < 0 || soNgayCTXH.compareTo(MAX_CTXH_ACTIVITY) > 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Số ngày CTXH của hoạt động phải nằm trong [0.5..2.0] ngày (FRS UC-38).");
        }
        LocalDate ngayTC = parseOptionalDate(ngayToChucRaw, "ngayToChuc");

        return DataSourceProvider.inTransaction(conn -> {
            String maHK = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHocKyRaw);
            if (maHK == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHocKyRaw + "].");
            }
            if (CtsvDao.getInstance().findActivityById(conn, maHD) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001, "Mã hoạt động [" + maHD + "] đã tồn tại.");
            }
            CtsvDao.getInstance().insertActivity(conn, maHD, maHK, tenHD, ngayTC, diemCongMuc3, soNgayCTXH);
            Map<String, Object> created = CtsvDao.getInstance().findActivityById(conn, maHD);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Tạo hoạt động CTSV / CTXH", "HOAT_DONG_CTSV", maHD,
                    null, created, "Khởi tạo hoạt động phong trào / CTXH (API-092).");
            return created;
        });
    }

    public Map<String, Object> updateActivity(AuthPrincipal actor, String maHoatDongRaw, String tenHoatDongRaw,
                                              String ngayToChucRaw, Integer diemCongMuc3, BigDecimal soNgayCTXH)
            throws Exception {
        String maHD = req(maHoatDongRaw, "maHoatDong").toUpperCase(Locale.ROOT);
        String tenHD = req(tenHoatDongRaw, "tenHoatDong");
        if (tenHD.length() > 200) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tên hoạt động tối đa 200 ký tự.");
        }
        if (diemCongMuc3 == null || diemCongMuc3 < 3 || diemCongMuc3 > 5) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm cộng Mục 3 phải nằm trong [3..5] điểm.");
        }
        if (soNgayCTXH == null || soNgayCTXH.compareTo(MIN_CTXH_ACTIVITY) < 0 || soNgayCTXH.compareTo(MAX_CTXH_ACTIVITY) > 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Số ngày CTXH phải nằm trong [0.5..2.0] ngày.");
        }
        LocalDate ngayTC = parseOptionalDate(ngayToChucRaw, "ngayToChuc");

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = CtsvDao.getInstance().findActivityById(conn, maHD);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hoạt động [" + maHD + "].");
            }
            CtsvDao.getInstance().updateActivity(conn, maHD, tenHD, ngayTC, diemCongMuc3, soNgayCTXH);
            Map<String, Object> updated = CtsvDao.getInstance().findActivityById(conn, maHD);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật hoạt động CTSV", "HOAT_DONG_CTSV", maHD, old, updated, "Cập nhật thông tin hoạt động (API-092).");
            return updated;
        });
    }

    public Map<String, Object> toggleActivityStatus(AuthPrincipal actor, String maHoatDongRaw, String requestedStatus)
            throws Exception {
        String maHD = req(maHoatDongRaw, "maHoatDong").toUpperCase(Locale.ROOT);
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = CtsvDao.getInstance().findActivityById(conn, maHD);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hoạt động [" + maHD + "].");
            }
            String cur = String.valueOf(old.get("trangThai"));
            String next = (requestedStatus != null && !requestedStatus.isBlank())
                    ? requestedStatus.trim()
                    : ("Đang áp dụng".equals(cur) ? "Ngừng áp dụng" : "Đang áp dụng");
            if (!"Đang áp dụng".equals(next) && !"Ngừng áp dụng".equals(next)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Trạng thái hoạt động chỉ nhận 'Đang áp dụng' hoặc 'Ngừng áp dụng'.");
            }
            CtsvDao.getInstance().updateActivityStatus(conn, maHD, next);
            Map<String, Object> updated = CtsvDao.getInstance().findActivityById(conn, maHD);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Đổi trạng thái hoạt động CTSV", "HOAT_DONG_CTSV", maHD,
                    Map.of("trangThai", cur), Map.of("trangThai", next), "Ẩn/Ngừng áp dụng mềm (BR-22).");
            return updated;
        });
    }

    public Map<String, Object> importActivityParticipantsExcel(AuthPrincipal actor, String maHoatDongRaw,
                                                               String fileName, byte[] xlsxBytes) throws Exception {
        FileStorageService.getInstance().validateBytes(fileName, xlsxBytes, FileStorageService.FileCategory.EXCEL_ACTIVITIES);
        List<ExcelReportUtil.ExcelRowData> rows = ExcelReportUtil.readFirstSheetRows(
                xlsxBytes, FileStorageService.FileCategory.EXCEL_ACTIVITIES.getMaxRows());
        List<String> studentCodes = new ArrayList<>(rows.size());
        for (ExcelReportUtil.ExcelRowData r : rows) {
            studentCodes.add(r.get(0));
        }
        return importActivityParticipantsList(actor, maHoatDongRaw, fileName, studentCodes);
    }

    /**
     * API-092 / BR-19: Imports participating students into THAM_GIA_HOAT_DONG.
     * - Silently skips duplicates violating PK(MaHoatDong, MaSV) without double-counting M3 or CTXH.
     * - Adds DiemCongMuc3 = MIN(20, DiemCongMuc3 + activity.DiemCongMuc3).
     * - Accumulates full SINH_VIEN.TongNgayCTXH += activity.SoNgayCTXH (no cap).
     */
    public Map<String, Object> importActivityParticipantsList(AuthPrincipal actor, String maHoatDongRaw,
                                                              String fileName, List<String> maSvList) throws Exception {
        String maHD = req(maHoatDongRaw, "maHoatDong").toUpperCase(Locale.ROOT);
        if (maSvList == null || maSvList.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Danh sách sinh viên tham gia hoạt động không được để trống.");
        }
        if (maSvList.size() > FileStorageService.FileCategory.EXCEL_ACTIVITIES.getMaxRows()) {
            throw AppException.of(ErrorCodes.ERR_FILE_002,
                    "Vượt giới hạn tối đa 2.000 dòng/lần nạp danh sách tham gia hoạt động (VAL-11).");
        }

        Map<String, Object> activity;
        try (Connection conn = DataSourceProvider.getConnection()) {
            activity = CtsvDao.getInstance().findActivityById(conn, maHD);
        }
        if (activity == null || !"Đang áp dụng".equals(activity.get("trangThai"))) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001,
                    "Không tìm thấy hoạt động [" + maHD + "] hoặc hoạt động đã ngừng áp dụng.");
        }

        final String maHK = String.valueOf(activity.get("maHocKy"));
        final int bonusM3 = ((Number) activity.get("diemCongMuc3")).intValue();
        final BigDecimal addCtxh = (BigDecimal) activity.get("soNgayCTXH");

        List<ExcelReportUtil.ImportErrorRow> errors = new ArrayList<>();
        int successRows = 0;
        int skippedDuplicates = 0;

        for (int i = 0; i < maSvList.size(); i++) {
            int rowNum = i + 2;
            String maSV = maSvList.get(i) == null ? "" : maSvList.get(i).trim().toUpperCase(Locale.ROOT);
            if (!ValidationUtil.isValidMaSVFormat(maSV)) {
                errors.add(new ExcelReportUtil.ImportErrorRow(rowNum, maSV, maHD,
                        ErrorCodes.ERR_VAL_001.getCode(), "Mã sinh viên không hợp lệ (VAL-17)."));
                continue;
            }
            try {
                boolean inserted = DataSourceProvider.inTransaction(conn -> {
                    Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
                    if (sv == null) {
                        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Sinh viên [" + maSV + "] không tồn tại.");
                    }
                    if ("Đã tốt nghiệp".equals(sv.get("trangThaiHocVu"))) {
                        throw AppException.of(ErrorCodes.ERR_GRAD_002);
                    }
                    // BR-19: Skip duplicate PK(MaHoatDong, MaSV) — NEVER double-add M3 or TongNgayCTXH
                    if (CtsvDao.getInstance().existsParticipation(conn, maHD, maSV)) {
                        return false;
                    }
                    try {
                        CtsvDao.getInstance().insertParticipationAndApplyBonuses(conn, maHD, maHK, maSV, bonusM3, addCtxh);
                        return true;
                    } catch (SQLException sqle) {
                        if (sqle.getErrorCode() == 2627 || sqle.getErrorCode() == 2601) {
                            return false;
                        }
                        throw sqle;
                    }
                });
                if (inserted) {
                    successRows++;
                } else {
                    skippedDuplicates++;
                }
            } catch (AppException ex) {
                errors.add(new ExcelReportUtil.ImportErrorRow(rowNum, maSV, maHD, ex.getCode(), ex.getMessage()));
            } catch (Exception ex) {
                errors.add(new ExcelReportUtil.ImportErrorRow(rowNum, maSV, maHD, "ERR-SYS-500", "Lỗi ghi nhận tham gia cho SV " + maSV + "."));
            }
        }

        String errorReportGuid = null;
        if (!errors.isEmpty()) {
            byte[] errXlsx = ExcelReportUtil.buildErrorReportXlsx("Import SV Tham Gia " + maHD, errors);
            errorReportGuid = FileStorageService.getInstance()
                    .storeGeneratedReport(errXlsx, "BaoCaoDongLoi_HoatDong_" + maHD + ".xlsx", actor.getMaTaiKhoan())
                    .getGuidFileName();
        }

        final int finalSuccess = successRows;
        final int finalDup = skippedDuplicates;
        DataSourceProvider.inTransaction(conn -> {
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Import danh sách SV tham gia hoạt động CTXH", "THAM_GIA_HOAT_DONG", maHD,
                    null, Map.of("maHoatDong", maHD, "totalRows", maSvList.size(),
                            "successRows", finalSuccess, "skippedDuplicates", finalDup, "errorRows", errors.size(),
                            "diemCongMuc3", bonusM3, "soNgayCTXH", addCtxh),
                    "Nạp SV tham gia hoạt động chống cộng trùng PK(MaHoatDong, MaSV) (BR-19 / API-092).");
            return null;
        });

        List<Map<String, Object>> errMaps = new ArrayList<>();
        for (ExcelReportUtil.ImportErrorRow e : errors) errMaps.add(e.toMap());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("maHoatDong", maHD);
        out.put("maHocKy", maHK);
        out.put("fileName", fileName == null ? "participants.xlsx" : fileName);
        out.put("totalRows", maSvList.size());
        out.put("successRows", successRows);
        out.put("skippedDuplicates", skippedDuplicates);
        out.put("errorRows", errors.size());
        out.put("errors", errMaps);
        out.put("errorReportGuid", errorReportGuid);
        out.put("errorReportUrl", errorReportGuid == null ? null : ("/api/v1/files/" + errorReportGuid));
        return out;
    }

    // ==================== API-093: Student Level 1 DRL Self-Evaluation ====================

    public Map<String, Object> getMyDrl(AuthPrincipal principal, String maHocKyRaw) throws Exception {
        String maSV = principal.getMaTaiKhoan();
        try (Connection conn = DataSourceProvider.getConnection()) {
            String maHK = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHocKyRaw);
            if (maHK == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ.");
            }
            Map<String, Object> drl = CtsvDao.getInstance().findDrlByStudentAndSemester(conn, maSV, maHK);
            Map<String, Object> cfg = buildDrlPeriodConfigMap(conn, maHK);
            List<Map<String, Object>> activities = CtsvDao.getInstance().listStudentActivities(conn, maSV, maHK);

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maHocKy", maHK);
            out.put("periodConfig", cfg);
            out.put("drlForm", drl);
            out.put("activities", activities);
            return out;
        }
    }

    public Map<String, Object> submitMyDrlLevel1(AuthPrincipal principal, String maHocKyRaw,
                                                 Integer m1, Integer m2, Integer m3Input, Integer m4, Integer m5,
                                                 boolean isDraft, String minhChungName, byte[] minhChungBytes)
            throws Exception {
        return submitMyDrlLevel1(principal, maHocKyRaw, m1, m2, m3Input, m4, m5, isDraft, minhChungName, minhChungBytes, null);
    }

    public Map<String, Object> submitMyDrlLevel1(AuthPrincipal principal, String maHocKyRaw,
                                                 Integer m1, Integer m2, Integer m3Input, Integer m4, Integer m5,
                                                 boolean isDraft, String minhChungName, byte[] minhChungBytes,
                                                 String minhChungM5Note)
            throws Exception {
        String maSV = principal.getMaTaiKhoan();
        if (m1 == null || m2 == null || m4 == null || m5 == null) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Vui lòng nhập đầy đủ điểm 5 tiêu chí ĐRL (M1, M2, M4, M5 – VAL-07).");
        }

        // Optional Section 5 achievement evidence (<= 5MB .jpg/.png/.pdf) or text reference note
        String storedM5Guid = null;
        if (minhChungBytes != null && minhChungBytes.length > 0) {
            FileStorageService.StoredFile stored = FileStorageService.getInstance()
                    .store(minhChungName == null ? "minhchung_m5.pdf" : minhChungName,
                            minhChungBytes, FileStorageService.FileCategory.CERTIFICATE_SCAN);
            storedM5Guid = stored.getGuidFileName();
        }
        final String finalM5Guid = storedM5Guid;
        final String cleanM5Note;
        if (minhChungM5Note != null) {
            String trimmedNote = minhChungM5Note.trim();
            if (trimmedNote.length() > 255) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Ghi chú minh chứng Mục 5 tối đa 255 ký tự.");
            }
            cleanM5Note = trimmedNote;
        } else {
            cleanM5Note = null;
        }

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
            if (sv == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ sinh viên [" + maSV + "].");
            }
            if ("Đã tốt nghiệp".equals(sv.get("trangThaiHocVu"))) {
                throw AppException.of(ErrorCodes.ERR_GRAD_002);
            }
            String maHK = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHocKyRaw);
            if (maHK == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHocKyRaw + "].");
            }
            Map<String, Object> cfg = CtsvDao.parseJsonMap(CtsvDao.getInstance().loadMocDkhpDrlJson(conn, maHK));
            LocalDate hanCap1 = parseDateQuiet(strObj(cfg.get("hanCap1SV")));
            if (hanCap1 != null && TimeUtil.today().isAfter(hanCap1)) {
                throw new AppException(422, ErrorCodes.ERR_VAL_001.getCode(),
                        "Đã quá thời hạn tự chấm Điểm rèn luyện Cấp 1 (" + TimeUtil.DATE_FORMATTER.format(hanCap1) + ").");
            }

            long maPhieu = CtsvDao.getInstance().ensureDrlFormExists(conn, maSV, maHK);
            Map<String, Object> drl = CtsvDao.getInstance().findDrlById(conn, maPhieu);
            String curStatus = String.valueOf(drl.get("trangThaiDRL"));
            if (!EDITABLE_LEVEL1_STATUSES.contains(curStatus)) {
                throw AppException.of(ErrorCodes.ERR_CTSV_001,
                        "Phiếu ĐRL đang ở trạng thái [" + curStatus + "], không thể chỉnh sửa tại Cấp 1.");
            }

            int diemTruM2 = ((Number) drl.get("diemTruMuc2")).intValue();
            int lockedM3 = ((Number) drl.get("diemCongMuc3")).intValue();
            int maxM2 = Math.max(0, 25 - diemTruM2);
            int effectiveM3 = (m3Input != null) ? m3Input : lockedM3;

            // VAL-07 & BR-17: M1 (0-20 independent of GPA), M2 (0..25-DiemTruMuc2), M3 locked to DiemCongMuc3, M4 (0-25), M5 (0-10)
            int totalC1 = DrlAndEvaluationUtil.validateAndSumFiveCriteria(m1, m2, effectiveM3, m4, m5, maxM2, lockedM3);

            @SuppressWarnings("unchecked")
            Map<String, Object> chiTiet = drl.get("chiTietDiem") instanceof Map<?, ?>
                    ? new LinkedHashMap<>((Map<String, Object>) drl.get("chiTietDiem"))
                    : new LinkedHashMap<>();
            Map<String, Object> c1Node = new LinkedHashMap<>();
            c1Node.put("m1", m1);
            c1Node.put("m2", m2);
            c1Node.put("m3", lockedM3);
            c1Node.put("m4", m4);
            c1Node.put("m5", m5);
            c1Node.put("tong", totalC1);
            if (finalM5Guid != null) {
                c1Node.put("minhChungM5", finalM5Guid);
                chiTiet.put("minhChungM5", finalM5Guid);
            } else if (cleanM5Note != null) {
                if (cleanM5Note.isEmpty()) {
                    chiTiet.remove("minhChungM5");
                } else {
                    c1Node.put("minhChungM5", cleanM5Note);
                    chiTiet.put("minhChungM5", cleanM5Note);
                }
            }
            chiTiet.put("c1", c1Node);

            String nextStatus = isDraft ? "Sinh viên đang chấm" : "Chờ CVHT duyệt";
            CtsvDao.getInstance().saveDrlLevel1(conn, maPhieu, totalC1, JsonUtil.toJson(chiTiet), nextStatus, !isDraft);

            Map<String, Object> updated = CtsvDao.getInstance().findDrlById(conn, maPhieu);
            AuditLogDao.getInstance().insert(conn, maSV, null,
                    isDraft ? "SV lưu nháp ĐRL Cấp 1" : "SV nộp phiếu ĐRL Cấp 1",
                    "PHIEU_DIEM_REN_LUYEN", String.valueOf(maPhieu),
                    Map.of("trangThaiDRL", curStatus),
                    Map.of("trangThaiDRL", nextStatus, "diemCap1_SV", totalC1, "c1", c1Node),
                    "Đánh giá ĐRL Cấp 1 theo khung 5 tiêu chí (VAL-07 / API-093).");
            return updated;
        });
    }

    // ==================== API-094: CVHT Level 2 Review / Return (Homeroom Scope Only) ====================

    public List<Map<String, Object>> listAdvisorDrlQueue(AuthPrincipal advisor, String maHocKyRaw, String maLopHC)
            throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            String maHK = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHocKyRaw);
            return CtsvDao.getInstance().listDrlForms(conn, maHK, maLopHC, advisor.getMaTaiKhoan(), null);
        }
    }

    public Map<String, Object> cvhtDecideDrl(AuthPrincipal advisor, long maPhieuDRL, String actionRaw,
                                             Integer m1, Integer m2, Integer m3, Integer m4, Integer m5,
                                             String lyDoRaw) throws Exception {
        String action = req(actionRaw, "action").toUpperCase(Locale.ROOT);
        if (!"RETURN_TO_STUDENT".equals(action) && !"APPROVE_CLASS".equals(action)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Hành động duyệt ĐRL Cấp 2 chỉ nhận RETURN_TO_STUDENT hoặc APPROVE_CLASS.");
        }
        String lyDo = lyDoRaw == null ? "" : lyDoRaw.trim();
        if ("RETURN_TO_STUDENT".equals(action) && lyDo.length() < 5) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Vui lòng nhập lý do trả về phiếu ĐRL (tối thiểu 5 ký tự) để sinh viên chỉnh sửa.");
        }

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> drl = CtsvDao.getInstance().findDrlById(conn, maPhieuDRL);
            if (drl == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy phiếu ĐRL #" + maPhieuDRL + ".");
            }
            if ("Đã tốt nghiệp".equals(drl.get("trangThaiHocVu"))) {
                throw AppException.of(ErrorCodes.ERR_GRAD_002);
            }
            // BR-18 / UC-39: Strictly only assigned homeroom advisor may review -> else 403 ERR-RBAC-003
            String assignedCvht = strObj(drl.get("maCVHT"));
            if (!advisor.getMaTaiKhoan().equalsIgnoreCase(assignedCvht)) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "CVHT chỉ được duyệt phiếu ĐRL của sinh viên thuộc lớp hành chính mình chủ nhiệm.");
            }
            String curStatus = String.valueOf(drl.get("trangThaiDRL"));
            if (!"Chờ CVHT duyệt".equals(curStatus)) {
                throw AppException.of(ErrorCodes.ERR_CTSV_001,
                        "Phiếu ĐRL #" + maPhieuDRL + " đang ở trạng thái [" + curStatus + "], chưa sẵn sàng để CVHT duyệt Cấp 2.");
            }

            if ("RETURN_TO_STUDENT".equals(action)) {
                CtsvDao.getInstance().saveDrlLevel2Return(conn, maPhieuDRL, lyDo);
                Map<String, Object> updated = CtsvDao.getInstance().findDrlById(conn, maPhieuDRL);
                AuditLogDao.getInstance().insert(conn, advisor.getMaTaiKhoan(), advisor.getMaTaiKhoan(),
                        "CVHT trả về phiếu ĐRL Cấp 2", "PHIEU_DIEM_REN_LUYEN", String.valueOf(maPhieuDRL),
                        Map.of("trangThaiDRL", curStatus),
                        Map.of("trangThaiDRL", "Sinh viên đang chấm"), lyDo);
                return updated;
            }

            // APPROVE_CLASS
            int useM1 = m1 != null ? m1 : ((Number) drl.get("muc1_HocTap")).intValue();
            int useM2 = m2 != null ? m2 : ((Number) drl.get("muc2_NoiQuy")).intValue();
            int useM3 = m3 != null ? m3 : ((Number) drl.get("muc3_HoatDong")).intValue();
            int useM4 = m4 != null ? m4 : ((Number) drl.get("muc4_CongDan")).intValue();
            int useM5 = m5 != null ? m5 : ((Number) drl.get("muc5_CanBoThanhTich")).intValue();
            int totalC2 = DrlAndEvaluationUtil.validateAndSumFiveCriteria(useM1, useM2, useM3, useM4, useM5, null, null);

            @SuppressWarnings("unchecked")
            Map<String, Object> chiTiet = drl.get("chiTietDiem") instanceof Map<?, ?>
                    ? new LinkedHashMap<>((Map<String, Object>) drl.get("chiTietDiem"))
                    : new LinkedHashMap<>();
            Map<String, Object> c2Node = new LinkedHashMap<>();
            c2Node.put("m1", useM1);
            c2Node.put("m2", useM2);
            c2Node.put("m3", useM3);
            c2Node.put("m4", useM4);
            c2Node.put("m5", useM5);
            c2Node.put("tong", totalC2);
            chiTiet.put("c2", c2Node);

            String note = lyDo.isEmpty() ? "CVHT đã rà soát và duyệt Cấp 2 chuyển Phòng CTSV chốt." : lyDo;
            CtsvDao.getInstance().saveDrlLevel2Approve(conn, maPhieuDRL, totalC2, JsonUtil.toJson(chiTiet), note);

            Map<String, Object> updated = CtsvDao.getInstance().findDrlById(conn, maPhieuDRL);
            AuditLogDao.getInstance().insert(conn, advisor.getMaTaiKhoan(), advisor.getMaTaiKhoan(),
                    "CVHT duyệt ĐRL Cấp 2", "PHIEU_DIEM_REN_LUYEN", String.valueOf(maPhieuDRL),
                    Map.of("trangThaiDRL", curStatus, "diemCap1_SV", String.valueOf(drl.get("diemCap1_SV"))),
                    Map.of("trangThaiDRL", "Chờ CTSV chốt", "diemCap2_CVHT", totalC2), note);
            return updated;
        });
    }

    // ==================== API-095: CTSV Level 3 Lock (Strict BR-18 Anti-Skip) & BM-CTSV-01 ====================

    /**
     * Locks a single DRL form at Level 3 (CTSV). Strictly rejects any form not in 'Chờ CTSV chốt' -> 409 ERR-CTSV-001 (BR-18).
     */
    public Map<String, Object> ctsvLockSingleDrl(AuthPrincipal actor, long maPhieuDRL, Integer diemChotInput,
                                                 Integer m1, Integer m2, Integer m3, Integer m4, Integer m5)
            throws Exception {
        Map<String, Object> locked = DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> drl = CtsvDao.getInstance().findDrlById(conn, maPhieuDRL);
            if (drl == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy phiếu ĐRL #" + maPhieuDRL + ".");
            }
            if ("Đã tốt nghiệp".equals(drl.get("trangThaiHocVu"))) {
                throw AppException.of(ErrorCodes.ERR_GRAD_002);
            }
            // BR-18 / AC-18: Strictly block skipping Level 2 CVHT approval -> 409 ERR-CTSV-001
            String curStatus = String.valueOf(drl.get("trangThaiDRL"));
            if (!"Chờ CTSV chốt".equals(curStatus)) {
                throw AppException.of(ErrorCodes.ERR_CTSV_001,
                        "Chặn chốt vượt cấp (BR-18): Phiếu ĐRL #" + maPhieuDRL
                                + " đang ở trạng thái [" + curStatus + "], bắt buộc hoàn tất Cấp 2 (CVHT) trước.");
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> chiTiet = drl.get("chiTietDiem") instanceof Map<?, ?>
                    ? new LinkedHashMap<>((Map<String, Object>) drl.get("chiTietDiem"))
                    : new LinkedHashMap<>();

            int finalScore;
            if (m1 != null && m2 != null && m3 != null && m4 != null && m5 != null) {
                finalScore = DrlAndEvaluationUtil.validateAndSumFiveCriteria(m1, m2, m3, m4, m5, null, null);
                Map<String, Object> c3Node = new LinkedHashMap<>();
                c3Node.put("m1", m1);
                c3Node.put("m2", m2);
                c3Node.put("m3", m3);
                c3Node.put("m4", m4);
                c3Node.put("m5", m5);
                c3Node.put("tong", finalScore);
                chiTiet.put("c3", c3Node);
            } else {
                Integer fallbackC2 = drl.get("diemCap2_CVHT") instanceof Number
                        ? ((Number) drl.get("diemCap2_CVHT")).intValue() : null;
                int raw = diemChotInput != null ? diemChotInput : (fallbackC2 != null ? fallbackC2 : 70);
                if (raw < 0 || raw > 100) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm rèn luyện chốt Cấp 3 phải nằm trong [0..100] (VAL-07).");
                }
                finalScore = ValidationUtil.clampDrlTotal(raw);
            }

            String xepLoai = ValidationUtil.classifyDrl(finalScore);
            chiTiet.put("ngayChot", TimeUtil.DATE_FORMATTER.format(TimeUtil.today()));
            CtsvDao.getInstance().saveDrlLevel3Lock(conn, maPhieuDRL, finalScore, xepLoai, JsonUtil.toJson(chiTiet));

            Map<String, Object> updated = CtsvDao.getInstance().findDrlById(conn, maPhieuDRL);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), actor.getMaTaiKhoan(),
                    "CTSV chốt Điểm rèn luyện Cấp 3", "PHIEU_DIEM_REN_LUYEN", String.valueOf(maPhieuDRL),
                    Map.of("trangThaiDRL", curStatus, "diemCap2_CVHT", String.valueOf(drl.get("diemCap2_CVHT"))),
                    Map.of("trangThaiDRL", "Đã chốt cấp Trường", "diemCap3_CTSV", finalScore, "xepLoaiDRL", xepLoai),
                    "Chốt ĐRL Cấp 3 & xếp loại 6 mức (BR-18 / API-095).");
            return updated;
        });
        AnalyticsService.getInstance().invalidateCache();
        return locked;
    }

    /**
     * API-095: Batch Level 3 lock for a semester.
     * - If explicit maPhieuList contains ANY form not in 'Chờ CTSV chốt' -> 409 ERR-CTSV-001 (BR-18).
     * - If locking whole semester and 0 forms are in 'Chờ CTSV chốt' while earlier-stage forms exist -> 409 ERR-CTSV-001.
     */
    public Map<String, Object> ctsvLockSemesterDrl(AuthPrincipal actor, String maHocKyRaw,
                                                   List<Long> explicitFormIds) throws Exception {
        Map<String, Object> result = DataSourceProvider.inTransaction(conn -> {
            String maHK = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHocKyRaw);
            if (maHK == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHocKyRaw + "].");
            }

            List<Map<String, Object>> targets = new ArrayList<>();
            int skippedNotReady = 0;

            if (explicitFormIds != null && !explicitFormIds.isEmpty()) {
                for (Long id : explicitFormIds) {
                    Map<String, Object> drl = CtsvDao.getInstance().findDrlById(conn, id);
                    if (drl == null) {
                        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy phiếu ĐRL #" + id + ".");
                    }
                    if (!"Chờ CTSV chốt".equals(drl.get("trangThaiDRL"))) {
                        throw AppException.of(ErrorCodes.ERR_CTSV_001,
                                "Chặn chốt vượt cấp (BR-18): Phiếu ĐRL #" + id + " (" + drl.get("maSV")
                                        + ") đang ở trạng thái [" + drl.get("trangThaiDRL") + "], chưa qua Cấp 2 (CVHT).");
                    }
                    targets.add(drl);
                }
            } else {
                List<Map<String, Object>> allForms = CtsvDao.getInstance().listDrlForms(conn, maHK, null, null, null);
                for (Map<String, Object> f : allForms) {
                    String st = String.valueOf(f.get("trangThaiDRL"));
                    if ("Chờ CTSV chốt".equals(st)) {
                        targets.add(f);
                    } else if (!"Đã chốt cấp Trường".equals(st)) {
                        skippedNotReady++;
                    }
                }
                if (targets.isEmpty() && skippedNotReady > 0) {
                    throw AppException.of(ErrorCodes.ERR_CTSV_001,
                            "Chưa có phiếu ĐRL nào hoàn tất bước duyệt Cấp 2 (CVHT) trong học kỳ " + maHK
                                    + " (còn " + skippedNotReady + " phiếu chưa qua Cấp 2).");
                }
            }

            List<Map<String, Object>> lockedItems = new ArrayList<>();
            for (Map<String, Object> f : targets) {
                long id = ((Number) f.get("maPhieuDRL")).longValue();
                int score = f.get("diemCap2_CVHT") instanceof Number
                        ? ValidationUtil.clampDrlTotal(((Number) f.get("diemCap2_CVHT")).intValue())
                        : (f.get("diemCap1_SV") instanceof Number
                        ? ValidationUtil.clampDrlTotal(((Number) f.get("diemCap1_SV")).intValue()) : 70);
                String xepLoai = ValidationUtil.classifyDrl(score);
                @SuppressWarnings("unchecked")
                Map<String, Object> chiTiet = f.get("chiTietDiem") instanceof Map<?, ?>
                        ? new LinkedHashMap<>((Map<String, Object>) f.get("chiTietDiem"))
                        : new LinkedHashMap<>();
                chiTiet.put("ngayChot", TimeUtil.DATE_FORMATTER.format(TimeUtil.today()));
                CtsvDao.getInstance().saveDrlLevel3Lock(conn, id, score, xepLoai, JsonUtil.toJson(chiTiet));
                Map<String, Object> summary = new LinkedHashMap<>();
                summary.put("maPhieuDRL", id);
                summary.put("maSV", f.get("maSV"));
                summary.put("diemCap3_CTSV", score);
                summary.put("xepLoaiDRL", xepLoai);
                lockedItems.add(summary);
            }

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), actor.getMaTaiKhoan(),
                    "CTSV chốt hàng loạt ĐRL Cấp 3", "PHIEU_DIEM_REN_LUYEN", maHK,
                    null, Map.of("maHocKy", maHK, "lockedCount", lockedItems.size(), "skippedNotReady", skippedNotReady),
                    "Chốt Cấp 3 cấp Trường các phiếu đã qua Cấp 2 CVHT (BR-18 / API-095).");

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maHocKy", maHK);
            out.put("lockedCount", lockedItems.size());
            out.put("skippedNotReadyCount", skippedNotReady);
            out.put("items", lockedItems);
            return out;
        });
        AnalyticsService.getInstance().invalidateCache();
        return result;
    }

    public byte[] exportBmCtsv01Xlsx(String maHocKyRaw, String maLopHC) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            String maHK = CtsvDao.getInstance().resolveActiveSemesterCode(conn, maHocKyRaw);
            if (maHK == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ để xuất BM-CTSV-01.");
            }
            List<Map<String, Object>> rows = CtsvDao.getInstance().listDrlForms(conn, maHK, maLopHC, null, null);
            return DrlAndEvaluationUtil.buildBmCtsv01Xlsx(maHK, rows);
        }
    }

    // ==================== Background Job: Overdue Residence & Level 1 Auto-Transition (BR-17) ====================

    /**
     * Runs idempotently from PortalSchedulerListener:
     * 1. After hanCuTru: ensures -10pt residence penalty for undeclared students.
     * 2. After hanCap1SV: auto-transitions unfinished Level 1 forms to 'Chờ CVHT duyệt'
     *    with score CLAMP(70 - DiemTruMuc2 + DiemCongMuc3, 0, 100).
     */
    public int runAutoTransitionExpiredDrlLevel1Job() {
        LocalDate today = TimeUtil.today();
        int totalTransitioned = 0;
        try {
            List<Map<String, Object>> semesters;
            try (Connection conn = DataSourceProvider.getConnection()) {
                semesters = CtsvDao.getInstance().listSemestersWithDrlJson(conn);
            }
            for (Map<String, Object> sem : semesters) {
                String maHK = String.valueOf(sem.get("maHocKy"));
                Map<String, Object> cfg = CtsvDao.parseJsonMap(String.valueOf(sem.get("mocJson")));
                LocalDate hanCuTru = parseDateQuiet(strObj(cfg.get("hanCuTru")));
                LocalDate hanCap1 = parseDateQuiet(strObj(cfg.get("hanCap1SV")));

                int moved = DataSourceProvider.inTransaction(conn -> {
                    if (hanCuTru != null && today.isAfter(hanCuTru)) {
                        int resPen = CtsvDao.getInstance().applyOverdueResidencePenaltyForSemester(conn, maHK);
                        if (resPen > 0) {
                            LOG.info("[DRL-Job] Applied overdue residence -10pt penalty to {} forms in {}.", resPen, maHK);
                        }
                    }
                    if (hanCap1 != null && today.isAfter(hanCap1)) {
                        return CtsvDao.getInstance().autoTransitionExpiredLevel1ForSemester(conn, maHK);
                    }
                    return 0;
                });
                if (moved > 0) {
                    totalTransitioned += moved;
                    LOG.info("[DRL-Job] Auto-transitioned {} overdue Level-1 DRL forms in {} to 'Chờ CVHT duyệt' (BR-17).",
                            moved, maHK);
                }
            }
        } catch (Exception ex) {
            LOG.error("[DRL-Job] Error during autoTransitionExpiredDrlLevel1Job: {}", ex.getMessage(), ex);
        }
        return totalTransitioned;
    }

    // ==================== Private Helpers ====================

    private Map<String, Object> buildDrlPeriodConfigMap(Connection conn, String maHK) throws SQLException {
        Map<String, Object> cfgJson = CtsvDao.parseJsonMap(CtsvDao.getInstance().loadMocDkhpDrlJson(conn, maHK));
        int totalForms = CtsvDao.getInstance().countDrlFormsInSemester(conn, maHK);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maHocKy", maHK);
        m.put("daKhoiTaoSan70", totalForms > 0);
        m.put("soPhieuDaKhoiTao", totalForms);
        m.put("hanCuTru", strObj(cfgJson.get("hanCuTru")));
        m.put("hanCap1SV", strObj(cfgJson.get("hanCap1SV")));
        m.put("hanCap2CVHT", strObj(cfgJson.get("hanCap2CVHT")));
        m.put("hanCap3CTSV", strObj(cfgJson.get("hanCap3CTSV")));
        return m;
    }

    private static String normalizeLoaiCuTru(String raw) {
        String s = req(raw, "loaiCuTru");
        String lower = s.toLowerCase(Locale.ROOT);
        if (lower.contains("nội trú") || lower.contains("noi tru") || lower.contains("ktx")) {
            return s.length() <= 50 ? s : "Nội trú";
        }
        if (lower.contains("ngoại trú") || lower.contains("ngoai tru") || lower.contains("thuê trọ")) {
            return s.length() <= 50 ? s : "Ngoại trú";
        }
        throw AppException.of(ErrorCodes.ERR_VAL_001,
                "Hình thức cư trú phải thuộc {'Nội trú', 'Ngoại trú'}.");
    }

    private static Boolean parsePassFailFlag(Object raw) {
        if (raw == null) return null;
        if (raw instanceof Boolean) return (Boolean) raw;
        if (raw instanceof Number) {
            int v = ((Number) raw).intValue();
            return v == 1 ? Boolean.TRUE : (v == 0 ? Boolean.FALSE : null);
        }
        String s = String.valueOf(raw).trim().toLowerCase(Locale.ROOT);
        if (s.equals("dat") || s.equals("đạt") || s.equals("1") || s.equals("true") || s.equals("co") || s.equals("có") || s.equals("pass")) {
            return Boolean.TRUE;
        }
        if (s.equals("khongdat") || s.equals("không đạt") || s.equals("khong dat") || s.equals("0")
                || s.equals("false") || s.equals("vang") || s.equals("vắng") || s.equals("fail")) {
            return Boolean.FALSE;
        }
        return null;
    }

    private static LocalDate parseOptionalDate(String raw, String field) {
        if (raw == null || raw.isBlank()) return null;
        return ValidationUtil.parseIsoDateOrThrow(raw, field);
    }

    private static LocalDate parseDateQuiet(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDate.parse(raw.trim().substring(0, Math.min(10, raw.trim().length())), TimeUtil.DATE_FORMATTER);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Object firstNonNull(Object... vals) {
        for (Object v : vals) {
            if (v != null && !String.valueOf(v).isBlank()) return v;
        }
        return null;
    }

    private static String strObj(Object... vals) {
        for (Object v : vals) {
            if (v != null) {
                String s = String.valueOf(v).trim();
                if (!s.isEmpty()) return s;
            }
        }
        return "";
    }

    private static String req(String val, String field) {
        if (val == null || val.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Trường bắt buộc [" + field + "] không được để trống.");
        }
        return val.trim();
    }
}
