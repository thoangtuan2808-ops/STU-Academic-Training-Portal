package vn.edu.stu.portal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.GradeCalculationUtil;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.ExamDao;
import vn.edu.stu.portal.dao.LecturerDao;
import vn.edu.stu.portal.dao.StudentDao;
import vn.edu.stu.portal.dao.ThesisDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Business service for Module 7 Part D: Independent Thesis Batches (DotSo 1..12, default May/Nov),
 * N:N Thesis Topic Assignment (requires CoDatTienTN == 1), Advisor Defense Eligibility Approval,
 * 3-Component Grading (= 100%, BR-14 rounding) + Atomic CPA Recalculation (UNION ALL),
 * and Annual Default Thesis Batch Scheduler Job (UC-42 | API-100..103).
 */
public class ThesisService {

    private static final Logger LOG = LoggerFactory.getLogger(ThesisService.class);
    private static final Set<String> VALID_BATCH_STATUSES = Set.of(
            "Kế hoạch", "Đang mở", "Đã khóa đăng ký", "Đã hoàn tất"
    );

    private static volatile ThesisService instance;

    public static ThesisService getInstance() {
        if (instance == null) {
            synchronized (ThesisService.class) {
                if (instance == null) {
                    instance = new ThesisService();
                }
            }
        }
        return instance;
    }

    // ==================== API-100: Independent Thesis Batches (DotSo 1..12) ====================

