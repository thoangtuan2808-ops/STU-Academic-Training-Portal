package vn.edu.stu.portal.service;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.common.ReceiptPdfGenerator;
import vn.edu.stu.portal.common.ScheduleConflictUtil;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.common.VietQrEmvCoUtil;
import vn.edu.stu.portal.common.WorkingHoursCalculator;
import vn.edu.stu.portal.config.AppConfig;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.FinanceDao;
import vn.edu.stu.portal.dao.MasterDataDao;
import vn.edu.stu.portal.dao.StudentDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Business service for Module 5: Fee Config (BR-09), BHYT/Policy Exemptions (BR-10),
 * Student Debts & Optional BHTN, VietQR EMVCo Method 12 & 24h Working-Hours Reconciliation (BR-11/23),
 * OpenPDF Receipt BM-FIN-01, Refunds, Lecturer Payroll Excel Export, and Scheduler Jobs
 * (UC-25..UC-30 | API-060..API-072).
 */
public class FinanceService {

    private static final Logger LOG = LoggerFactory.getLogger(FinanceService.class);
    private static final Pattern BHXH_10_DIGITS = Pattern.compile("^[0-9]{10}$");
    private static final int SCHEDULER_BATCH_SIZE = 1000;

    private static volatile FinanceService instance;

    public static FinanceService getInstance() {
        if (instance == null) {
            synchronized (FinanceService.class) {
                if (instance == null) {
                    instance = new FinanceService();
                }
            }
        }
        return instance;
    }

    // ==================== Portal 2 Finance Overview ====================

    public Map<String, Object> getFinanceOverview(String maHocKyParam, String maKhoaParam) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            List<Map<String, Object>> feeConfigs = FinanceDao.getInstance().listAllFeeConfigs(conn);
            String effectiveHK = (maHocKyParam != null && !maHocKyParam.isBlank() && !"ALL".equalsIgnoreCase(maHocKyParam))
                    ? maHocKyParam.trim().toUpperCase(Locale.ROOT)
                    : StudentDao.getInstance().findCurrentActiveSemesterCode(conn);
            if ((effectiveHK == null || effectiveHK.isBlank()) && !feeConfigs.isEmpty()) {
                effectiveHK = String.valueOf(feeConfigs.get(0).get("maHocKy"));
            }

            Map<String, Object> currentFeeConfig = effectiveHK == null ? Map.of()
                    : FinanceDao.getInstance().findFeeConfig(conn, effectiveHK);