    public List<Map<String, Object>> listBatches(Integer namToChuc, String trangThaiDot) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return ThesisDao.getInstance().listBatches(conn, namToChuc, trangThaiDot);
        }
    }

    public Map<String, Object> createBatch(AuthPrincipal actor, Integer namToChuc, Integer dotSo,
                                           String ngayMoMacDinhRaw, String dotMoKhoaLuanRaw,
                                           String ngayMoDKRaw, String hanNopLVRaw, String ngayBaoVeRaw,
                                           String trangThaiDotRaw) throws Exception {
        if (namToChuc == null || namToChuc < 2000 || namToChuc > 2100) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Năm tổ chức Khóa luận phải nằm trong [2000..2100].");
        }
        if (dotSo == null || dotSo < 1 || dotSo > 12) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Số đợt Khóa luận (dotSo) phải nằm trong [1..12] (mặc định Đợt 1 Tháng 5 & Đợt 2 Tháng 11).");
        }

        // Resolve default open dates if caller leaves ngayMoDKDeTai blank for Dot 1 / Dot 2
        LocalDate ngayMoDK;
        if (ngayMoDKRaw != null && !ngayMoDKRaw.isBlank()) {
            ngayMoDK = ValidationUtil.parseIsoDateOrThrow(ngayMoDKRaw, "ngayMoDKDeTai");
        } else if (dotSo == 1) {
            ngayMoDK = LocalDate.of(namToChuc, 5, 1);
        } else if (dotSo == 2) {
            ngayMoDK = LocalDate.of(namToChuc, 11, 1);
        } else {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Đợt bổ sung (dotSo = " + dotSo + ") bắt buộc nhập ngayMoDKDeTai (YYYY-MM-DD).");
        }
        LocalDate hanNopLV = ValidationUtil.parseIsoDateOrThrow(hanNopLVRaw, "hanNopLV");
        LocalDate ngayBaoVe = ValidationUtil.parseIsoDateOrThrow(ngayBaoVeRaw, "ngayBaoVeDuKien");

        // FRS Table 8.5: ngayMoDKDeTai < hanNopLV < ngayBaoVeDuKien
        if (!ngayMoDK.isBefore(hanNopLV) || !hanNopLV.isBefore(ngayBaoVe)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Mốc thời gian đợt Khóa luận bắt buộc thỏa ngayMoDKDeTai < hanNopLV < ngayBaoVeDuKien (VAL-01).");
        }

        String ngayMoMacDinh;
        if (ngayMoMacDinhRaw != null && !ngayMoMacDinhRaw.isBlank()) {
            ngayMoMacDinh = ngayMoMacDinhRaw.trim();
            if (!ngayMoMacDinh.matches("^[0-1][0-9]-[0-3][0-9]$")) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "ngayMoMacDinh phải có định dạng MM-DD (VD: 05-01, 11-01).");
            }
        } else if (dotSo == 1) {
            ngayMoMacDinh = "05-01";
        } else if (dotSo == 2) {
            ngayMoMacDinh = "11-01";
        } else {
            ngayMoMacDinh = String.format("%02d-%02d", ngayMoDK.getMonthValue(), ngayMoDK.getDayOfMonth());
        }

        String tenDot = (dotMoKhoaLuanRaw != null && !dotMoKhoaLuanRaw.isBlank())
                ? dotMoKhoaLuanRaw.trim()
                : buildDefaultBatchTitle(namToChuc, dotSo, ngayMoDK);
        if (tenDot.length() > 100) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tên đợt Khóa luận tối đa 100 ký tự.");
        }

        String trangThai = (trangThaiDotRaw != null && !trangThaiDotRaw.isBlank())
                ? trangThaiDotRaw.trim()
                : (!TimeUtil.today().isBefore(ngayMoDK) ? "Đang mở" : "Kế hoạch");
        if (!VALID_BATCH_STATUSES.contains(trangThai)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Trạng thái đợt Khóa luận không hợp lệ. Chỉ nhận: " + VALID_BATCH_STATUSES);
        }

        return DataSourceProvider.inTransaction(conn -> {
            if (ThesisDao.getInstance().existsBatchByYearAndDot(conn, namToChuc, dotSo)) {
                throw AppException.of(ErrorCodes.ERR_DATA_001,
                        "Đợt Khóa luận số " + dotSo + " của năm " + namToChuc + " đã tồn tại (UNIQUE NamToChuc, DotSo).");
            }
            int id = ThesisDao.getInstance().insertBatch(
                    conn, namToChuc, dotSo, ngayMoMacDinh, tenDot, ngayMoDK, hanNopLV, ngayBaoVe, trangThai
            );
            Map<String, Object> created = ThesisDao.getInstance().findBatchById(conn, id);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Khởi tạo Đợt Khóa luận Tốt nghiệp", "KHOA_LUAN_TOT_NGHIEP", String.valueOf(id),
                    null, created, "Mở đợt Khóa luận độc lập học kỳ (UC-42 / API-100).");
            return created;
        });
    }

    public Map<String, Object> updateBatch(AuthPrincipal actor, int maKhoaLuan, String dotMoKhoaLuanRaw,
                                           String ngayMoDKRaw, String hanNopLVRaw, String ngayBaoVeRaw,
                                           String trangThaiDotRaw) throws Exception {
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> old = ThesisDao.getInstance().findBatchById(conn, maKhoaLuan);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy đợt Khóa luận #" + maKhoaLuan + ".");
            }
            String tenDot = (dotMoKhoaLuanRaw != null && !dotMoKhoaLuanRaw.isBlank())
                    ? dotMoKhoaLuanRaw.trim() : String.valueOf(old.get("dotMoKhoaLuan"));
            LocalDate ngayMo = (ngayMoDKRaw != null && !ngayMoDKRaw.isBlank())
                    ? ValidationUtil.parseIsoDateOrThrow(ngayMoDKRaw, "ngayMoDKDeTai")
                    : LocalDate.parse(String.valueOf(old.get("ngayMoDKDeTai")), TimeUtil.DATE_FORMATTER);
            LocalDate hanNop = (hanNopLVRaw != null && !hanNopLVRaw.isBlank())
                    ? ValidationUtil.parseIsoDateOrThrow(hanNopLVRaw, "hanNopLV")
                    : LocalDate.parse(String.valueOf(old.get("hanNopLV")), TimeUtil.DATE_FORMATTER);
            LocalDate ngayBV = (ngayBaoVeRaw != null && !ngayBaoVeRaw.isBlank())
                    ? ValidationUtil.parseIsoDateOrThrow(ngayBaoVeRaw, "ngayBaoVeDuKien")
                    : LocalDate.parse(String.valueOf(old.get("ngayBaoVeDuKien")), TimeUtil.DATE_FORMATTER);

            if (!ngayMo.isBefore(hanNop) || !hanNop.isBefore(ngayBV)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Mốc thời gian đợt Khóa luận bắt buộc thỏa ngayMoDKDeTai < hanNopLV < ngayBaoVeDuKien.");
            }
            String trangThai = (trangThaiDotRaw != null && !trangThaiDotRaw.isBlank())
                    ? trangThaiDotRaw.trim() : String.valueOf(old.get("trangThaiDot"));
            if (!VALID_BATCH_STATUSES.contains(trangThai)) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Trạng thái đợt Khóa luận không hợp lệ.");
            }

            ThesisDao.getInstance().updateBatch(conn, maKhoaLuan, tenDot, ngayMo, hanNop, ngayBV, trangThai);
            Map<String, Object> updated = ThesisDao.getInstance().findBatchById(conn, maKhoaLuan);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Cập nhật Đợt Khóa luận Tốt nghiệp", "KHOA_LUAN_TOT_NGHIEP", String.valueOf(maKhoaLuan),
                    old, updated, "Cập nhật thông tin/trạng thái đợt Khóa luận (API-100).");
            return updated;
        });
    }

    // ==================== API-101: Assign Thesis Topic, GVHD, GVPB, Committee ====================

    public List<Map<String, Object>> listRegistrations(AuthPrincipal principal, Integer maKhoaLuan,
                                                       String requestedMaKhoa, String maSV) throws Exception {
        String khoaScope = requestedMaKhoa;
        String svScope = maSV;
        String gvScope = null;

        if (principal.hasRole("ROLE_SINHVIEN") && !principal.hasPermission("THESIS_MANAGE")) {
            svScope = principal.getMaTaiKhoan();
        } else if (principal.hasRole("ROLE_GIAOVUKHOA")
                && !principal.hasAnyPermission("GRAD_EVAL_RUN", "ACAD_EVAL_RUN", "ACAD_EVAL_TPDT_APPROVE", "ACAD_EVAL_BGH_DECIDE")
                && principal.getMaKhoa() != null) {
            khoaScope = principal.getMaKhoa();
        } else if (!principal.hasAnyPermission("THESIS_MANAGE", "GRAD_EVAL_RUN", "ACAD_EVAL_TPDT_APPROVE", "ACAD_EVAL_BGH_DECIDE", "DASHBOARD_BI_VIEW", "AUDIT_VIEW")
                && principal.hasPermission("THESIS_GV_GRADE")) {
            gvScope = principal.getMaTaiKhoan();
        }

        try (Connection conn = DataSourceProvider.getConnection()) {
            return ThesisDao.getInstance().listRegistrations(conn, maKhoaLuan, khoaScope, svScope, gvScope);
        }
    }

    public List<Map<String, Object>> listMySupervisions(AuthPrincipal lecturer) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return ThesisDao.getInstance().listRegistrations(conn, null, null, null, lecturer.getMaTaiKhoan());
        }
    }

    /**
     * API-101: Assigns thesis topic, GVHD, GVPB (GVPB != GVHD), and committee to a student.
     * - STRICT BR-20: Requires SINH_VIEN.CoDatTienTN == 1 -> else 422 ERR-GRAD-001.
     * - STRICT Faculty Scope: ROLE_GIAOVUKHOA can only assign students belonging to their own faculty -> else 403 ERR-RBAC-003.
     */
    public Map<String, Object> assignThesisTopic(AuthPrincipal actor, Integer maKhoaLuan, String maSVRaw,
                                                 String tenDeTaiRaw, String maGVHDRaw, String maGVPBRaw,
                                                 String thongTinHoiDongRaw, Long maDkKqht) throws Exception {
        if (maKhoaLuan == null || maKhoaLuan <= 0) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng chọn đợt Khóa luận hợp lệ (maKhoaLuan).");
        }
        String maSV = req(maSVRaw, "maSV").toUpperCase(Locale.ROOT);
        String tenDeTai = req(tenDeTaiRaw, "tenDeTai");
        if (tenDeTai.length() < 5 || tenDeTai.length() > 300) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tên đề tài Khóa luận phải từ 5 đến 300 ký tự.");
        }
        String maGVHD = req(maGVHDRaw, "maGVHuongDan").toUpperCase(Locale.ROOT);
        String maGVPB = (maGVPBRaw == null || maGVPBRaw.isBlank()) ? null : maGVPBRaw.trim().toUpperCase(Locale.ROOT);
        if (maGVPB != null && maGVPB.equalsIgnoreCase(maGVHD)) {
            throw new AppException(422, ErrorCodes.ERR_VAL_001.getCode(),
                    "Giảng viên phản biện (MaGVPhanBien) không được trùng với Giảng viên hướng dẫn (MaGVHuongDan).");
        }

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> batch = ThesisDao.getInstance().findBatchById(conn, maKhoaLuan);
            if (batch == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy đợt Khóa luận #" + maKhoaLuan + ".");
            }
            String batchStatus = String.valueOf(batch.get("trangThaiDot"));
            if (!"Đang mở".equals(batchStatus) && !"Kế hoạch".equals(batchStatus)) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Đợt Khóa luận #" + maKhoaLuan + " đang ở trạng thái [" + batchStatus + "], không nhận giao đề tài mới.");
            }

            Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
            if (sv == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy sinh viên [" + maSV + "].");
            }
            if ("Đã tốt nghiệp".equals(sv.get("trangThaiHocVu"))) {
                throw AppException.of(ErrorCodes.ERR_GRAD_002);
            }

            // Faculty scope guard for Giáo vụ Khoa
            if (actor.hasRole("ROLE_GIAOVUKHOA")
                    && !actor.hasAnyPermission("GRAD_EVAL_RUN", "ACAD_EVAL_RUN")
                    && actor.getMaKhoa() != null
                    && !actor.getMaKhoa().equalsIgnoreCase(String.valueOf(sv.get("maKhoa")))) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Giáo vụ Khoa chỉ được gán đề tài Khóa luận cho sinh viên thuộc Khoa [" + actor.getMaKhoa() + "].");
            }

            // BR-20 / AC-20 STRICT GATE: Must have SINH_VIEN.CoDatTienTN == 1 -> else 422 ERR-GRAD-001
            if (!Boolean.TRUE.equals(sv.get("coDatTienTN"))) {
                throw AppException.of(ErrorCodes.ERR_GRAD_001,
                        "Sinh viên [" + maSV + "] chưa đạt điều kiện Tiền tốt nghiệp (CoDatTienTN = 0), không được giao đề tài Khóa luận (BR-20).");
            }

            Map<String, Object> gvhd = LecturerDao.getInstance().findLecturerById(conn, maGVHD);
            if (gvhd == null || !"Đang giảng dạy".equals(gvhd.get("trangThaiGV"))) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Giảng viên hướng dẫn [" + maGVHD + "] không hợp lệ hoặc đã ngừng giảng dạy.");
            }
            if (maGVPB != null) {
                Map<String, Object> gvpb = LecturerDao.getInstance().findLecturerById(conn, maGVPB);
                if (gvpb == null || !"Đang giảng dạy".equals(gvpb.get("trangThaiGV"))) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Giảng viên phản biện [" + maGVPB + "] không hợp lệ hoặc đã ngừng giảng dạy.");
                }
            }

            if (ThesisDao.getInstance().findRegistrationByCompositeKey(conn, maKhoaLuan, maSV) != null) {
                throw AppException.of(ErrorCodes.ERR_DATA_001,
                        "Sinh viên [" + maSV + "] đã được giao đề tài trong đợt Khóa luận #" + maKhoaLuan + ".");
            }

            try {
                ThesisDao.getInstance().insertRegistration(
                        conn, maKhoaLuan, maSV, maDkKqht, maGVHD, maGVPB, tenDeTai, thongTinHoiDongRaw);
            } catch (SQLException ex) {
                if (ex.getErrorCode() == 2627 || ex.getErrorCode() == 2601) {
                    throw AppException.of(ErrorCodes.ERR_DATA_001,
                            "Sinh viên [" + maSV + "] đã đăng ký đợt Khóa luận #" + maKhoaLuan + " hoặc trùng MaDK_KQHT.");
                }
                throw ex;
            }

            Map<String, Object> created = ThesisDao.getInstance().findRegistrationByCompositeKey(conn, maKhoaLuan, maSV);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Giao đề tài & Hội đồng Khóa luận", "DANG_KY_KHOA_LUAN", maKhoaLuan + "_" + maSV,
                    null, created, "Phân công đề tài, GVHD, GVPB & Hội đồng (UC-42 / API-101).");
            return created;
        });
    }

    // ==================== API-102: GVHD Defense Eligibility Approval ====================

    /**
     * API-102: Only assigned MaGVHuongDan == JWT.maTaiKhoan may decide defense eligibility:
     * - CoChoPhepBaoVe = 0 -> 'Không được bảo vệ', automatically assigns 0.0 / F (student may re-register next batch N:N).
     * - CoChoPhepBaoVe = 1 -> 'Đủ điều kiện bảo vệ'.
     */
    public Map<String, Object> decideDefenseEligibility(AuthPrincipal lecturer, String pathId,
                                                        Integer bodyMaKhoaLuan, String bodyMaSV,
                                                        Boolean coChoPhepBaoVe, String nhanXetTienDo)
            throws Exception {
        if (coChoPhepBaoVe == null) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng chọn xác nhận điều kiện bảo vệ (coChoPhepBaoVe: true/false).");
        }
        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> rec = ThesisDao.getInstance().resolveRegistration(conn, pathId, bodyMaKhoaLuan, bodyMaSV);
            if (rec == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ đăng ký Khóa luận.");
            }
            if ("Đã tốt nghiệp".equals(rec.get("trangThaiHocVu"))) {
                throw AppException.of(ErrorCodes.ERR_GRAD_002);
            }
            // Strictly assigned advisor only -> 403 ERR-RBAC-003
            if (!lecturer.getMaTaiKhoan().equalsIgnoreCase(String.valueOf(rec.get("maGVHuongDan")))) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Chỉ Giảng viên hướng dẫn được phân công mới được xác nhận điều kiện bảo vệ Khóa luận.");
            }
            if ("Đã khóa điểm bảo vệ".equals(rec.get("trangThaiKhoaLuan"))) {
                throw AppException.of(ErrorCodes.ERR_EXAM_002,
                        "Điểm bảo vệ Khóa luận đã khóa sổ, không thể thay đổi trạng thái duyệt bảo vệ.");
            }

            int maKL = ((Number) rec.get("maKhoaLuan")).intValue();
            String maSV = String.valueOf(rec.get("maSV"));
            ThesisDao.getInstance().updateDefenseEligibility(conn, maKL, maSV, coChoPhepBaoVe, nhanXetTienDo);

            Map<String, Object> updated = ThesisDao.getInstance().findRegistrationByCompositeKey(conn, maKL, maSV);
            AuditLogDao.getInstance().insert(conn, lecturer.getMaTaiKhoan(), lecturer.getMaTaiKhoan(),
                    coChoPhepBaoVe ? "GVHD duyệt Đủ ĐK bảo vệ KL" : "GVHD từ chối bảo vệ KL (0.0/F)",
                    "DANG_KY_KHOA_LUAN", maKL + "_" + maSV,
                    Map.of("trangThaiKhoaLuan", String.valueOf(rec.get("trangThaiKhoaLuan")),
                            "coChoPhepBaoVe", String.valueOf(rec.get("coChoPhepBaoVe"))),
                    Map.of("trangThaiKhoaLuan", String.valueOf(updated.get("trangThaiKhoaLuan")),
                            "coChoPhepBaoVe", coChoPhepBaoVe,
                            "diemTongKetKL", String.valueOf(updated.get("diemTongKetKL"))),
                    nhanXetTienDo == null ? "API-102." : nhanXetTienDo);
            return updated;
        });
    }

    // ==================== API-103: 3-Component Grading (= 100%, BR-14) & Defense Lock -> Recalculate CPA ====================

    /**
     * API-103: Enters 3 thesis grades (GVHD, GVPB, Committee; weights = 100%) and optionally locks defense scores.
     * - STRICT BR-21: Blocks if CoChoPhepBaoVe != 1 -> 422 ERR-GRAD-001.
     * - Computes DiemTongKetKL (BR-14 HALF_UP 1 decimal), DiemChu (VAL-06), DiemHe4 stored directly on DANG_KY_KHOA_LUAN.
     * - On lock: recalculates SINH_VIEN.TinChiTichLuy & CPA_ToanKhoa (DANG_KY_VA_KET_QUA_HOC_TAP UNION ALL DANG_KY_KHOA_LUAN).
     */
    public Map<String, Object> gradeAndOptionalLockThesis(AuthPrincipal actor, String pathId,
                                                          Integer bodyMaKhoaLuan, String bodyMaSV,
                                                          BigDecimal diemGVHD, BigDecimal diemGVPB, BigDecimal diemHD,
                                                          Integer wGVHD, Integer wGVPB, Integer wHD,
                                                          boolean lockNow) throws Exception {
        if (!ValidationUtil.isValidScoreRange(diemGVHD)
                || !ValidationUtil.isValidScoreRange(diemGVPB)
                || !ValidationUtil.isValidScoreRange(diemHD)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Cả 3 đầu điểm Khóa luận (GVHD, GVPB, Hội đồng) phải nằm trong [0.00..10.00] (VAL-05).");
        }
        if (lockNow && !actor.hasPermission("THESIS_MANAGE")) {
            throw AppException.of(ErrorCodes.ERR_RBAC_001,
                    "Thao tác khóa sổ điểm bảo vệ Khóa luận yêu cầu quyền [THESIS_MANAGE] (P.ĐT / GVK).");
        }

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> rec = ThesisDao.getInstance().resolveRegistration(conn, pathId, bodyMaKhoaLuan, bodyMaSV);
            if (rec == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ đăng ký Khóa luận.");
            }
            if ("Đã tốt nghiệp".equals(rec.get("trangThaiHocVu"))) {
                throw AppException.of(ErrorCodes.ERR_GRAD_002);
            }
            if ("Đã khóa điểm bảo vệ".equals(rec.get("trangThaiKhoaLuan"))) {
                throw AppException.of(ErrorCodes.ERR_EXAM_002,
                        "Điểm bảo vệ Khóa luận đã khóa sổ, không thể chỉnh sửa trực tiếp.");
            }

            // Scope verification
            if (!actor.hasPermission("THESIS_MANAGE")) {
                if (!actor.getMaTaiKhoan().equalsIgnoreCase(String.valueOf(rec.get("maGVHuongDan")))) {
                    throw AppException.of(ErrorCodes.ERR_RBAC_003,
                            "Bạn không có quyền nhập điểm cho hồ sơ Khóa luận này.");
                }
            } else if (actor.hasRole("ROLE_GIAOVUKHOA")
                    && !actor.hasAnyPermission("GRAD_EVAL_RUN", "ACAD_EVAL_RUN")
                    && actor.getMaKhoa() != null
                    && !actor.getMaKhoa().equalsIgnoreCase(String.valueOf(rec.get("maKhoaSV")))) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Giáo vụ Khoa chỉ được chấm/khóa điểm Khóa luận cho sinh viên thuộc Khoa [" + actor.getMaKhoa() + "].");
            }

            // BR-21 / AC-21 STRICT GATE: Block grading when CoChoPhepBaoVe != 1 -> 422 ERR-GRAD-001
            if (!Boolean.TRUE.equals(rec.get("coChoPhepBaoVe"))) {
                throw AppException.of(ErrorCodes.ERR_GRAD_001,
                        "Chặn nhập điểm Hội đồng: Giảng viên hướng dẫn chưa xác nhận cho phép bảo vệ (CoChoPhepBaoVe != 1).");
            }

            // Validate 3 weights sum == 100% (ERR-PLAN-004 if != 100%)
            GradeCalculationUtil.GradeWeights weights;
            if (wGVHD != null || wGVPB != null || wHD != null) {
                if (wGVHD == null || wGVPB == null || wHD == null) {
                    throw AppException.of(ErrorCodes.ERR_PLAN_004);
                }
                weights = new GradeCalculationUtil.GradeWeights(wGVHD, wGVPB, wHD);
            } else {
                String defaultSpec = ThesisDao.getInstance().loadThesisDefaultWeightSpec(conn);
                weights = GradeCalculationUtil.parseWeights(defaultSpec);
            }

            GradeCalculationUtil.FinalGradeResult calc = GradeCalculationUtil.computeFinalGrade(
                    diemGVHD, diemGVPB, diemHD, weights, false, false);

            int maKL = ((Number) rec.get("maKhoaLuan")).intValue();
            String maSV = String.valueOf(rec.get("maSV"));
            Long optionalMaDk = rec.get("maDK_KQHT") instanceof Number
                    ? ((Number) rec.get("maDK_KQHT")).longValue() : null;

            ThesisDao.getInstance().updateThesisGrades(
                    conn, maKL, maSV, diemGVHD, diemGVPB, diemHD,
                    calc.getDiemTKHe10(), calc.getDiemChu(), calc.getDiemHe4(),
                    lockNow, optionalMaDk
            );

            GradeCalculationUtil.CpaSummary cpaSummary = null;
            if (lockNow) {
                // Atomic recalculation: DANG_KY_VA_KET_QUA_HOC_TAP UNION ALL DANG_KY_KHOA_LUAN
                cpaSummary = ExamDao.getInstance().recalculateAndPersistStudentCpa(conn, maSV);
            }

            Map<String, Object> updated = ThesisDao.getInstance().findRegistrationByCompositeKey(conn, maKL, maSV);
            if (cpaSummary != null) {
                updated.put("newTinChiTichLuy", cpaSummary.getTinChiTichLuy());
                updated.put("newCPA_ToanKhoa", cpaSummary.getCpaToanKhoa());
            }

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), lockNow ? actor.getMaTaiKhoan() : null,
                    lockNow ? "Chấm & Khóa sổ điểm bảo vệ Khóa luận" : "Cập nhật 3 đầu điểm Khóa luận",
                    "DANG_KY_KHOA_LUAN", maKL + "_" + maSV,
                    Map.of("diemTongKetKL", String.valueOf(rec.get("diemTongKetKL")),
                            "trangThaiKhoaLuan", String.valueOf(rec.get("trangThaiKhoaLuan"))),
                    Map.of("diemGVHD", diemGVHD, "diemGVPB", diemGVPB, "diemHD", diemHD,
                            "diemTongKetKL", calc.getDiemTKHe10(), "diemChu", calc.getDiemChu(),
                            "diemHe4", calc.getDiemHe4(), "locked", lockNow),
                    "Tính 3 đầu điểm Khóa luận (tỷ trọng = 100%, làm tròn BR-14) – API-103.");
            return updated;
        });
    }

    // ==================== Background Job: Auto-Open Annual Default Thesis Batches (T5 & T11) ====================

    /**
     * Idempotently ensures the 2 default annual thesis batches exist & open automatically:
     * - Dot 1: May ('05-01'), deadline 08-10, defense 08-20
     * - Dot 2: Nov ('11-01'), deadline next-year 02-10, defense next-year 02-20
     */
    public int runAutoOpenDefaultThesisBatchesJob() {
        LocalDate today = TimeUtil.today();
        int year = today.getYear();
        int actions = 0;
        try {
            actions += DataSourceProvider.inTransaction(conn -> {
                int createdOrOpened = 0;
                ThesisDao dao = ThesisDao.getInstance();

                // Ensure Dot 1 (May 01) for current year
                if (!dao.existsBatchByYearAndDot(conn, year, 1)) {
                    LocalDate open1 = LocalDate.of(year, 5, 1);
                    String status1 = !today.isBefore(open1) && !today.isAfter(LocalDate.of(year, 8, 10))
                            ? "Đang mở" : "Kế hoạch";
                    dao.insertBatch(conn, year, 1, "05-01",
                            "Đợt 1 – Tháng 5/" + year + " (Độc lập Học kỳ)",
                            open1, LocalDate.of(year, 8, 10), LocalDate.of(year, 8, 20), status1);
                    createdOrOpened++;
                }

                // Ensure Dot 2 (Nov 01) for current year
                if (!dao.existsBatchByYearAndDot(conn, year, 2)) {
                    LocalDate open2 = LocalDate.of(year, 11, 1);
                    String status2 = !today.isBefore(open2) && !today.isAfter(LocalDate.of(year + 1, 2, 10))
                            ? "Đang mở" : "Kế hoạch";
                    dao.insertBatch(conn, year, 2, "11-01",
                            "Đợt 2 – Tháng 11/" + year + " (Độc lập Học kỳ)",
                            open2, LocalDate.of(year + 1, 2, 10), LocalDate.of(year + 1, 2, 20), status2);
                    createdOrOpened++;
                }

                // Open any due 'Kế hoạch' batches
                createdOrOpened += dao.openDuePlannedBatches(conn, today);
                return createdOrOpened;
            });
            if (actions > 0) {
                LOG.info("[Thesis-Job] Auto-created/opened {} default thesis batches for year {} (T5/T11).", actions, year);
            }
        } catch (Exception ex) {
            LOG.error("[Thesis-Job] Error during autoOpenDefaultThesisBatchesJob: {}", ex.getMessage(), ex);
        }
        return actions;
    }

    private static String buildDefaultBatchTitle(int year, int dotSo, LocalDate openDate) {
        if (dotSo == 1) return "Đợt 1 – Tháng 5/" + year + " (Độc lập Học kỳ)";
        if (dotSo == 2) return "Đợt 2 – Tháng 11/" + year + " (Độc lập Học kỳ)";
        return "Đợt " + dotSo + " (Bổ sung) – Tháng " + openDate.getMonthValue() + "/" + year + " (Độc lập Học kỳ)";
    }

    private static String req(String val, String field) {
        if (val == null || val.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Trường bắt buộc [" + field + "] không được để trống.");
        }
        return val.trim();
    }
}