            Map<String, Object> vm = new LinkedHashMap<>();
            vm.put("vietQrQueue", FinanceDao.getInstance().listVietQrQueue(conn, maHocKyParam, "ALL"));
            vm.put("feeConfig", currentFeeConfig != null ? currentFeeConfig : Map.of());
            vm.put("feeConfigs", feeConfigs);
            vm.put("semesters", MasterDataDao.getInstance().listSemesters());
            vm.put("faculties", MasterDataDao.getInstance().listFaculties(null, null));
            vm.put("debts", FinanceDao.getInstance().listAllDebts(conn, maHocKyParam));
            vm.put("policyExemptions", FinanceDao.getInstance().listPolicyExemptionsFromAudit(conn, maHocKyParam));
            vm.put("refunds", FinanceDao.getInstance().listRefunds(conn, maHocKyParam, null, "ALL"));
            vm.put("payrolls", computePayrollRowsForSelection(conn, maHocKyParam, maKhoaParam, null, feeConfigs));
            return vm;
        }
    }

    // ==================== API-060: Fee & Payroll Rate Config (BR-09) ====================

    public Map<String, Object> getFeeConfig(String maHocKyRaw) throws Exception {
        String maHK = req(maHocKyRaw, "maHocKy").toUpperCase(Locale.ROOT);
        try (Connection conn = DataSourceProvider.getConnection()) {
            Map<String, Object> cfg = FinanceDao.getInstance().findFeeConfig(conn, maHK);
            if (cfg == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHK + "].");
            }
            return cfg;
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> updateFeeConfig(AuthPrincipal actor, String maHocKyRaw, Map<String, Object> body)
            throws Exception {
        String maHK = req(maHocKyRaw, "maHocKy").toUpperCase(Locale.ROOT);
        BigDecimal donGiaTC = requirePositiveVnd(body.get("donGiaTinChi"), "donGiaTinChi", false);
        BigDecimal phiBHYT = requirePositiveVnd(body.get("phiBHYT"), "phiBHYT", true);
        BigDecimal phiBHTN = requirePositiveVnd(
                body.containsKey("phiBHTN_TuNguyen") ? body.get("phiBHTN_TuNguyen") : body.get("phiBHTN"),
                "phiBHTN_TuNguyen", true);
        BigDecimal donGiaCoiThi = requirePositiveVnd(body.get("donGiaCoiThi"), "donGiaCoiThi", false);

        Map<String, BigDecimal> rates = extractDinhMucRates(body);
        for (Map.Entry<String, BigDecimal> e : rates.entrySet()) {
            if (e.getValue() == null || e.getValue().compareTo(BigDecimal.ZERO) <= 0
                    || !ValidationUtil.isValidVndAmount(e.getValue())) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Định mức thù lao học vị [" + e.getKey() + "] phải là số nguyên dương (> 0 VNĐ).");
            }
        }
        String dinhMucJson = JsonUtil.toJson(rates);

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = FinanceDao.getInstance().findFeeConfig(conn, maHK);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHK + "].");
            }
            // BR-09 / AC-09: Block fee modifications once semester registration/debt is locked
            if (Boolean.TRUE.equals(old.get("isLocked"))) {
                throw AppException.of(ErrorCodes.ERR_FIN_003);
            }

            FinanceDao.getInstance().updateFeeConfig(conn, maHK, donGiaTC, phiBHYT, phiBHTN, donGiaCoiThi, dinhMucJson);
            Map<String, Object> updated = FinanceDao.getInstance().findFeeConfig(conn, maHK);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cấu hình Biểu phí & Định mức thù lao", "NAM_HOC_HOC_KY", maHK,
                    old, updated, "Cập nhật biểu phí tín chỉ, BHYT, BHTN tự nguyện & thù lao GV (UC-25 / API-060).");
            return updated;
        });
    }

    // ==================== API-061..063: BHYT Submission, CTSV Approval & Policy Exemptions ====================

    public Map<String, Object> submitBhytCard(AuthPrincipal principal, String maHocKyRaw, String maSoBHXHRaw,
                                              String imageName, byte[] imageBytes) throws Exception {
        String maSV = principal.getMaTaiKhoan();
        String maSoBHXH = req(maSoBHXHRaw, "maSoBHXH");
        if (!BHXH_10_DIGITS.matcher(maSoBHXH).matches()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã số BHXH bắt buộc phải gồm đúng 10 chữ số (^[0-9]{10}$).");
        }
        if (imageBytes == null || imageBytes.length == 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng tải lên ảnh thẻ BHYT địa phương (.jpg/.png <= 5MB).");
        }
        FileStorageService.StoredFile stored = FileStorageService.getInstance()
                .store(imageName, imageBytes, FileStorageService.FileCategory.BHYT_CARD);

        return DataSourceProvider.inTransaction(conn -> {
            String maHK = (maHocKyRaw == null || maHocKyRaw.isBlank())
                    ? StudentDao.getInstance().findCurrentActiveSemesterCode(conn)
                    : maHocKyRaw.trim().toUpperCase(Locale.ROOT);
            if (maHK == null || FinanceDao.getInstance().findFeeConfig(conn, maHK) == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ để kê khai BHYT.");
            }
            long maPhieu = FinanceDao.getInstance().upsertStudentBhyt(conn, maSV, maHK, maSoBHXH, stored.getGuidFileName());
            Map<String, Object> rec = FinanceDao.getInstance().findBhytRecordById(conn, maPhieu);
            AuditLogDao.getInstance().insert(conn, maSV, null,
                    "Kê khai thẻ BHYT địa phương", "PHIEU_DIEM_REN_LUYEN", String.valueOf(maPhieu),
                    null, rec, "SV nộp mã BHXH & ảnh thẻ BHYT (UC-26 / API-061).");
            return rec;
        });
    }

    /**
     * API-062: CTSV approves or rejects BHYT exemption.
     * On APPROVE: sets CoMienThuBHYT = 1 & recalculates CONG_NO_HOC_KY in the SAME Atomic Transaction (BR-10 / AC-10).
     */
    public Map<String, Object> decideBhytExemption(AuthPrincipal actor, long maPhieuDRL,
                                                   String decisionRaw, String lyDoTuChoiRaw) throws Exception {
        String decision = req(decisionRaw, "decision").toUpperCase(Locale.ROOT);
        if (!"APPROVE".equals(decision) && !"REJECT".equals(decision)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Quyết định duyệt BHYT chỉ chấp nhận APPROVE hoặc REJECT.");
        }
        String lyDo = lyDoTuChoiRaw == null ? "" : lyDoTuChoiRaw.trim();
        if ("REJECT".equals(decision) && lyDo.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng nhập lý do từ chối khi không chấp thuận miễn thu BHYT.");
        }

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = FinanceDao.getInstance().findBhytRecordById(conn, maPhieuDRL);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ BHYT #" + maPhieuDRL + ".");
            }
            String maSV = String.valueOf(old.get("maSV"));
            String maHK = String.valueOf(old.get("maHocKy"));

            boolean approve = "APPROVE".equals(decision);
            String nextStatus = approve ? "Hợp lệ – Đã miễn thu" : "Từ chối";
            FinanceDao.getInstance().updateBhytDecision(conn, maPhieuDRL, approve, nextStatus);

            Map<String, Object> updatedDebt = null;
            Map<String, Object> debt = FinanceDao.getInstance().findDebtByStudentAndSemester(conn, maSV, maHK);
            if (debt != null && approve) {
                long maCongNo = ((Number) debt.get("maCongNo")).longValue();
                BigDecimal hocPhiTC = (BigDecimal) debt.get("hocPhiTC");
                boolean coBhtn = Boolean.TRUE.equals(debt.get("coDangKyBHTN"));
                BigDecimal phiBHTN = (BigDecimal) debt.get("phiBHTN");
                BigDecimal mienGiam = (BigDecimal) debt.get("tienMienGiam");
                BigDecimal khauTru = (BigDecimal) debt.get("khauTruKyTruoc");
                BigDecimal daTT = (BigDecimal) debt.get("daThanhToan");

                BigDecimal newPhiBHYT = BigDecimal.ZERO;
                BigDecimal newTong = computeTongPhaiThu(hocPhiTC, newPhiBHYT, coBhtn ? phiBHTN : BigDecimal.ZERO, mienGiam, khauTru);
                BigDecimal newConNo = ValidationUtil.calculateRemainingDebt(newTong, daTT);
                String newDebtStatus = resolveDebtStatusAfterAdjustment(String.valueOf(debt.get("trangThaiCongNo")), newTong, daTT, newConNo);

                FinanceDao.getInstance().updateDebtComponents(conn, maCongNo, hocPhiTC, newPhiBHYT,
                        coBhtn, phiBHTN, mienGiam, khauTru, newTong, newConNo, newDebtStatus);
                updatedDebt = FinanceDao.getInstance().findDebtById(conn, maCongNo);
            }

            Map<String, Object> updated = FinanceDao.getInstance().findBhytRecordById(conn, maPhieuDRL);
            if (updatedDebt != null) {
                updated.put("updatedDebt", updatedDebt);
            }
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), actor.getMaTaiKhoan(),
                    "Duyệt miễn thu BHYT", "PHIEU_DIEM_REN_LUYEN", String.valueOf(maPhieuDRL),
                    old, updated, approve ? "CTSV duyệt miễn thu BHYT & trừ công nợ (BR-10 / API-062)." : lyDo);
            return updated;
        });
    }

    /**
     * API-063: CTSV applies policy tuition exemption (% of HocPhiTC computed via SoTinChi * DonGiaTinChi * HeSoHocPhi).
     * Supports single student payload OR batch payload ({ maHocKy, items: [...] }).
     */
    @SuppressWarnings("unchecked")
    public Object applyPolicyExemptions(AuthPrincipal actor, Map<String, Object> body) throws Exception {
        String defaultMaHK = body.get("maHocKy") == null ? null : String.valueOf(body.get("maHocKy")).trim().toUpperCase(Locale.ROOT);
        Object itemsObj = body.get("items");
        if (itemsObj instanceof List<?>) {
            List<Map<String, Object>> results = new ArrayList<>();
            for (Object o : (List<?>) itemsObj) {
                if (o instanceof Map<?, ?>) {
                    Map<String, Object> item = new LinkedHashMap<>((Map<String, Object>) o);
                    if (!item.containsKey("maHocKy") && defaultMaHK != null) {
                        item.put("maHocKy", defaultMaHK);
                    }
                    results.add(applySinglePolicyExemption(actor, item));
                }
            }
            return results;
        }
        return applySinglePolicyExemption(actor, body);
    }

    private Map<String, Object> applySinglePolicyExemption(AuthPrincipal actor, Map<String, Object> input) throws Exception {
        String maSV = req(asStr(input.get("maSV")), "maSV").toUpperCase(Locale.ROOT);
        String dienChinhSach = req(firstNonBlank(asStr(input.get("dienChinhSach")), "Diện chính sách"), "dienChinhSach");
        BigDecimal phanTram = parseDecimal(input.get("phanTramMienGiam"), "phanTramMienGiam");
        if (phanTram == null || phanTram.compareTo(BigDecimal.ZERO) < 0 || phanTram.compareTo(new BigDecimal("100")) > 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tỷ lệ miễn giảm chính sách (phanTramMienGiam) phải trong [0..100]%.");
        }
        String lyDo = firstNonBlank(asStr(input.get("lyDo")), "Miễn giảm học phí diện " + dienChinhSach);
        String requestedHK = asStr(input.get("maHocKy"));

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
            if (sv == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy sinh viên [" + maSV + "].");
            }
            if ("Đã tốt nghiệp".equals(sv.get("trangThaiHocVu"))) {
                throw AppException.of(ErrorCodes.ERR_GRAD_002);
            }
            String maHK = requestedHK.isEmpty()
                    ? StudentDao.getInstance().findCurrentActiveSemesterCode(conn)
                    : requestedHK.toUpperCase(Locale.ROOT);
            Map<String, Object> feeCfg = FinanceDao.getInstance().findFeeConfig(conn, maHK);
            if (feeCfg == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ [" + maHK + "].");
            }

            BigDecimal donGiaTC = (BigDecimal) feeCfg.get("donGiaTinChi");
            BigDecimal defaultBhyt = (BigDecimal) feeCfg.get("phiBHYT");

            Map<String, Object> debt = FinanceDao.getInstance().findDebtByStudentAndSemester(conn, maSV, maHK);
            long maCongNo;
            if (debt == null) {
                BigDecimal computedHp = FinanceDao.getInstance().computeRegisteredTuitionVnd(conn, maSV, maHK, donGiaTC);
                maCongNo = FinanceDao.getInstance().ensureDebtExists(conn, maSV, maHK, computedHp, defaultBhyt);
                debt = FinanceDao.getInstance().findDebtById(conn, maCongNo);
            } else {
                maCongNo = ((Number) debt.get("maCongNo")).longValue();
            }

            BigDecimal hocPhiTC = (BigDecimal) debt.get("hocPhiTC");
            if (hocPhiTC.compareTo(BigDecimal.ZERO) == 0) {
                hocPhiTC = FinanceDao.getInstance().computeRegisteredTuitionVnd(conn, maSV, maHK, donGiaTC);
            }
            BigDecimal soTienGiam = hocPhiTC.multiply(phanTram)
                    .divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP);

            BigDecimal phiBHYT = (BigDecimal) debt.get("phiBHYT");
            boolean coBhtn = Boolean.TRUE.equals(debt.get("coDangKyBHTN"));
            BigDecimal phiBHTN = (BigDecimal) debt.get("phiBHTN");
            BigDecimal khauTru = (BigDecimal) debt.get("khauTruKyTruoc");
            BigDecimal daTT = (BigDecimal) debt.get("daThanhToan");

            BigDecimal newTong = computeTongPhaiThu(hocPhiTC, phiBHYT, coBhtn ? phiBHTN : BigDecimal.ZERO, soTienGiam, khauTru);
            BigDecimal newConNo = ValidationUtil.calculateRemainingDebt(newTong, daTT);
            String newStatus = resolveDebtStatusAfterAdjustment(String.valueOf(debt.get("trangThaiCongNo")), newTong, daTT, newConNo);

            FinanceDao.getInstance().updateDebtComponents(conn, maCongNo, hocPhiTC, phiBHYT,
                    coBhtn, phiBHTN, soTienGiam, khauTru, newTong, newConNo, newStatus);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("maCongNo", maCongNo);
            payload.put("maSV", maSV);
            payload.put("hoTenSV", sv.get("hoTen"));
            payload.put("maLopHC", sv.get("maLopHC"));
            payload.put("maHocKy", maHK);
            payload.put("dienChinhSach", dienChinhSach);
            payload.put("phanTramMienGiam", phanTram);
            payload.put("soTienGiam", soTienGiam);
            payload.put("newTongPhaiThu", newTong);
            payload.put("newConNo", newConNo);
            payload.put("nguoiDuyetCTSV", actor.getMaTaiKhoan());
            payload.put("ngayDuyet", TimeUtil.nowIso());
            payload.put("lyDo", lyDo);

            long logId = AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), actor.getMaTaiKhoan(),
                    "Miễn giảm chính sách", "CONG_NO_HOC_KY", String.valueOf(maCongNo),
                    Map.of("tienMienGiam", debt.get("tienMienGiam"), "conNo", debt.get("conNo")),
                    payload, lyDo);
            payload.put("id", logId);
            return payload;
        });
    }

    // ==================== API-064: Student Debts & Optional BHTN Toggle ====================

    public Map<String, Object> getMyDebts(AuthPrincipal principal) throws Exception {
        String maSV = principal.getMaTaiKhoan();
        try (Connection conn = DataSourceProvider.getConnection()) {
            List<Map<String, Object>> debts = FinanceDao.getInstance().listDebtsByStudent(conn, maSV);
            List<Map<String, Object>> txs = FinanceDao.getInstance().listVietQrByStudent(conn, maSV);

            for (Map<String, Object> d : debts) {
                long maCongNo = ((Number) d.get("maCongNo")).longValue();
                String maHK = String.valueOf(d.get("maHocKy"));
                BigDecimal donGia = (BigDecimal) d.get("donGiaTinChi");
                boolean hasPending = FinanceDao.getInstance().hasPendingReconciliationForDebt(conn, maCongNo);
                BigDecimal daTT = (BigDecimal) d.get("daThanhToan");
                String status = String.valueOf(d.get("trangThaiCongNo"));
                boolean canToggleBhtn = !hasPending && daTT.compareTo(BigDecimal.ZERO) == 0
                        && ("Chờ thanh toán".equals(status) || "Tạm tính".equals(status));
                d.put("canToggleBHTN", canToggleBhtn);
                d.put("courseItems", FinanceDao.getInstance().listCourseTuitionBreakdown(conn, maSV, maHK, donGia));
                Map<String, Object> lastConfirmed = FinanceDao.getInstance().findLatestConfirmedVietQrForDebt(conn, maCongNo);
                if (lastConfirmed != null) {
                    d.put("ngayThu", lastConfirmed.get("thoiGianDoiSoat"));
                    d.put("maGDNganHang", lastConfirmed.get("maGDNganHang"));
                    d.put("nguoiDoiSoat", lastConfirmed.get("nguoiDoiSoat"));
                }
            }

            AppConfig cfg = AppConfig.getInstance();
            for (Map<String, Object> tx : txs) {
                if ("Khởi tạo mã QR".equals(tx.get("trangThai"))) {
                    BigDecimal amt = tx.get("soTien") instanceof BigDecimal ? (BigDecimal) tx.get("soTien") : BigDecimal.ZERO;
                    String ref = String.valueOf(tx.get("maThamChieuQR"));
                    tx.put("vietQrPayload", VietQrEmvCoUtil.buildEmvCoNapas247Payload(
                            cfg.getVietQrBankBin(), cfg.getVietQrAccountNo(), amt, ref));
                    tx.put("emvCoMethod", "12");
                    tx.put("vietQrImageUrl", VietQrEmvCoUtil.buildQuickLinkImageUrl(
                            cfg.getVietQrBankBin(), cfg.getVietQrAccountNo(), cfg.getVietQrAccountName(), amt, ref));
                    tx.put("bankBin", cfg.getVietQrBankBin());
                    tx.put("bankName", cfg.getVietQrBankName());
                    tx.put("accountNo", cfg.getVietQrAccountNo());
                    tx.put("accountName", cfg.getVietQrAccountName());
                }
            }

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("feeLocked", principal.isFeeLocked());
            out.put("debts", debts);
            out.put("transactions", txs);
            return out;
        }
    }

    public Map<String, Object> toggleMyBhtn(AuthPrincipal principal, long maCongNo, boolean coDangKyBHTN) throws Exception {
        String maSV = principal.getMaTaiKhoan();
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> debt = FinanceDao.getInstance().findDebtById(conn, maCongNo);
            if (debt == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy bảng kê công nợ #" + maCongNo + ".");
            }
            if (!maSV.equalsIgnoreCase(String.valueOf(debt.get("maSV")))) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Bạn không có quyền thay đổi đăng ký BHTN trên công nợ của sinh viên khác.");
            }
            String status = String.valueOf(debt.get("trangThaiCongNo"));
            BigDecimal daTT = (BigDecimal) debt.get("daThanhToan");
            boolean hasPending = FinanceDao.getInstance().hasPendingReconciliationForDebt(conn, maCongNo);
            if (hasPending || daTT.compareTo(BigDecimal.ZERO) > 0
                    || (!"Chờ thanh toán".equals(status) && !"Tạm tính".equals(status))) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Không thể thay đổi đăng ký Bảo hiểm tai nạn khi đã có giao dịch Chờ đối soát hoặc đã thanh toán.");
            }

            BigDecimal mucPhiBHTN = (BigDecimal) debt.get("mucPhiBHTN");
            BigDecimal newPhiBHTN = coDangKyBHTN ? mucPhiBHTN : BigDecimal.ZERO;
            BigDecimal hocPhiTC = (BigDecimal) debt.get("hocPhiTC");
            BigDecimal phiBHYT = (BigDecimal) debt.get("phiBHYT");
            BigDecimal mienGiam = (BigDecimal) debt.get("tienMienGiam");
            BigDecimal khauTru = (BigDecimal) debt.get("khauTruKyTruoc");

            BigDecimal newTong = computeTongPhaiThu(hocPhiTC, phiBHYT, newPhiBHTN, mienGiam, khauTru);
            BigDecimal newConNo = ValidationUtil.calculateRemainingDebt(newTong, daTT);

            FinanceDao.getInstance().updateDebtComponents(conn, maCongNo, hocPhiTC, phiBHYT,
                    coDangKyBHTN, newPhiBHTN, mienGiam, khauTru, newTong, newConNo, status);

            Map<String, Object> updated = FinanceDao.getInstance().findDebtById(conn, maCongNo);
            AuditLogDao.getInstance().insert(conn, maSV, null,
                    "Cập nhật đăng ký BHTN tự nguyện", "CONG_NO_HOC_KY", String.valueOf(maCongNo),
                    Map.of("coDangKyBHTN", debt.get("coDangKyBHTN"), "conNo", debt.get("conNo")),
                    Map.of("coDangKyBHTN", coDangKyBHTN, "phiBHTN", newPhiBHTN, "conNo", newConNo),
                    "UC-27 / API-064.");
            return updated;
        });
    }

    // ==================== API-065 & API-066: VietQR EMVCo Generation & Receipt Upload ====================

    public Map<String, Object> generateVietQr(AuthPrincipal principal, long maCongNo, BigDecimal requestedAmount)
            throws Exception {
        String maSV = principal.getMaTaiKhoan();
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> debt = FinanceDao.getInstance().findDebtById(conn, maCongNo);
            if (debt == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy bảng kê công nợ #" + maCongNo + ".");
            }
            if (!maSV.equalsIgnoreCase(String.valueOf(debt.get("maSV")))) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Bạn không có quyền tạo mã VietQR cho công nợ của sinh viên khác.");
            }
            // BR-11 / UC-27: Block if student already has 1 pending reconciliation transaction -> 409 ERR-FIN-001
            if (FinanceDao.getInstance().hasPendingReconciliationForStudent(conn, maSV, null)) {
                throw AppException.of(ErrorCodes.ERR_FIN_001);
            }

            BigDecimal conNo = (BigDecimal) debt.get("conNo");
            if (conNo.compareTo(BigDecimal.ZERO) <= 0) {
                throw new AppException(422, ErrorCodes.ERR_VAL_001.getCode(), "Khoản công nợ này đã thanh toán đủ.");
            }
            BigDecimal amount = requestedAmount != null ? requestedAmount : conNo;
            if (!ValidationUtil.isValidVndAmount(amount) || amount.compareTo(BigDecimal.ZERO) <= 0
                    || amount.compareTo(conNo) > 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Số tiền chuyển khoản phải là số nguyên VNĐ > 0 và không vượt quá số còn nợ (" + conNo + " VNĐ).");
            }

            String maHK = String.valueOf(debt.get("maHocKy"));
            String maThamChieuQR = generateUniqueQrRef(conn, maHK, maSV);

            AppConfig cfg = AppConfig.getInstance();
            String emvCoPayload = VietQrEmvCoUtil.buildEmvCoNapas247Payload(
                    cfg.getVietQrBankBin(), cfg.getVietQrAccountNo(), amount, maThamChieuQR);
            String quickLinkUrl = VietQrEmvCoUtil.buildQuickLinkImageUrl(
                    cfg.getVietQrBankBin(), cfg.getVietQrAccountNo(), cfg.getVietQrAccountName(), amount, maThamChieuQR);

            long txId = FinanceDao.getInstance().insertVietQrTransaction(conn, maCongNo, maThamChieuQR, amount);
            Map<String, Object> tx = FinanceDao.getInstance().findVietQrById(conn, txId);
            tx.put("vietQrPayload", emvCoPayload);
            tx.put("emvCoMethod", "12");
            tx.put("vietQrImageUrl", quickLinkUrl);
            tx.put("bankBin", cfg.getVietQrBankBin());
            tx.put("bankName", cfg.getVietQrBankName());
            tx.put("accountNo", cfg.getVietQrAccountNo());
            tx.put("accountName", cfg.getVietQrAccountName());
            return tx;
        });
    }

    public Map<String, Object> uploadVietQrReceipt(AuthPrincipal principal, long maGiaoDichQR,
                                                   BigDecimal soTienChuyen, String ngayChuyenKhoanStr,
                                                   String fileName, byte[] imageBytes) throws Exception {
        String maSV = principal.getMaTaiKhoan();
        if (ngayChuyenKhoanStr != null && !ngayChuyenKhoanStr.isBlank()) {
            LocalDate transferDate = ValidationUtil.parseIsoDateOrThrow(ngayChuyenKhoanStr, "ngayChuyenKhoan");
            if (transferDate.isAfter(TimeUtil.today())) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Ngày chuyển khoản không được lớn hơn ngày hiện tại (UTC+07:00).");
            }
        }
        if (imageBytes == null || imageBytes.length == 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng tải lên ảnh biên lai chuyển khoản (.jpg/.png <= 5MB).");
        }
        // VAL-10: Magic Bytes JPEG/PNG & <= 5MB -> Private Storage
        FileStorageService.StoredFile stored = FileStorageService.getInstance()
                .store(fileName, imageBytes, FileStorageService.FileCategory.VIETQR_RECEIPT);

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> tx = FinanceDao.getInstance().findVietQrById(conn, maGiaoDichQR);
            if (tx == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy giao dịch VietQR #" + maGiaoDichQR + ".");
            }
            if (!maSV.equalsIgnoreCase(String.valueOf(tx.get("maSV")))) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Bạn không có quyền nộp biên lai cho giao dịch của sinh viên khác.");
            }
            if (!"Khởi tạo mã QR".equals(tx.get("trangThai"))) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Giao dịch #" + maGiaoDichQR + " đang ở trạng thái [" + tx.get("trangThai") + "], không thể nộp lại biên lai.");
            }
            if (FinanceDao.getInstance().hasPendingReconciliationForStudent(conn, maSV, maGiaoDichQR)) {
                throw AppException.of(ErrorCodes.ERR_FIN_001);
            }

            BigDecimal conNo = (BigDecimal) tx.get("congNoHienTai");
            BigDecimal amount = soTienChuyen != null ? soTienChuyen : (BigDecimal) tx.get("soTien");
            if (!ValidationUtil.isValidVndAmount(amount) || amount.compareTo(BigDecimal.ZERO) <= 0
                    || amount.compareTo(conNo) > 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Số tiền khai báo phải > 0 và <= số tiền còn nợ (" + conNo + " VNĐ).");
            }

            // Transition to 'Chờ đối soát' with UTC+07 CreatedAt; DO NOT reduce ConNo!
            FinanceDao.getInstance().submitVietQrReceipt(conn, maGiaoDichQR, amount, stored.getGuidFileName());
            return FinanceDao.getInstance().findVietQrById(conn, maGiaoDichQR);
        });
    }

    // ==================== API-068 & API-069: VietQR Queue & Reconciliation ====================

    public List<Map<String, Object>> listPendingVietQrQueue(String maHocKy, String trangThai) throws Exception {
        String effectiveStatus = (trangThai == null || trangThai.isBlank()) ? "Chờ đối soát" : trangThai.trim();
        try (Connection conn = DataSourceProvider.getConnection()) {
            return FinanceDao.getInstance().listVietQrQueue(conn, maHocKy, effectiveStatus);
        }
    }

    /**
     * API-069: Atomic VietQR reconciliation (CONFIRM_FULL / CONFIRM_PARTIAL / REJECT):
     * - Checks UNIQUE MaGDNganHang -> 409 ERR-FIN-002 (BR-11).
     * - CONFIRM_FULL (ConNo = 0): unlocks CoKhoaCongHocPhi = 0, generates BM-FIN-01.pdf via OpenPDF in Private Storage, logs AUDIT_LOG.
     * - CONFIRM_PARTIAL: reduces ConNo, sets TrangThaiCongNo = 'Thanh toán một phần'.
     * - REJECT: marks 'Từ chối đối soát'; if NOW >= (NgayHanChotHocPhi + 1d 00:00:00) -> immediately locks CoKhoaCongHocPhi = 1 (BR-23).
     */
    public Map<String, Object> reconcileVietQr(AuthPrincipal actor, long maGiaoDichQR,
                                               String actionRaw, String maGDNganHangRaw,
                                               BigDecimal soTienThucNhan, String lyDoTuChoiRaw) throws Exception {
        String action = req(actionRaw, "action").toUpperCase(Locale.ROOT);
        if ("PARTIAL".equals(action)) {
            action = "CONFIRM_PARTIAL";
        }
        if (!"CONFIRM_FULL".equals(action) && !"CONFIRM_PARTIAL".equals(action) && !"REJECT".equals(action)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Hành động đối soát chỉ chấp nhận CONFIRM_FULL, CONFIRM_PARTIAL hoặc REJECT.");
        }
        final String effectiveAction = action;

        Map<String, Object> reconciled = DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> tx = FinanceDao.getInstance().findVietQrById(conn, maGiaoDichQR);
            if (tx == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy giao dịch VietQR #" + maGiaoDichQR + ".");
            }
            if (!"Chờ đối soát".equals(tx.get("trangThai"))) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Giao dịch #" + maGiaoDichQR + " đã được xử lý trước đó (" + tx.get("trangThai") + ").");
            }

            long maCongNo = ((Number) tx.get("maCongNo")).longValue();
            Map<String, Object> debt = FinanceDao.getInstance().findDebtById(conn, maCongNo);
            String maSV = String.valueOf(debt.get("maSV"));
            BigDecimal conNo = (BigDecimal) debt.get("conNo");
            BigDecimal tongPhaiThu = (BigDecimal) debt.get("tongPhaiThu");
            BigDecimal daTT = (BigDecimal) debt.get("daThanhToan");

            if ("REJECT".equals(effectiveAction)) {
                String lyDo = req(lyDoTuChoiRaw, "lyDoTuChoi");
                if (lyDo.length() > 300) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Lý do từ chối tối đa 300 ký tự.");
                }
                FinanceDao.getInstance().rejectVietQr(conn, maGiaoDichQR, actor.getMaTaiKhoan(), lyDo);

                // BR-23: If rejected at or after 00:00:00 past NgayHanChotHocPhi -> immediately lock portal
                boolean lockedNow = false;
                String hanChotStr = (String) debt.get("ngayHanChotHocPhi");
                if (conNo.compareTo(BigDecimal.ZERO) > 0
                        && !"Đã tốt nghiệp".equals(debt.get("trangThaiHocVu"))
                        && hanChotStr != null && !hanChotStr.isBlank()) {
                    LocalDate hanChot = LocalDate.parse(hanChotStr, TimeUtil.DATE_FORMATTER);
                    if (WorkingHoursCalculator.isPastTuitionDeadline(TimeUtil.nowLocal(), hanChot)) {
                        FinanceDao.getInstance().setPortalFeeLock(conn, maSV, true);
                        lockedNow = true;
                    }
                }

                AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), actor.getMaTaiKhoan(),
                        "Từ chối đối soát VietQR", "GIAO_DICH_VIETQR", String.valueOf(maGiaoDichQR),
                        Map.of("trangThai", "Chờ đối soát", "conNo", conNo),
                        Map.of("trangThai", "Từ chối đối soát", "portalLockedImmediately", lockedNow), lyDo);

                Map<String, Object> out = FinanceDao.getInstance().findVietQrById(conn, maGiaoDichQR);
                out.put("conNo", conNo);
                out.put("trangThaiCongNo", debt.get("trangThaiCongNo"));
                out.put("portalLocked", lockedNow);
                return out;
            }

            // CONFIRM_FULL or CONFIRM_PARTIAL
            if (!ValidationUtil.isValidBankTransactionId(maGDNganHangRaw)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Mã giao dịch ngân hàng (maGDNganHang) phải dài 1–50 ký tự, không khoảng trắng đầu/cuối (VAL-13).");
            }
            if (FinanceDao.getInstance().existsBankTransactionId(conn, maGDNganHangRaw)) {
                throw AppException.of(ErrorCodes.ERR_FIN_002);
            }
            if (soTienThucNhan == null || !ValidationUtil.isValidVndAmount(soTienThucNhan)
                    || soTienThucNhan.compareTo(BigDecimal.ZERO) <= 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Số tiền thực nhận (soTienThucNhan) phải > 0 VNĐ (VAL-08).");
            }
            if ("CONFIRM_FULL".equals(effectiveAction) && soTienThucNhan.compareTo(conNo) != 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Đối soát CONFIRM_FULL yêu cầu soTienThucNhan (" + soTienThucNhan
                                + ") phải bằng đúng số còn nợ (" + conNo + " VNĐ).");
            }
            if ("CONFIRM_PARTIAL".equals(effectiveAction) && soTienThucNhan.compareTo(conNo) >= 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Đối soát CONFIRM_PARTIAL yêu cầu soTienThucNhan phải nhỏ hơn số còn nợ (" + conNo + " VNĐ).");
            }

            try {
                FinanceDao.getInstance().confirmVietQr(conn, maGiaoDichQR, actor.getMaTaiKhoan(),
                        maGDNganHangRaw, soTienThucNhan);
            } catch (SQLException ex) {
                if (ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627) {
                    throw AppException.of(ErrorCodes.ERR_FIN_002);
                }
                throw ex;
            }

            BigDecimal newDaTT = daTT.add(soTienThucNhan);
            BigDecimal newConNo = ValidationUtil.calculateRemainingDebt(tongPhaiThu, newDaTT);
            boolean paidFull = newConNo.compareTo(BigDecimal.ZERO) == 0;
            String newDebtStatus = paidFull ? "Đã thanh toán đủ" : "Thanh toán một phần";

            String receiptFileGuid = null;
            boolean portalUnlocked = false;
            if (paidFull) {
                // Generate Electronic Tuition Receipt BM-FIN-01.pdf via OpenPDF -> Private Storage
                ReceiptPdfGenerator.ReceiptData pdfData = buildReceiptData(
                        debt, String.valueOf(tx.get("maThamChieuQR")), maGDNganHangRaw,
                        TimeUtil.nowIso(), actor.getHoTen() + " (" + actor.getMaTaiKhoan() + ")",
                        newDaTT, newConNo);
                byte[] pdfBytes = ReceiptPdfGenerator.generateReceiptPdf(pdfData);
                FileStorageService.StoredFile storedPdf = FileStorageService.getInstance()
                        .storeGeneratedReceiptPdf(pdfBytes, null);
                receiptFileGuid = storedPdf.getGuidFileName();

                // Auto unlock portal if no other overdue unpaid debts exist
                if (!FinanceDao.getInstance().hasOtherOverdueUnpaidDebts(conn, maSV, maCongNo, TimeUtil.today())) {
                    FinanceDao.getInstance().setPortalFeeLock(conn, maSV, false);
                    portalUnlocked = true;
                }
            }

            FinanceDao.getInstance().updateDebtPaymentAndReceipt(conn, maCongNo, newDaTT, newConNo,
                    newDebtStatus, receiptFileGuid);

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), actor.getMaTaiKhoan(),
                    paidFull ? "Đối soát gạch nợ VietQR đủ 100%" : "Đối soát gạch nợ VietQR một phần",
                    "GIAO_DICH_VIETQR", String.valueOf(maGiaoDichQR),
                    Map.of("trangThai", "Chờ đối soát", "daThanhToan", daTT, "conNo", conNo),
                    Map.of("trangThai", "Đã xác nhận", "maGDNganHang", maGDNganHangRaw,
                            "soTienThucNhan", soTienThucNhan, "conNo", newConNo,
                            "trangThaiCongNo", newDebtStatus, "fileBienLaiPDF", String.valueOf(receiptFileGuid),
                            "portalUnlocked", portalUnlocked),
                    "Kế toán đối soát sao kê VietQR (BR-11 / UC-28 / API-069).");

            Map<String, Object> out = FinanceDao.getInstance().findVietQrById(conn, maGiaoDichQR);
            out.put("conNo", newConNo);
            out.put("trangThaiCongNo", newDebtStatus);
            out.put("portalUnlocked", portalUnlocked);
            out.put("fileBienLaiPDF", receiptFileGuid);
            return out;
        });
        AnalyticsService.getInstance().invalidateCache();
        return reconciled;
    }

    // ==================== API-067: Download Electronic Receipt PDF (BM-FIN-01) ====================

    public static final class ReceiptPdfDownload {
        public final byte[] bytes;
        public final String fileName;

        public ReceiptPdfDownload(byte[] bytes, String fileName) {
            this.bytes = bytes;
            this.fileName = fileName;
        }
    }

    public ReceiptPdfDownload getReceiptPdf(AuthPrincipal principal, long maCongNo) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            Map<String, Object> debt = FinanceDao.getInstance().findDebtById(conn, maCongNo);
            if (debt == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy bảng kê công nợ #" + maCongNo + ".");
            }
            String ownerMaSV = String.valueOf(debt.get("maSV"));
            boolean isOwner = ownerMaSV.equalsIgnoreCase(principal.getMaTaiKhoan());
            boolean isAccountantOrAuditor = principal.hasAnyPermission(
                    "FIN_VIETQR_RECONCILE", "FIN_REFUND_PROCESS", "FIN_FEE_CONFIG", "AUDIT_VIEW");
            if (!isOwner && !isAccountantOrAuditor) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Chỉ chủ sở hữu sinh viên hoặc Phòng Kế toán mới có quyền tải Biên lai điện tử này.");
            }
            BigDecimal conNo = (BigDecimal) debt.get("conNo");
            String existingGuid = (String) debt.get("fileBienLaiPDF");
            if (conNo.compareTo(BigDecimal.ZERO) > 0 && (existingGuid == null || existingGuid.isBlank())) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Công nợ #" + maCongNo + " chưa được thanh toán đủ 100%, chưa thể xuất Biên lai điện tử.");
            }

            if (existingGuid != null && !existingGuid.isBlank()) {
                Path existingPath = FileStorageService.getInstance().locateExistingFile(existingGuid);
                if (existingPath != null && Files.isRegularFile(existingPath)) {
                    return new ReceiptPdfDownload(Files.readAllBytes(existingPath), existingGuid);
                }
            }

            // Generate on-demand if DB has receipt marker (e.g. seeded demo row) but file not yet materialized on disk
            Map<String, Object> lastTx = FinanceDao.getInstance().findLatestConfirmedVietQrForDebt(conn, maCongNo);
            String qrRef = lastTx != null ? String.valueOf(lastTx.get("maThamChieuQR")) : ("CN-" + maCongNo);
            String bankId = lastTx != null ? String.valueOf(lastTx.get("maGDNganHang")) : "SETTLED";
            String reconciledAt = lastTx != null ? String.valueOf(lastTx.get("thoiGianDoiSoat")) : TimeUtil.nowIso();
            String accountant = lastTx != null ? String.valueOf(lastTx.get("nguoiDoiSoat")) : "Phòng Kế toán – University Portal";

            ReceiptPdfGenerator.ReceiptData pdfData = buildReceiptData(
                    debt, qrRef, bankId, reconciledAt, accountant, (BigDecimal) debt.get("daThanhToan"), conNo);
            byte[] pdfBytes = ReceiptPdfGenerator.generateReceiptPdf(pdfData);
            FileStorageService.StoredFile stored = FileStorageService.getInstance()
                    .storeGeneratedReceiptPdf(pdfBytes, existingGuid);
            if (existingGuid == null || existingGuid.isBlank()) {
                FinanceDao.getInstance().updateDebtPaymentAndReceipt(conn, maCongNo,
                        (BigDecimal) debt.get("daThanhToan"), conNo,
                        String.valueOf(debt.get("trangThaiCongNo")), stored.getGuidFileName());
            }
            return new ReceiptPdfDownload(pdfBytes, stored.getGuidFileName());
        }
    }

    // ==================== API-071: Refund Processing (PHIEU_HOAN_PHI) ====================

    public List<Map<String, Object>> listRefunds(AuthPrincipal principal, String maHocKy, String trangThai)
            throws Exception {
        boolean isAccountantOrViewer = principal.hasAnyPermission(
                "FIN_REFUND_PROCESS", "FIN_VIETQR_RECONCILE", "DASHBOARD_BI_VIEW", "AUDIT_VIEW");
        String svScope = isAccountantOrViewer ? null : principal.getMaTaiKhoan();
        try (Connection conn = DataSourceProvider.getConnection()) {
            return FinanceDao.getInstance().listRefunds(conn, maHocKy, svScope, trangThai);
        }
    }

    public Map<String, Object> processRefund(AuthPrincipal actor, int maPhieuHoan,
                                             String hinhThucRaw, String ghiChuRaw) throws Exception {
        String hinhThuc = req(hinhThucRaw, "hinhThucXuLy").toUpperCase(Locale.ROOT);
        if ("KHAU_TRU".equals(hinhThuc)) {
            hinhThuc = "KHAU_TRU_KY_SAU";
        } else if ("HOAN_TIEN".equals(hinhThuc)) {
            hinhThuc = "CHI_HOAN_TIEN";
        }
        if (!"KHAU_TRU_KY_SAU".equals(hinhThuc) && !"CHI_HOAN_TIEN".equals(hinhThuc)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Hình thức xử lý hoàn phí chỉ chấp nhận KHAU_TRU_KY_SAU hoặc CHI_HOAN_TIEN.");
        }
        final String effectiveHinhThuc = hinhThuc;
        String ghiChu = req(ghiChuRaw, "ghiChuChungTu");
        if (ghiChu.length() > 300) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Ghi chú chứng từ hoàn phí tối đa 300 ký tự.");
        }

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = FinanceDao.getInstance().findRefundById(conn, maPhieuHoan);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy phiếu hoàn phí #" + maPhieuHoan + ".");
            }
            String curStatus = String.valueOf(old.get("trangThai"));
            if (!"Chờ KT xử lý".equals(curStatus) && !"Chờ Kế toán xử lý".equals(curStatus)) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Phiếu hoàn phí #" + maPhieuHoan + " đã được chốt xử lý trước đó (" + curStatus + ").");
            }

            String nextStatus = "KHAU_TRU_KY_SAU".equals(effectiveHinhThuc) ? "Đã khấu trừ kỳ sau" : "Đã chi hoàn tiền";
            FinanceDao.getInstance().updateRefundProcessed(conn, maPhieuHoan, actor.getMaTaiKhoan(), nextStatus, ghiChu);

            String appliedNextSemester = null;
            if ("KHAU_TRU_KY_SAU".equals(effectiveHinhThuc)) {
                appliedNextSemester = FinanceDao.getInstance().applyCarryOverToNextSemesterDebt(
                        conn,
                        String.valueOf(old.get("maSV")),
                        String.valueOf(old.get("maHocKy")),
                        (BigDecimal) old.get("soTienHoan")
                );
            }

            // Update source CONG_NO_HOC_KY status out of 'Có số dư chờ hoàn' without deleting any receipt (BR-22)
            long maCongNo = ((Number) old.get("maCongNo")).longValue();
            Map<String, Object> srcDebt = FinanceDao.getInstance().findDebtById(conn, maCongNo);
            if (srcDebt != null && "Có số dư chờ hoàn".equals(srcDebt.get("trangThaiCongNo"))) {
                BigDecimal conNo = (BigDecimal) srcDebt.get("conNo");
                BigDecimal daTT = (BigDecimal) srcDebt.get("daThanhToan");
                String nextDebtStatus = conNo.compareTo(BigDecimal.ZERO) == 0 ? "Đã thanh toán đủ"
                        : (daTT.compareTo(BigDecimal.ZERO) > 0 ? "Thanh toán một phần" : "Chờ thanh toán");
                FinanceDao.getInstance().updateDebtPaymentAndReceipt(conn, maCongNo, daTT, conNo, nextDebtStatus, null);
            }

            Map<String, Object> updated = FinanceDao.getInstance().findRefundById(conn, maPhieuHoan);
            updated.put("appliedNextSemester", appliedNextSemester);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), actor.getMaTaiKhoan(),
                    "Xử lý Phiếu Hoàn phí", "PHIEU_HOAN_PHI", String.valueOf(maPhieuHoan),
                    Map.of("trangThai", curStatus),
                    Map.of("trangThai", nextStatus, "hinhThuc", effectiveHinhThuc,
                            "soTienHoan", old.get("soTienHoan"), "appliedNextSemester", String.valueOf(appliedNextSemester)),
                    ghiChu);
            return updated;
        });
    }

    // ==================== API-072: Lecturer Payroll Settlement & Excel Export ====================

    public List<Map<String, Object>> getPayrollRows(AuthPrincipal principal, String maHocKyRaw, String maKhoa)
            throws Exception {
        boolean fullAccess = principal.hasAnyPermission("FIN_PAYROLL_SETTLE", "DASHBOARD_BI_VIEW", "AUDIT_VIEW");
        String gvScope = fullAccess ? null : principal.getMaTaiKhoan();
        try (Connection conn = DataSourceProvider.getConnection()) {
            return computePayrollRowsForSelection(conn, maHocKyRaw, maKhoa, gvScope, null);
        }
    }

    private List<Map<String, Object>> computePayrollRowsForSelection(
            Connection conn, String maHocKyRaw, String maKhoa, String gvScope,
            List<Map<String, Object>> preloadedFeeConfigs) throws Exception {
        if (maHocKyRaw != null && "ALL".equalsIgnoreCase(maHocKyRaw.trim())) {
            List<Map<String, Object>> configs = preloadedFeeConfigs != null
                    ? preloadedFeeConfigs
                    : FinanceDao.getInstance().listAllFeeConfigs(conn);
            List<Map<String, Object>> combined = new ArrayList<>();
            for (Map<String, Object> cfg : configs) {
                String hk = asStr(cfg.get("maHocKy"));
                if (hk.isBlank()) continue;
                List<Map<String, Object>> semRows = FinanceDao.getInstance().computePayrollRows(conn, hk, maKhoa, gvScope);
                for (Map<String, Object> row : semRows) {
                    int tiet = row.get("tongTietThucDay") instanceof Number ? ((Number) row.get("tongTietThucDay")).intValue() : 0;
                    int ca = row.get("tongCaCoiThi") instanceof Number ? ((Number) row.get("tongCaCoiThi")).intValue() : 0;
                    if (tiet > 0 || ca > 0) {
                        combined.add(row);
                    }
                }
            }
            if (!combined.isEmpty()) {
                return combined;
            }
            String fallbackHk = StudentDao.getInstance().findCurrentActiveSemesterCode(conn);
            return fallbackHk == null ? List.of()
                    : FinanceDao.getInstance().computePayrollRows(conn, fallbackHk, maKhoa, gvScope);
        }

        String maHK = (maHocKyRaw == null || maHocKyRaw.isBlank())
                ? StudentDao.getInstance().findCurrentActiveSemesterCode(conn)
                : maHocKyRaw.trim().toUpperCase(Locale.ROOT);
        if (maHK == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy học kỳ quyết toán thù lao.");
        }
        return FinanceDao.getInstance().computePayrollRows(conn, maHK, maKhoa, gvScope);
    }

    public byte[] exportPayrollXlsx(AuthPrincipal principal, String maHocKyRaw, String maKhoa) throws Exception {
        List<Map<String, Object>> rows = getPayrollRows(principal, maHocKyRaw, maKhoa);
        String hkLabel = (maHocKyRaw == null || maHocKyRaw.isBlank()) ? "HienHanh" : maHocKyRaw.trim().toUpperCase(Locale.ROOT);

        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("QuyetToanThuLao_" + hkLabel);

            CellStyle boldStyle = wb.createCellStyle();
            Font boldFont = wb.createFont();
            boldFont.setBold(true);
            boldStyle.setFont(boldFont);

            CellStyle moneyStyle = wb.createCellStyle();
            DataFormat fmt = wb.createDataFormat();
            moneyStyle.setDataFormat(fmt.getFormat("#,##0"));

            CellStyle totalMoneyStyle = wb.createCellStyle();
            totalMoneyStyle.setFont(boldFont);
            totalMoneyStyle.setDataFormat(fmt.getFormat("#,##0"));

            String[] headers = {
                    "STT", "Mã GV", "Họ và tên", "Khoa", "Học kỳ", "Học vị",
                    "Tiết LHP gốc", "Tiết báo nghỉ", "Tiết dạy bù duyệt",
                    "Tổng tiết thực dạy", "Đơn giá/tiết (BR-09)", "Tổng ca coi thi",
                    "Đơn giá/ca coi thi (BR-09)", "Thành tiền (VNĐ)"
            };
            Row hRow = sheet.createRow(0);
            for (int c = 0; c < headers.length; c++) {
                Cell cell = hRow.createCell(c);
                cell.setCellValue(headers[c]);
                cell.setCellStyle(boldStyle);
            }

            BigDecimal grandTotal = BigDecimal.ZERO;
            int rIdx = 1;
            for (Map<String, Object> item : rows) {
                Row r = sheet.createRow(rIdx);
                r.createCell(0).setCellValue(rIdx);
                r.createCell(1).setCellValue(asStr(item.get("maGV")));
                r.createCell(2).setCellValue(asStr(item.get("hoTen")));
                r.createCell(3).setCellValue(asStr(item.get("maKhoa")));
                r.createCell(4).setCellValue(asStr(item.get("maHocKy")));
                r.createCell(5).setCellValue(asStr(item.get("hocVi")));
                r.createCell(6).setCellValue(((Number) item.get("tietLopGoc")).intValue());
                r.createCell(7).setCellValue(((Number) item.get("tietNghi")).intValue());
                r.createCell(8).setCellValue(((Number) item.get("tietDayBuDaDuyet")).intValue());
                r.createCell(9).setCellValue(((Number) item.get("tongTietThucDay")).intValue());

                Cell cRate = r.createCell(10);
                cRate.setCellValue(((BigDecimal) item.get("donGiaTiet")).doubleValue());
                cRate.setCellStyle(moneyStyle);

                r.createCell(11).setCellValue(((Number) item.get("tongCaCoiThi")).intValue());

                Cell cProcRate = r.createCell(12);
                cProcRate.setCellValue(((BigDecimal) item.get("donGiaCoiThi")).doubleValue());
                cProcRate.setCellStyle(moneyStyle);

                BigDecimal thanhTien = (BigDecimal) item.get("thanhTien");
                grandTotal = grandTotal.add(thanhTien);
                Cell cTotal = r.createCell(13);
                cTotal.setCellValue(thanhTien.doubleValue());
                cTotal.setCellStyle(moneyStyle);
                rIdx++;
            }

            Row sumRow = sheet.createRow(rIdx + 1);
            Cell lbl = sumRow.createCell(12);
            lbl.setCellValue("TỔNG CỘNG:");
            lbl.setCellStyle(boldStyle);
            Cell val = sumRow.createCell(13);
            val.setCellValue(grandTotal.doubleValue());
            val.setCellStyle(totalMoneyStyle);

            for (int c = 0; c < headers.length; c++) {
                sheet.setColumnWidth(c, (c == 2 || c == 13) ? 6500 : 4200);
            }
            wb.write(baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new AppException(500, "ERR-SYS-500", "Lỗi xuất bảng quyết toán thù lao Giảng viên (.xlsx).");
        }
    }

    // ==================== API-070: Background Scheduler Jobs (UC-29) ====================

    /**
     * Job 1: Runs at 00:00:00 daily (UTC+07:00) in batches of 1,000 rows/transaction.
     * Sets TAI_KHOAN.CoKhoaCongHocPhi = 1 for overdue unpaid students (excluding Đã tốt nghiệp & on-time Chờ đối soát).
     * STRICTLY NEVER touches CoCamThi.
     */
    public int runScanOverdueFeeLock00h() {
        LocalDate todayVn = TimeUtil.today();
        int totalLocked = 0;
        try {
            while (true) {
                int lockedInBatch = DataSourceProvider.inTransaction(conn -> {
                    List<String> targets = FinanceDao.getInstance()
                            .findOverdueUnpaidStudentAccounts(conn, todayVn, SCHEDULER_BATCH_SIZE);
                    if (targets.isEmpty()) {
                        return 0;
                    }
                    return FinanceDao.getInstance().lockAccountsBatch(conn, targets);
                });
                totalLocked += lockedInBatch;
                if (lockedInBatch < SCHEDULER_BATCH_SIZE) {
                    break;
                }
            }
            LOG.info("[API-070 Job 1] scanOverdueFeeLock00h(date={}) completed: locked {} student accounts.",
                    todayVn, totalLocked);
        } catch (Exception e) {
            LOG.error("[API-070 Job 1] scanOverdueFeeLock00h failed: {}", e.getMessage(), e);
        }
        return totalLocked;
    }

    /**
     * Job 2: Runs every 15 minutes (UTC+07:00) in batches of 1,000 rows/transaction.
     * Calculates administrative working hours excluding Sat/Sun & LichNghiLeJSON; flags CoQuaHan24h = 1 if > 24.0h.
     */
    public int runMarkOverdue24hWorkingHours() {
        LocalDateTime nowVn = TimeUtil.nowLocal();
        int totalMarked = 0;
        try {
            List<Long> overdueIds = new ArrayList<>();
            try (Connection conn = DataSourceProvider.getConnection()) {
                List<FinanceDao.PendingVietQrCheckRow> pending = FinanceDao.getInstance().listPendingVietQrFor24hCheck(conn);
                for (FinanceDao.PendingVietQrCheckRow r : pending) {
                    List<ScheduleConflictUtil.HolidayItem> holidays = WorkingHoursCalculator.parseHolidaysJson(r.lichNghiLeJson);
                    if (WorkingHoursCalculator.isOverdue24hWorkingHours(r.createdAt, nowVn, holidays)) {
                        overdueIds.add(r.maGiaoDichQR);
                    }
                }
            }
            for (int i = 0; i < overdueIds.size(); i += SCHEDULER_BATCH_SIZE) {
                List<Long> chunk = overdueIds.subList(i, Math.min(i + SCHEDULER_BATCH_SIZE, overdueIds.size()));
                totalMarked += DataSourceProvider.inTransaction(conn ->
                        FinanceDao.getInstance().markVietQrOverdue24hBatch(conn, chunk));
            }
            if (totalMarked > 0) {
                LOG.info("[API-070 Job 2] markOverdue24hWorkingHours(now={}) flagged {} pending VietQR transactions (>24h LV).",
                        TimeUtil.formatIso(nowVn), totalMarked);
            }
        } catch (Exception e) {
            LOG.error("[API-070 Job 2] markOverdue24hWorkingHours failed: {}", e.getMessage(), e);
        }
        return totalMarked;
    }

    // ==================== Private Helpers ====================

    private static String generateUniqueQrRef(Connection conn, String maHK, String maSV) throws SQLException {
        for (int attempt = 0; attempt < 20; attempt++) {
            String candidate = VietQrEmvCoUtil.generateReference(maHK, maSV);
            if (!FinanceDao.getInstance().existsVietQrRef(conn, candidate)) {
                return candidate;
            }
        }
        throw new AppException(500, "ERR-SYS-500", "Không thể sinh mã tham chiếu VietQR duy nhất, vui lòng thử lại.");
    }

    private static BigDecimal computeTongPhaiThu(BigDecimal hocPhiTC, BigDecimal phiBHYT, BigDecimal phiBHTN,
                                                 BigDecimal tienMienGiam, BigDecimal khauTruKyTruoc) {
        BigDecimal total = nz(hocPhiTC).add(nz(phiBHYT)).add(nz(phiBHTN))
                .subtract(nz(tienMienGiam)).subtract(nz(khauTruKyTruoc));
        return total.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : total;
    }

    private static String resolveDebtStatusAfterAdjustment(String currentStatus, BigDecimal newTong,
                                                           BigDecimal daTT, BigDecimal newConNo) {
        if ("Tạm tính".equals(currentStatus)) return "Tạm tính";
        if (daTT.compareTo(newTong) > 0) return "Có số dư chờ hoàn";
        if (newConNo.compareTo(BigDecimal.ZERO) == 0 && (daTT.compareTo(BigDecimal.ZERO) > 0 || newTong.compareTo(BigDecimal.ZERO) == 0)) {
            return "Đã thanh toán đủ";
        }
        if (daTT.compareTo(BigDecimal.ZERO) > 0) return "Thanh toán một phần";
        return "Chờ thanh toán";
    }

    private static ReceiptPdfGenerator.ReceiptData buildReceiptData(Map<String, Object> debt, String qrRef,
                                                                    String bankTxId, String reconciledAt,
                                                                    String accountant, BigDecimal daTT, BigDecimal conNo) {
        ReceiptPdfGenerator.ReceiptData d = new ReceiptPdfGenerator.ReceiptData();
        d.maCongNo = ((Number) debt.get("maCongNo")).longValue();
        d.soBienLai = "BL-STU-" + d.maCongNo + "-" + TimeUtil.today().getYear();
        d.maSV = String.valueOf(debt.get("maSV"));
        d.hoTenSV = String.valueOf(debt.get("hoTenSV"));
        d.maLopHC = String.valueOf(debt.get("maLopHC"));
        d.maHocKy = String.valueOf(debt.get("maHocKy"));
        d.namHoc = String.valueOf(debt.get("namHoc"));
        d.maThamChieuQR = qrRef;
        d.maGDNganHang = bankTxId;
        d.thoiGianDoiSoat = reconciledAt;
        d.nguoiDoiSoat = accountant;
        d.hocPhiTC = (BigDecimal) debt.get("hocPhiTC");
        d.phiBHYT = (BigDecimal) debt.get("phiBHYT");
        d.coDangKyBHTN = Boolean.TRUE.equals(debt.get("coDangKyBHTN"));
        d.phiBHTN = (BigDecimal) debt.get("phiBHTN");
        d.tienMienGiam = (BigDecimal) debt.get("tienMienGiam");
        d.khauTruKyTruoc = (BigDecimal) debt.get("khauTruKyTruoc");
        d.tongPhaiThu = (BigDecimal) debt.get("tongPhaiThu");
        d.daThanhToan = daTT;
        d.conNo = conNo;
        return d;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, BigDecimal> extractDinhMucRates(Map<String, Object> body) {
        Map<String, BigDecimal> rates = new LinkedHashMap<>();
        Object nested = body.get("dinhMucThuLaoTheoHocVi");
        if (nested == null) nested = body.get("dinhMucThuLao");
        if (nested instanceof Map<?, ?>) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) nested).entrySet()) {
                rates.put(String.valueOf(e.getKey()), parseDecimal(e.getValue(), String.valueOf(e.getKey())));
            }
        } else if (nested instanceof List<?>) {
            for (Object item : (List<?>) nested) {
                if (item instanceof Map<?, ?>) {
                    Map<String, Object> row = (Map<String, Object>) item;
                    String key = firstNonBlank(asStr(row.get("hocVi")), asStr(row.get("key")));
                    BigDecimal val = parseDecimal(row.get("donGia") != null ? row.get("donGia") : row.get("value"), key);
                    if (!key.isEmpty()) rates.put(key, val);
                }
            }
        } else {
            // Flat Portal 2 FeeConfigDto format
            putIfPresent(rates, "CuNhan", body.get("dinhMucCuNhan"));
            putIfPresent(rates, "ThacSi", body.get("dinhMucThacSi"));
            putIfPresent(rates, "TienSi", body.get("dinhMucTienSi"));
            putIfPresent(rates, "PGS", body.get("dinhMucPGS"));
            putIfPresent(rates, "GS", body.get("dinhMucGS"));
        }
        if (rates.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu cấu hình định mức thù lao theo học vị (DinhMucThuLaoJSON).");
        }
        return rates;
    }

    private static void putIfPresent(Map<String, BigDecimal> target, String key, Object raw) {
        if (raw != null) {
            target.put(key, parseDecimal(raw, key));
        }
    }

    private static BigDecimal requirePositiveVnd(Object raw, String field, boolean allowZero) {
        BigDecimal v = parseDecimal(raw, field);
        if (v == null || !ValidationUtil.isValidVndAmount(v)
                || (!allowZero && v.compareTo(BigDecimal.ZERO) <= 0)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Trường [" + field + "] phải là số tiền VNĐ hợp lệ " + (allowZero ? "(>= 0)" : "(> 0)") + " theo VAL-08.");
        }
        return v;
    }

    private static BigDecimal parseDecimal(Object raw, String field) {
        if (raw == null) return null;
        if (raw instanceof BigDecimal) return (BigDecimal) raw;
        if (raw instanceof Number) return new BigDecimal(String.valueOf(raw));
        String s = String.valueOf(raw).trim();
        if (s.isEmpty()) return null;
        try {
            return new BigDecimal(s.replace(',', '.'));
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Trường [" + field + "] không phải giá trị số hợp lệ.");
        }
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

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
