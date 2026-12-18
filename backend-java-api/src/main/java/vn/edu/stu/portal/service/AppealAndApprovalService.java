package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.common.GradeCalculationUtil;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.AppealAndApprovalDao;
import vn.edu.stu.portal.dao.ApprovalDao;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.ExamDao;
import vn.edu.stu.portal.dao.FinanceDao;
import vn.edu.stu.portal.dao.LecturerDao;
import vn.edu.stu.portal.dao.MasterDataDao;
import vn.edu.stu.portal.dao.PlanningDao;
import vn.edu.stu.portal.dao.StudentDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Business service for Grade Appeals (UC-37 | API-088, API-089) and the Unified
 * Segregation-of-Duties Approval Decision Engine (API-077 | SSD-03 | BR-02/08/15/21).
 */
public class AppealAndApprovalService {

    public static final int MAX_EVIDENCE_FILES = 5;
    private static final Set<String> VALID_GRADE_COMPONENTS = Set.of("QT", "GK", "CK");
    private static final Pattern HUMAN_SCORE_PROPOSAL = Pattern.compile("(QT|GK|CK)\\s*[:=]\\s*(\\d+(?:[.,]\\d+)?)", Pattern.CASE_INSENSITIVE);

    private static volatile AppealAndApprovalService instance;

    public static AppealAndApprovalService getInstance() {
        if (instance == null) {
            synchronized (AppealAndApprovalService.class) {
                if (instance == null) {
                    instance = new AppealAndApprovalService();
                }
            }
        }
        return instance;
    }

    public static final class EvidenceUpload {
        public final String fileName;
        public final byte[] bytes;

        public EvidenceUpload(String fileName, byte[] bytes) {
            this.fileName = fileName;
            this.bytes = bytes;
        }
    }

    // ==================== API-088: Grade Appeals (7-day window & 1 appeal/course) ====================

    public List<Map<String, Object>> listAppeals(AuthPrincipal principal, String maHocKy, String maKhoa, String trangThai)
            throws Exception {
        String svScope = null;
        String khoaScope = maKhoa;
        if (!principal.hasAnyPermission("APPEAL_PROCESS", "GRADE_UNLOCK_APPROVE", "AUDIT_VIEW", "DASHBOARD_BI_VIEW")) {
            svScope = principal.getMaTaiKhoan();
        } else if (principal.hasRole("ROLE_GIAOVUKHOA")
                && !principal.hasPermission("EXAM_ROOM_PHACH_MANAGE")
                && !principal.hasPermission("GRADE_UNLOCK_APPROVE")
                && principal.getMaKhoa() != null) {
            khoaScope = principal.getMaKhoa();
        }
        try (Connection conn = DataSourceProvider.getConnection()) {
            return AppealAndApprovalDao.getInstance().listAppeals(conn, svScope, khoaScope, maHocKy, trangThai);
        }
    }

    public Map<String, Object> submitAppeal(AuthPrincipal principal, long maDK_KQHT, String lyDoRaw) throws Exception {
        String maSV = principal.getMaTaiKhoan();
        String lyDo = req(lyDoRaw, "lyDoPhucKhao");
        if (lyDo.length() < 5 || lyDo.length() > 300) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Lý do phúc khảo phải dài từ 5 đến 300 ký tự.");
        }

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> rec = AppealAndApprovalDao.getInstance().findGradeRecord(conn, maDK_KQHT, null, null);
            if (rec == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy kết quả học phần #" + maDK_KQHT + ".");
            }
            if (!maSV.equalsIgnoreCase(String.valueOf(rec.get("maSV")))) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Bạn không có quyền gửi đơn phúc khảo cho kết quả học tập của sinh viên khác.");
            }
            if (!Boolean.TRUE.equals(rec.get("coKhoaDiem")) || rec.get("ngayCongBoTs") == null) {
                throw new AppException(422, ErrorCodes.ERR_VAL_001.getCode(),
                        "Học phần chưa công bố điểm tổng kết chính thức, chưa thể nộp đơn phúc khảo.");
            }

            // BR-16 Check 1: Maximum 1 appeal per course registration (409 ERR-EXAM-004)
            if (AppealAndApprovalDao.getInstance().existsAppealForRegistration(conn, maDK_KQHT)) {
                throw AppException.of(ErrorCodes.ERR_EXAM_004);
            }

            // BR-16 Check 2: Within <= 7 days from NgayCongBo (422 ERR-EXAM-003)
            LocalDateTime ngayCongBo = TimeUtil.fromTimestamp((Timestamp) rec.get("ngayCongBoTs"));
            if (TimeUtil.nowLocal().isAfter(ngayCongBo.plusDays(7))) {
                throw AppException.of(ErrorCodes.ERR_EXAM_003);
            }

            BigDecimal diemCu = rec.get("diemCK") != null ? (BigDecimal) rec.get("diemCK") : BigDecimal.ZERO;
            int maDonPK;
            try {
                maDonPK = AppealAndApprovalDao.getInstance().insertAppeal(conn, maDK_KQHT, diemCu, lyDo);
            } catch (SQLException ex) {
                if (ex.getErrorCode() == 2627 || ex.getErrorCode() == 2601) {
                    throw AppException.of(ErrorCodes.ERR_EXAM_004);
                }
                throw ex;
            }

            Map<String, Object> created = AppealAndApprovalDao.getInstance().findAppealById(conn, maDonPK);
            created.remove("soPhachAnDanh"); // never reveal anonymous phach code to student
            AuditLogDao.getInstance().insert(conn, maSV, null,
                    "Sinh viên gửi đơn phúc khảo", "DON_PHUC_KHAO", String.valueOf(maDonPK),
                    null, Map.of("maDK_KQHT", maDK_KQHT, "diemCu", diemCu), lyDo);
            return created;
        });
    }

    public Map<String, Object> processAppeal(AuthPrincipal actor, int maDonPK, String maGVChamPK,
                                             BigDecimal diemMoi, String ghiChuKetQuaRaw) throws Exception {
        if (diemMoi != null && !ValidationUtil.isValidScoreRange(diemMoi)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm phúc khảo (diemMoi) phải nằm trong [0.00..10.00] (VAL-05).");
        }
        final String ghiChuInput = ghiChuKetQuaRaw == null ? "" : ghiChuKetQuaRaw.trim();

        return DataSourceProvider.inTransaction(conn -> {
            String ghiChu = ghiChuInput;
            Map<String, Object> old = AppealAndApprovalDao.getInstance().findAppealById(conn, maDonPK);
            if (old == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy đơn phúc khảo #" + maDonPK + ".");
            }
            if (!"Chờ chấm phúc khảo".equals(old.get("trangThai"))) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Đơn phúc khảo #" + maDonPK + " đã hoàn tất xử lý (" + old.get("trangThai") + ").");
            }
            String appealKhoa = String.valueOf(old.get("maKhoa"));
            if (actor.hasRole("ROLE_GIAOVUKHOA") && !actor.hasPermission("EXAM_ROOM_PHACH_MANAGE")
                    && actor.getMaKhoa() != null && !actor.getMaKhoa().equalsIgnoreCase(appealKhoa)) {
                throw AppException.of(ErrorCodes.ERR_RBAC_003,
                        "Giáo vụ Khoa chỉ được xử lý đơn phúc khảo của môn học thuộc Khoa [" + actor.getMaKhoa() + "].");
            }

            String cleanGrader = (maGVChamPK == null || maGVChamPK.isBlank()) ? null : maGVChamPK.trim().toUpperCase(Locale.ROOT);
            if (cleanGrader != null) {
                Map<String, Object> gv = LecturerDao.getInstance().findLecturerById(conn, cleanGrader);
                if (gv == null || !"Đang giảng dạy".equals(gv.get("trangThaiGV"))) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Giảng viên chấm phúc khảo [" + cleanGrader + "] không hợp lệ.");
                }
            }

            BigDecimal diemCu = (BigDecimal) old.get("diemCu");
            String nextStatus = "Chờ chấm phúc khảo";
            boolean requiresUnlockProposal = false;

            if (diemMoi != null) {
                if (diemMoi.compareTo(diemCu) == 0) {
                    // Unchanged score -> finalize immediately as 'Hoàn tất – Giữ nguyên điểm'
                    nextStatus = "Hoàn tất – Giữ nguyên điểm";
                    if (ghiChu.isEmpty()) ghiChu = "Điểm chấm phúc khảo trùng khớp điểm cũ (" + diemCu + ").";
                } else {
                    // Changed score -> DO NOT overwrite transcript directly; require API-089 unlock proposal!
                    requiresUnlockProposal = true;
                    if (ghiChu.isEmpty()) {
                        ghiChu = "Điểm phúc khảo đề xuất thay đổi (" + diemCu + " -> " + diemMoi
                                + "). Bắt buộc lập Tờ trình Mở khóa Sửa điểm (API-089).";
                    }
                }
            }

            AppealAndApprovalDao.getInstance().updateAppealEvaluation(conn, maDonPK, cleanGrader, diemMoi, ghiChu, nextStatus);
            Map<String, Object> updated = AppealAndApprovalDao.getInstance().findAppealById(conn, maDonPK);
            updated.put("requiresUnlockProposal", requiresUnlockProposal);

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Xử lý đơn phúc khảo", "DON_PHUC_KHAO", String.valueOf(maDonPK),
                    Map.of("diemCu", String.valueOf(diemCu), "trangThai", String.valueOf(old.get("trangThai"))),
                    Map.of("diemMoi", String.valueOf(diemMoi), "trangThai", nextStatus,
                            "requiresUnlockProposal", requiresUnlockProposal),
                    ghiChu);
            return updated;
        });
    }

    // ==================== API-089: Create Grade Unlock Proposal (<= 5 evidence files <= 5MB each) ====================

    public List<Map<String, Object>> listMyGradeUnlockRequests(AuthPrincipal principal) throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return ApprovalDao.getInstance().listByCreatorAndTypes(
                    conn, principal.getMaTaiKhoan(), List.of("SUA_DIEM", "Điều chỉnh điểm"));
        }
    }

    public Map<String, Object> createGradeUnlockRequest(AuthPrincipal actor, Long maDK_KQHT, String maSVRaw,
                                                        String maLHPRaw, String loaiDiemSuaRaw, BigDecimal diemDeXuat,
                                                        String lyDoSuaDiemRaw, Integer maDonPK,
                                                        List<EvidenceUpload> uploadedFiles,
                                                        List<String> fallbackFileNames) throws Exception {
        String loaiDiem = req(loaiDiemSuaRaw, "loaiDiemSua").toUpperCase(Locale.ROOT);
        if (!VALID_GRADE_COMPONENTS.contains(loaiDiem)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Loại điểm đề nghị sửa chỉ nhận QT, GK hoặc CK.");
        }
        if (diemDeXuat == null || !ValidationUtil.isValidScoreRange(diemDeXuat)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm đề xuất (diemDeXuat) phải nằm trong [0.00..10.00] (VAL-05).");
        }
        String lyDo = req(lyDoSuaDiemRaw, "lyDoSuaDiem");
        if (lyDo.length() < 10 || lyDo.length() > 500) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Lý do sửa điểm phải từ 10 đến 500 ký tự (lưu vào AUDIT_LOG).");
        }

        // Enforce VAL-10: max 5 evidence files, <= 5MB each, Magic Bytes validated -> Private Storage
        List<String> storedGuids = new ArrayList<>();
        if (uploadedFiles != null && !uploadedFiles.isEmpty()) {
            if (uploadedFiles.size() > MAX_EVIDENCE_FILES) {
                throw AppException.of(ErrorCodes.ERR_FILE_002,
                        "Mỗi tờ trình mở khóa sửa điểm chỉ được đính kèm tối đa 05 tệp minh chứng (<= 5MB/tệp).");
            }
            for (EvidenceUpload up : uploadedFiles) {
                FileStorageService.StoredFile stored = FileStorageService.getInstance()
                        .store(up.fileName, up.bytes, FileStorageService.FileCategory.EXAM_EVIDENCE);
                storedGuids.add(stored.getGuidFileName());
            }
        } else if (fallbackFileNames != null && !fallbackFileNames.isEmpty()) {
            if (fallbackFileNames.size() > MAX_EVIDENCE_FILES) {
                throw AppException.of(ErrorCodes.ERR_FILE_002,
                        "Mỗi tờ trình mở khóa sửa điểm chỉ được đính kèm tối đa 05 tệp minh chứng.");
            }
            for (String fn : fallbackFileNames) {
                if (fn != null && !fn.isBlank()) storedGuids.add(fn.trim());
            }
        }
        if (storedGuids.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Tờ trình xin mở khóa sửa điểm bắt buộc phải đính kèm ảnh bài thi/biên bản minh chứng (1–5 tệp).");
        }
        String fileMinhChungJson = JsonUtil.toJson(storedGuids);

        return DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> rec = AppealAndApprovalDao.getInstance().findGradeRecord(
                    conn, maDK_KQHT,
                    maSVRaw == null ? null : maSVRaw.trim().toUpperCase(Locale.ROOT),
                    maLHPRaw == null ? null : maLHPRaw.trim().toUpperCase(Locale.ROOT));
            if (rec == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy dòng điểm học phần cần mở khóa sửa.");
            }
            if ("Đã tốt nghiệp".equals(rec.get("trangThaiHocVu"))) {
                throw AppException.of(ErrorCodes.ERR_GRAD_002);
            }

            boolean coKhoaDiem = Boolean.TRUE.equals(rec.get("coKhoaDiem"));
            boolean coKhoaQTGK = Boolean.TRUE.equals(rec.get("coKhoaDiemQTGK"));
            if (!coKhoaDiem && !("CK".equals(loaiDiem) ? false : coKhoaQTGK)) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Điểm thành phần chưa khóa sổ, không cần lập tờ trình mở khóa sửa điểm.");
            }

            BigDecimal diemCu = extractComponentScore(rec, loaiDiem);
            if (diemCu != null && diemDeXuat.compareTo(diemCu) == 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001,
                        "Điểm đề xuất (" + diemDeXuat + ") phải khác điểm cũ (" + diemCu + ").");
            }

            long resolvedMaDK = ((Number) rec.get("maDK_KQHT")).longValue();
            String tieuDe = "Đề nghị mở khóa sửa điểm " + loaiDiem + " SV " + rec.get("maSV")
                    + " – Lớp " + rec.get("maLHP") + " (" + rec.get("tenMonHoc") + ")";
            String chiTietCu = loaiDiem + ": " + (diemCu == null ? "NULL" : diemCu)
                    + (rec.get("diemTK_He10") != null ? (" (TK: " + rec.get("diemTK_He10") + " – " + rec.get("diemChu") + ")") : "");

            Map<String, Object> proposalSpec = new LinkedHashMap<>();
            proposalSpec.put("loaiDiemSua", loaiDiem);
            proposalSpec.put("diemCu", diemCu);
            proposalSpec.put("diemDeXuat", diemDeXuat);
            proposalSpec.put("maSV", rec.get("maSV"));
            proposalSpec.put("maLHP", rec.get("maLHP"));
            if (maDonPK != null) proposalSpec.put("maDonPK", maDonPK);
            String chiTietDeXuat = JsonUtil.toJson(proposalSpec);

            int maToTrinh = ApprovalDao.getInstance().insertProposal(
                    conn, actor.getMaTaiKhoan(), "SUA_DIEM", String.valueOf(resolvedMaDK),
                    tieuDe, chiTietCu, chiTietDeXuat, lyDo, fileMinhChungJson, null, "Chờ Trưởng P.ĐT duyệt"
            );
            Map<String, Object> created = ApprovalDao.getInstance().findById(conn, maToTrinh);
            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Lập tờ trình Mở khóa Sửa điểm", "TO_TRINH_PHE_DUYET", String.valueOf(maToTrinh),
                    Map.of("maDK_KQHT", resolvedMaDK, "loaiDiemSua", loaiDiem, "diemCu", String.valueOf(diemCu)),
                    Map.of("diemDeXuat", diemDeXuat, "filesCount", storedGuids.size()), lyDo);
            return created;
        });
    }

    // ==================== API-077: Unified Segregation-of-Duties Approval Decision Engine (SSD-03) ====================

    /**
     * Unified Segregation-of-Duties (SoD) approval handler for ALL proposal types in TO_TRINH_PHE_DUYET:
     * - STRICT FIRST CHECK: JWT.maTaiKhoan != TO_TRINH.NguoiLap -> 403 ERR-RBAC-002 (BR-02, BR-08, BR-15).
     * - Atomic Transaction + immutable AUDIT_LOG for:
     *   DOI_TRANG_THAI_SV, HUY_LOP / MO_DAC_THU / HUY_SAU_CHOT_SO (with PHIEU_HOAN_PHI),
     *   SUA_DIEM (recalculate score + CPA + appeal), CHUNG_CHI_NOI_BO, HOC_BONG,
     *   BUOC_THOI_HOC, CANH_BAO_HOC_VU, TIEN_TOT_NGHIEP, TOT_NGHIEP.
     */
    public Map<String, Object> decideApproval(AuthPrincipal approver, int maToTrinh,
                                              String actionRaw, String soQuyetDinhRaw, String ghiChuRaw) throws Exception {
        String action = req(actionRaw, "action").toUpperCase(Locale.ROOT);
        if (!Set.of("APPROVE", "APPROVE_CANCEL", "APPROVE_SPECIAL_OPEN", "REJECT", "RETURN").contains(action)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Hành động phê duyệt chỉ nhận APPROVE, APPROVE_CANCEL, APPROVE_SPECIAL_OPEN, RETURN hoặc REJECT.");
        }
        boolean isReject = "REJECT".equals(action) || "RETURN".equals(action);
        String ghiChu = ghiChuRaw == null ? "" : ghiChuRaw.trim();
        if (isReject && ghiChu.isEmpty()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng nhập lý do/ý kiến khi từ chối hoặc trả lại tờ trình.");
        }
        String soQuyetDinh = soQuyetDinhRaw == null ? null : soQuyetDinhRaw.trim();

        Map<String, Object> decided = DataSourceProvider.inTransaction(conn -> {
            Map<String, Object> proposal = ApprovalDao.getInstance().findById(conn, maToTrinh);
            if (proposal == null) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy tờ trình phê duyệt #" + maToTrinh + ".");
            }

            // 1. MANDATORY SEGREGATION OF DUTIES CHECK (BR-02 / BR-08 / BR-15 / AC-03 / AC-08 / AC-15) -> 403 ERR-RBAC-002
            String nguoiLap = String.valueOf(proposal.get("nguoiLap"));
            GradeCalculationUtil.assertNotSelfApproval(approver.getMaTaiKhoan(), nguoiLap);

            if (!approver.hasAnyPermission("SV_STATUS_APPROVE", "LHP_CANCEL_APPROVE", "GRADE_UNLOCK_APPROVE",
                    "ACAD_EVAL_TPDT_APPROVE", "ACAD_EVAL_BGH_DECIDE")) {
                throw AppException.of(ErrorCodes.ERR_RBAC_001,
                        "Bạn không có quyền phê duyệt tờ trình này.");
            }

            String currentStage = String.valueOf(proposal.get("trangThai"));
            String loaiRaw = String.valueOf(proposal.get("loaiToTrinh"));
            ProposalKind kind = classifyProposalKind(loaiRaw);

            boolean isStage1Tpdt = "Chờ Trưởng P.ĐT duyệt".equals(currentStage);
            boolean isStage2Bgh = "Chờ BGH phê duyệt".equals(currentStage) || "Chờ Ban Giám hiệu phê duyệt".equals(currentStage);
            if (!isStage1Tpdt && !isStage2Bgh) {
                throw new AppException(409, ErrorCodes.ERR_VAL_001.getCode(),
                        "Tờ trình #" + maToTrinh + " đang ở trạng thái [" + currentStage + "], không thể duyệt lại.");
            }

            // 2. Enforce atomic RBAC permission for exact proposal kind & stage
            enforceApprovalPermission(approver, kind, isStage1Tpdt);

            String maThamChieu = String.valueOf(proposal.get("maThamChieu"));

            // 3. Handle REJECT / RETURN across all proposal kinds
            if (isReject) {
                if (isStage1Tpdt) {
                    ApprovalDao.getInstance().updateTpdtDecision(conn, maToTrinh, approver.getMaTaiKhoan(), "Từ chối / Trả lại");
                } else {
                    ApprovalDao.getInstance().updateBghDecision(conn, maToTrinh, approver.getMaTaiKhoan(), null, "Từ chối / Trả lại");
                }
                if (kind == ProposalKind.LHP_CANCEL || kind == ProposalKind.LHP_SPECIAL_OPEN || kind == ProposalKind.LHP_CANCEL_POST_LOCK) {
                    restoreSectionsOnCancelReject(conn, maThamChieu);
                }
                long logId = AuditLogDao.getInstance().insert(conn, nguoiLap, approver.getMaTaiKhoan(),
                        "Từ chối tờ trình (" + loaiRaw + ")", "TO_TRINH_PHE_DUYET", String.valueOf(maToTrinh),
                        Map.of("trangThai", currentStage),
                        Map.of("trangThai", "Từ chối / Trả lại", "action", action), ghiChu);
                Map<String, Object> out = ApprovalDao.getInstance().findById(conn, maToTrinh);
                out.put("auditLogId", logId);
                return out;
            }

            // 4. Handle APPROVE by proposal kind inside THIS single Atomic Transaction
            switch (kind) {
                case DOI_TRANG_THAI_SV:
                    return handleApproveStudentStatus(conn, proposal, approver, ghiChu);

                case LHP_CANCEL:
                case LHP_SPECIAL_OPEN:
                case LHP_CANCEL_POST_LOCK:
                    return handleApproveSectionProposal(conn, proposal, kind, action, approver, ghiChu);

                case SUA_DIEM:
                    return handleApproveGradeUnlock(conn, proposal, approver, ghiChu);

                case CANH_BAO_HOC_VU:
                case TIEN_TOT_NGHIEP:
                    return handleApproveOneTierEvaluation(conn, proposal, kind, approver, ghiChu);

                case CHUNG_CHI_NOI_BO:
                case HOC_BONG:
                case BUOC_THOI_HOC:
                case TOT_NGHIEP:
                    return handleApproveTwoTierProposal(conn, proposal, kind, isStage1Tpdt, approver, soQuyetDinh, ghiChu);

                default:
                    ApprovalDao.getInstance().updateTpdtDecision(conn, maToTrinh, approver.getMaTaiKhoan(), "Đã hoàn tất");
                    long genericLog = AuditLogDao.getInstance().insert(conn, nguoiLap, approver.getMaTaiKhoan(),
                            "Phê duyệt tờ trình (" + loaiRaw + ")", "TO_TRINH_PHE_DUYET", String.valueOf(maToTrinh),
                            Map.of("trangThai", currentStage), Map.of("trangThai", "Đã hoàn tất"),
                            ghiChu.isEmpty() ? "API-077." : ghiChu);
                    Map<String, Object> out = ApprovalDao.getInstance().findById(conn, maToTrinh);
                    out.put("auditLogId", genericLog);
                    return out;
            }
        });
        AnalyticsService.getInstance().invalidateCache();
        return decided;
    }

    // ==================== Per-Type Atomic Approval Handlers ====================

    private Map<String, Object> handleApproveStudentStatus(Connection conn, Map<String, Object> proposal,
                                                           AuthPrincipal approver, String ghiChu) throws SQLException {
        int maToTrinh = ((Number) proposal.get("maToTrinh")).intValue();
        String nguoiLap = String.valueOf(proposal.get("nguoiLap"));
        String maSV = String.valueOf(proposal.get("maThamChieu")).trim();
        String newStatus = String.valueOf(proposal.get("chiTietDeXuat")).trim();

        Map<String, Object> sv = StudentDao.getInstance().findStudentById(conn, maSV);
        if (sv == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy sinh viên [" + maSV + "].");
        }
        if ("Đã tốt nghiệp".equals(sv.get("trangThaiHocVu"))) {
            throw AppException.of(ErrorCodes.ERR_GRAD_002);
        }

        AppealAndApprovalDao.getInstance().updateStudentAcademicStatus(conn, maSV, newStatus);
        ApprovalDao.getInstance().updateTpdtDecision(conn, maToTrinh, approver.getMaTaiKhoan(), "Trưởng P.ĐT đã duyệt");

        long logId = AuditLogDao.getInstance().insert(conn, nguoiLap, approver.getMaTaiKhoan(),
                "Phê duyệt sửa tay trạng thái học vụ SV", "SINH_VIEN", maSV,
                Map.of("trangThaiHocVu", String.valueOf(sv.get("trangThaiHocVu"))),
                Map.of("trangThaiHocVu", newStatus, "maToTrinh", maToTrinh, "soQuyetDinh", String.valueOf(proposal.get("soQuyetDinh"))),
                ghiChu.isEmpty() ? String.valueOf(proposal.get("lyDo")) : ghiChu);

        Map<String, Object> out = ApprovalDao.getInstance().findById(conn, maToTrinh);
        out.put("auditLogId", logId);
        return out;
    }

    private Map<String, Object> handleApproveSectionProposal(Connection conn, Map<String, Object> proposal,
                                                             ProposalKind kind, String action,
                                                             AuthPrincipal approver, String ghiChu) throws SQLException {
        int maToTrinh = ((Number) proposal.get("maToTrinh")).intValue();
        String nguoiLap = String.valueOf(proposal.get("nguoiLap"));
        String[] codes = String.valueOf(proposal.get("maThamChieu")).split(",");

        boolean specialOpen = (kind == ProposalKind.LHP_SPECIAL_OPEN) || "APPROVE_SPECIAL_OPEN".equals(action);
        int affectedRegistrations = 0;
        int generatedRefunds = 0;

        for (String raw : codes) {
            String maLHP = raw.trim().toUpperCase(Locale.ROOT);
            if (maLHP.isEmpty()) continue;
            Map<String, Object> sec = PlanningDao.getInstance().findSectionById(conn, maLHP);
            if (sec == null) continue;
            String maHK = String.valueOf(sec.get("maHocKy"));
            Map<String, Object> sem = FinanceDao.getInstance().findFeeConfig(conn, maHK);
            boolean semLocked = sem != null && Boolean.TRUE.equals(sem.get("isLocked"));

            if (specialOpen) {
                PlanningDao.getInstance().updateSectionStatus(conn, maLHP, semLocked ? "Đã chốt lớp" : "Mở đăng ký");
            } else if (kind == ProposalKind.LHP_CANCEL_POST_LOCK || semLocked) {
                Map<String, Object> course = MasterDataDao.getInstance().findCourseById(conn, String.valueOf(sec.get("maMonHoc")));
                int soTC = course != null ? ((Number) course.get("soTinChi")).intValue() : 3;
                BigDecimal heSo = course != null ? (BigDecimal) course.get("heSoHocPhi") : BigDecimal.ONE;
                BigDecimal donGiaTC = sem != null ? (BigDecimal) sem.get("donGiaTinChi") : BigDecimal.ZERO;
                generatedRefunds += AppealAndApprovalDao.getInstance()
                        .cancelSectionAfterLockWithRefunds(conn, maLHP, maHK, soTC, donGiaTC, heSo);
            } else {
                BigDecimal donGiaTC = sem != null ? (BigDecimal) sem.get("donGiaTinChi") : BigDecimal.ZERO;
                affectedRegistrations += AppealAndApprovalDao.getInstance()
                        .cancelSectionBeforeLock(conn, maLHP, maHK, donGiaTC);
            }
        }

        ApprovalDao.getInstance().updateTpdtDecision(conn, maToTrinh, approver.getMaTaiKhoan(), "Trưởng P.ĐT đã duyệt");
        long logId = AuditLogDao.getInstance().insert(conn, nguoiLap, approver.getMaTaiKhoan(),
                specialOpen ? "Duyệt mở lớp đặc thù" : "Duyệt hủy lớp học phần",
                "LOP_HOC_PHAN", String.valueOf(proposal.get("maThamChieu")),
                Map.of("chiTietCu", String.valueOf(proposal.get("chiTietCu"))),
                Map.of("action", action, "affectedRegistrations", affectedRegistrations,
                        "generatedRefunds", generatedRefunds),
                ghiChu.isEmpty() ? String.valueOf(proposal.get("lyDo")) : ghiChu);

        Map<String, Object> out = ApprovalDao.getInstance().findById(conn, maToTrinh);
        out.put("affectedRegistrations", affectedRegistrations);
        out.put("generatedRefunds", generatedRefunds);
        out.put("auditLogId", logId);
        return out;
    }

    /**
     * SSD-03 / AC-15 Atomic Grade Unlock Approval:
     * Updates target score, recalculates DiemTK_He10 (BR-14) & 5-level grade, updates DON_PHUC_KHAO,
     * recalculates SINH_VIEN.CPA_ToanKhoa & TinChiTichLuy, and writes append-only AUDIT_LOG.
     */
    private Map<String, Object> handleApproveGradeUnlock(Connection conn, Map<String, Object> proposal,
                                                         AuthPrincipal approver, String ghiChu) throws SQLException {
        int maToTrinh = ((Number) proposal.get("maToTrinh")).intValue();
        String nguoiLap = String.valueOf(proposal.get("nguoiLap"));
        long maDK_KQHT;
        try {
            maDK_KQHT = Long.parseLong(String.valueOf(proposal.get("maThamChieu")).trim());
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã tham chiếu dòng điểm MaDK_KQHT trên tờ trình không hợp lệ.");
        }

        Map<String, Object> rec = AppealAndApprovalDao.getInstance().findGradeRecord(conn, maDK_KQHT, null, null);
        if (rec == null) {
            throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy dòng điểm #" + maDK_KQHT + ".");
        }
        if ("Đã tốt nghiệp".equals(rec.get("trangThaiHocVu"))) {
            throw AppException.of(ErrorCodes.ERR_GRAD_002);
        }

        ParsedGradeChange change = parseGradeChangeSpec(String.valueOf(proposal.get("chiTietDeXuat")));
        BigDecimal oldQT = (BigDecimal) rec.get("diemQT");
        BigDecimal oldGK = (BigDecimal) rec.get("diemGK");
        BigDecimal oldCK = (BigDecimal) rec.get("diemCK");
        BigDecimal diemCu = extractComponentScore(rec, change.loaiDiemSua);

        BigDecimal newQT = "QT".equals(change.loaiDiemSua) ? change.diemMoi : oldQT;
        BigDecimal newGK = "GK".equals(change.loaiDiemSua) ? change.diemMoi : oldGK;
        BigDecimal newCK = "CK".equals(change.loaiDiemSua) ? change.diemMoi : oldCK;

        boolean wasFinalLocked = Boolean.TRUE.equals(rec.get("coKhoaDiem"));
        BigDecimal newDiemTK = (BigDecimal) rec.get("diemTK_He10");
        String newDiemChu = (String) rec.get("diemChu");
        BigDecimal newDiemHe4 = (BigDecimal) rec.get("diemHe4");

        if (wasFinalLocked || newCK != null) {
            GradeCalculationUtil.GradeWeights weights = GradeCalculationUtil.parseWeights(String.valueOf(rec.get("tyTrongQT_GK_CK")));
            boolean camThi = Boolean.TRUE.equals(rec.get("coCamThi"));
            boolean vangThi = Boolean.TRUE.equals(rec.get("coVangThi")) && !"CK".equals(change.loaiDiemSua);
            GradeCalculationUtil.FinalGradeResult calc = GradeCalculationUtil.computeFinalGrade(
                    newQT, newGK, newCK, weights, camThi, vangThi);
            newDiemTK = calc.getDiemTKHe10();
            newDiemChu = calc.getDiemChu();
            newDiemHe4 = calc.getDiemHe4();
        }

        AppealAndApprovalDao.getInstance().updateUnlockedGrade(
                conn, maDK_KQHT, newQT, newGK, newCK, newDiemTK, newDiemChu, newDiemHe4, wasFinalLocked);

        // Update matching pending grade appeal if one exists
        String appealNote = ghiChu.isEmpty() ? "Trưởng P.ĐT đã phê duyệt mở khóa điều chỉnh điểm (Tờ trình #" + maToTrinh + ")." : ghiChu;
        AppealAndApprovalDao.getInstance().markAppealAdjustedForRegistration(conn, maDK_KQHT, change.diemMoi, appealNote);

        // Recalculate student's cumulative CPA & Earned Credits (BR-14 MAX per MaMonHoc)
        String maSV = String.valueOf(rec.get("maSV"));
        GradeCalculationUtil.CpaSummary cpaSummary = ExamDao.getInstance().recalculateAndPersistStudentCpa(conn, maSV);

        ApprovalDao.getInstance().updateTpdtDecision(conn, maToTrinh, approver.getMaTaiKhoan(), "Trưởng P.ĐT đã duyệt");

        long auditLogId = AuditLogDao.getInstance().insert(conn, nguoiLap, approver.getMaTaiKhoan(),
                "Phê duyệt Mở khóa Sửa điểm (BKN)", "DANG_KY_VA_KET_QUA_HOC_TAP", String.valueOf(maDK_KQHT),
                Map.of("loaiDiemSua", change.loaiDiemSua, "diemCu", String.valueOf(diemCu),
                        "diemTKCu", String.valueOf(rec.get("diemTK_He10"))),
                Map.of("loaiDiemSua", change.loaiDiemSua, "diemMoi", change.diemMoi,
                        "newDiemTK_He10", String.valueOf(newDiemTK), "newDiemChu", String.valueOf(newDiemChu),
                        "newCPA_ToanKhoa", cpaSummary.getCpaToanKhoa(), "maToTrinh", maToTrinh),
                ghiChu.isEmpty() ? String.valueOf(proposal.get("lyDo")) : ghiChu);

        // Matches FRS SSD-03 / AC-15 sample JSON response fields
        Map<String, Object> out = ApprovalDao.getInstance().findById(conn, maToTrinh);
        out.put("maDK_KQHT", maDK_KQHT);
        out.put("diemCu", diemCu);
        out.put("diemMoi", change.diemMoi);
        out.put("newDiemTK_He10", newDiemTK);
        out.put("newDiemChu", newDiemChu);
        out.put("newDiemHe4", newDiemHe4);
        out.put("newTinChiTichLuy", cpaSummary.getTinChiTichLuy());
        out.put("newCPA_ToanKhoa", cpaSummary.getCpaToanKhoa());
        out.put("auditLogId", auditLogId);
        return out;
    }

    private Map<String, Object> handleApproveOneTierEvaluation(Connection conn, Map<String, Object> proposal,
                                                               ProposalKind kind, AuthPrincipal approver, String ghiChu)
            throws SQLException {
        int maToTrinh = ((Number) proposal.get("maToTrinh")).intValue();
        String nguoiLap = String.valueOf(proposal.get("nguoiLap"));
        Map<String, Object> manifest = loadProposalManifest(proposal);

        int affected;
        int liftedCount = 0;
        if (kind == ProposalKind.CANH_BAO_HOC_VU) {
            List<String> warnList = extractManifestStringList(manifest, "warnStudents");
            List<String> liftList = extractManifestStringList(manifest, "liftWarningStudents");
            if (warnList.isEmpty() && liftList.isEmpty()) {
                warnList = extractStudentCodes(proposal);
            }
            int warned = AppealAndApprovalDao.getInstance().applyAcademicWarningBatch(conn, warnList);
            liftedCount = AppealAndApprovalDao.getInstance().liftAcademicWarningBatch(conn, liftList);
            affected = warned + liftedCount;
        } else {
            List<String> studentIds = extractManifestStringList(manifest, "students");
            if (studentIds.isEmpty()) {
                studentIds = extractStudentCodes(proposal);
            }
            affected = AppealAndApprovalDao.getInstance().markPreGraduationEligibleBatch(conn, studentIds);
        }

        ApprovalDao.getInstance().updateTpdtDecision(conn, maToTrinh, approver.getMaTaiKhoan(), "Trưởng P.ĐT đã duyệt");
        long logId = AuditLogDao.getInstance().insert(conn, nguoiLap, approver.getMaTaiKhoan(),
                "Phê duyệt xét " + proposal.get("loaiToTrinh"), "TO_TRINH_PHE_DUYET", String.valueOf(maToTrinh),
                Map.of("trangThai", String.valueOf(proposal.get("trangThai"))),
                Map.of("trangThai", "Trưởng P.ĐT đã duyệt", "affectedStudents", affected, "liftedWarnings", liftedCount),
                ghiChu.isEmpty() ? String.valueOf(proposal.get("lyDo")) : ghiChu);

        Map<String, Object> out = ApprovalDao.getInstance().findById(conn, maToTrinh);
        out.put("affectedStudents", affected);
        out.put("liftedWarnings", liftedCount);
        out.put("auditLogId", logId);
        return out;
    }

    private Map<String, Object> handleApproveTwoTierProposal(Connection conn, Map<String, Object> proposal,
                                                             ProposalKind kind, boolean isStage1Tpdt,
                                                             AuthPrincipal approver, String soQuyetDinh, String ghiChu)
            throws SQLException {
        int maToTrinh = ((Number) proposal.get("maToTrinh")).intValue();
        String nguoiLap = String.valueOf(proposal.get("nguoiLap"));
        String maThamChieu = String.valueOf(proposal.get("maThamChieu"));

        if (isStage1Tpdt) {
            int stage1Affected = 0;
            if (kind == ProposalKind.TOT_NGHIEP) {
                // UC-43 / BR-21: TP.ĐT Stage 1 approval moves eligible students to 'Đủ điều kiện tốt nghiệp'
                stage1Affected = AppealAndApprovalDao.getInstance()
                        .markGraduationStage1TpdtApproved(conn, maToTrinh, maThamChieu);
            }
            ApprovalDao.getInstance().updateTpdtDecision(conn, maToTrinh, approver.getMaTaiKhoan(), "Chờ Ban Giám hiệu phê duyệt");
            long logId = AuditLogDao.getInstance().insert(conn, nguoiLap, approver.getMaTaiKhoan(),
                    "Thẩm định TP.ĐT trình BGH (" + proposal.get("loaiToTrinh") + ")",
                    "TO_TRINH_PHE_DUYET", String.valueOf(maToTrinh),
                    Map.of("trangThai", "Chờ Trưởng P.ĐT duyệt"),
                    Map.of("trangThai", "Chờ Ban Giám hiệu phê duyệt", "stage1UpdatedStudents", stage1Affected),
                    ghiChu.isEmpty() ? "Trưởng P.ĐT đã thẩm định, trình Ban Giám hiệu ký ban hành QĐ." : ghiChu);
            Map<String, Object> out = ApprovalDao.getInstance().findById(conn, maToTrinh);
            out.put("stage1UpdatedStudents", stage1Affected);
            out.put("auditLogId", logId);
            return out;
        }

        // Stage 2: Ban Giám hiệu final approval & official Decision issuance
        String effectiveQd = (soQuyetDinh != null && !soQuyetDinh.isBlank())
                ? soQuyetDinh
                : (proposal.get("soQuyetDinh") != null && !String.valueOf(proposal.get("soQuyetDinh")).isBlank()
                ? String.valueOf(proposal.get("soQuyetDinh"))
                : ("QD-" + TimeUtil.today().getYear() + "-TT" + maToTrinh));

        Map<String, Object> manifest = loadProposalManifest(proposal);
        int affected = 0;
        if (kind == ProposalKind.CHUNG_CHI_NOI_BO) {
            List<Integer> certIds = extractManifestIntList(manifest, "certificateIds");
            if (!certIds.isEmpty()) {
                affected = AppealAndApprovalDao.getInstance()
                        .issueInternalCertificatesByIds(conn, certIds, approver.getMaTaiKhoan());
            } else {
                affected = AppealAndApprovalDao.getInstance()
                        .issueInternalCertificatesForProposal(conn, maThamChieu, approver.getMaTaiKhoan());
            }
        } else if (kind == ProposalKind.BUOC_THOI_HOC) {
            List<String> studentIds = extractManifestStringList(manifest, "students");
            if (studentIds.isEmpty()) {
                studentIds = extractStudentCodes(proposal);
            }
            affected = AppealAndApprovalDao.getInstance().dismissStudentsBatch(conn, studentIds);
        } else if (kind == ProposalKind.HOC_BONG) {
            List<String> studentIds = extractManifestStringList(manifest, "students");
            affected = !studentIds.isEmpty() ? studentIds.size() : extractStudentCodes(proposal).size();
        } else if (kind == ProposalKind.TOT_NGHIEP) {
            affected = AppealAndApprovalDao.getInstance().finalizeGraduationDecision(conn, maToTrinh, maThamChieu);
        }

        ApprovalDao.getInstance().updateBghDecision(conn, maToTrinh, approver.getMaTaiKhoan(), effectiveQd, "Đã ban hành QĐ");
        long logId = AuditLogDao.getInstance().insert(conn, nguoiLap, approver.getMaTaiKhoan(),
                "Ban Giám hiệu ban hành QĐ (" + proposal.get("loaiToTrinh") + ")",
                "TO_TRINH_PHE_DUYET", String.valueOf(maToTrinh),
                Map.of("trangThai", String.valueOf(proposal.get("trangThai"))),
                Map.of("trangThai", "Đã ban hành QĐ", "soQuyetDinh", effectiveQd, "affectedRecords", affected),
                ghiChu.isEmpty() ? ("Ban hành Quyết định số " + effectiveQd) : ghiChu);

        Map<String, Object> out = ApprovalDao.getInstance().findById(conn, maToTrinh);
        out.put("affectedRecords", affected);
        out.put("auditLogId", logId);
        return out;
    }

    // ==================== Helpers ====================

    private enum ProposalKind {
        DOI_TRANG_THAI_SV,
        LHP_CANCEL,
        LHP_SPECIAL_OPEN,
        LHP_CANCEL_POST_LOCK,
        SUA_DIEM,
        CHUNG_CHI_NOI_BO,
        HOC_BONG,
        BUOC_THOI_HOC,
        CANH_BAO_HOC_VU,
        TIEN_TOT_NGHIEP,
        TOT_NGHIEP,
        OTHER
    }

    private static ProposalKind classifyProposalKind(String raw) {
        if (raw == null) return ProposalKind.OTHER;
        String u = raw.trim().toUpperCase(Locale.ROOT);
        if (u.contains("DOI_TRANG_THAI") || u.contains("TRẠNG THÁI")) return ProposalKind.DOI_TRANG_THAI_SV;
        if (u.contains("HUY_SAU_CHOT") || u.contains("SAU CHỐT")) return ProposalKind.LHP_CANCEL_POST_LOCK;
        if (u.contains("MO_DAC_THU") || u.contains("ĐẶC THÙ")) return ProposalKind.LHP_SPECIAL_OPEN;
        if (u.contains("HUY_LOP") || u.contains("HUY_THIEU") || u.contains("HỦY LỚP")) return ProposalKind.LHP_CANCEL;
        if (u.contains("SUA_DIEM") || u.contains("ĐIỀU CHỈNH ĐIỂM") || u.contains("SỬA ĐIỂM")) return ProposalKind.SUA_DIEM;
        if (u.contains("CHUNG_CHI") || u.contains("CHỨNG CHỈ")) return ProposalKind.CHUNG_CHI_NOI_BO;
        if (u.contains("HOC_BONG") || u.contains("HỌC BỔNG")) return ProposalKind.HOC_BONG;
        if (u.contains("THOI_HOC") || u.contains("THÔI HỌC")) return ProposalKind.BUOC_THOI_HOC;
        if (u.contains("CANH_BAO") || u.contains("CẢNH BÁO")) return ProposalKind.CANH_BAO_HOC_VU;
        if (u.contains("TIEN_TOT_NGHIEP") || u.contains("TIỀN TỐT NGHIỆP")) return ProposalKind.TIEN_TOT_NGHIEP;
        if (u.contains("TOT_NGHIEP") || u.contains("TỐT NGHIỆP")) return ProposalKind.TOT_NGHIEP;
        return ProposalKind.OTHER;
    }

    private static void enforceApprovalPermission(AuthPrincipal approver, ProposalKind kind, boolean isStage1Tpdt) {
        if (!isStage1Tpdt) {
            if (!approver.hasPermission("ACAD_EVAL_BGH_DECIDE")) {
                throw AppException.of(ErrorCodes.ERR_RBAC_001,
                        "Tờ trình đang chờ Ban Giám hiệu phê duyệt (cần quyền ACAD_EVAL_BGH_DECIDE).");
            }
            return;
        }
        String required;
        switch (kind) {
            case DOI_TRANG_THAI_SV:
                required = "SV_STATUS_APPROVE";
                break;
            case LHP_CANCEL:
            case LHP_SPECIAL_OPEN:
            case LHP_CANCEL_POST_LOCK:
                required = "LHP_CANCEL_APPROVE";
                break;
            case SUA_DIEM:
                required = "GRADE_UNLOCK_APPROVE";
                break;
            default:
                required = "ACAD_EVAL_TPDT_APPROVE";
                break;
        }
        if (!approver.hasPermission(required)) {
            throw AppException.of(ErrorCodes.ERR_RBAC_001,
                    "Bạn không có quyền [" + required + "] để phê duyệt loại tờ trình này.");
        }
    }

    private static void restoreSectionsOnCancelReject(Connection conn, String maThamChieu) throws SQLException {
        for (String raw : maThamChieu.split(",")) {
            String maLHP = raw.trim().toUpperCase(Locale.ROOT);
            if (maLHP.isEmpty()) continue;
            Map<String, Object> sec = PlanningDao.getInstance().findSectionById(conn, maLHP);
            if (sec == null) continue;
            Map<String, Object> sem = FinanceDao.getInstance().findFeeConfig(conn, String.valueOf(sec.get("maHocKy")));
            boolean locked = sem != null && Boolean.TRUE.equals(sem.get("isLocked"));
            PlanningDao.getInstance().updateSectionStatus(conn, maLHP, locked ? "Đã chốt lớp" : "Mở đăng ký");
        }
    }

    private static final class ParsedGradeChange {
        final String loaiDiemSua;
        final BigDecimal diemMoi;

        ParsedGradeChange(String loaiDiemSua, BigDecimal diemMoi) {
            this.loaiDiemSua = loaiDiemSua;
            this.diemMoi = diemMoi;
        }
    }

    @SuppressWarnings("unchecked")
    private static ParsedGradeChange parseGradeChangeSpec(String chiTietDeXuat) {
        if (chiTietDeXuat == null || chiTietDeXuat.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tờ trình sửa điểm thiếu nội dung điểm đề xuất.");
        }
        String trimmed = chiTietDeXuat.trim();
        if (trimmed.startsWith("{")) {
            try {
                Map<String, Object> map = JsonUtil.mapper().readValue(trimmed, Map.class);
                String loai = String.valueOf(map.getOrDefault("loaiDiemSua", "CK")).trim().toUpperCase(Locale.ROOT);
                BigDecimal val = new BigDecimal(String.valueOf(map.get("diemDeXuat")).trim());
                if (!VALID_GRADE_COMPONENTS.contains(loai) || !ValidationUtil.isValidScoreRange(val)) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm đề xuất trong tờ trình không hợp lệ.");
                }
                return new ParsedGradeChange(loai, val);
            } catch (AppException e) {
                throw e;
            } catch (Exception ignored) {
                // fallback to regex parser for human-readable seed proposals
            }
        }
        Matcher m = HUMAN_SCORE_PROPOSAL.matcher(trimmed);
        if (m.find()) {
            String loai = m.group(1).toUpperCase(Locale.ROOT);
            BigDecimal val = new BigDecimal(m.group(2).replace(',', '.'));
            if (ValidationUtil.isValidScoreRange(val)) {
                return new ParsedGradeChange(loai, val);
            }
        }
        throw AppException.of(ErrorCodes.ERR_VAL_001, "Không thể phân tích chi tiết điểm đề xuất từ tờ trình: " + trimmed);
    }

    private static BigDecimal extractComponentScore(Map<String, Object> rec, String loaiDiem) {
        switch (loaiDiem) {
            case "QT": return (BigDecimal) rec.get("diemQT");
            case "GK": return (BigDecimal) rec.get("diemGK");
            default:   return (BigDecimal) rec.get("diemCK");
        }
    }

    private static List<String> extractStudentCodes(Map<String, Object> proposal) {
        List<String> out = new ArrayList<>();
        String ref = String.valueOf(proposal.get("maThamChieu"));
        for (String token : ref.split("[,;\\s]+")) {
            String t = token.trim().toUpperCase(Locale.ROOT);
            if (ValidationUtil.isValidMaSVFormat(t)) {
                out.add(t);
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> loadProposalManifest(Map<String, Object> proposal) {
        Object filesObj = proposal.get("minhChungFiles");
        List<String> candidates = new ArrayList<>();
        if (filesObj instanceof List<?>) {
            for (Object o : (List<?>) filesObj) {
                if (o != null) candidates.add(String.valueOf(o).trim());
            }
        }
        Object rawFile = proposal.get("fileMinhChung");
        if (rawFile != null) {
            String s = String.valueOf(rawFile).trim();
            if (!s.isEmpty() && !s.startsWith("[")) {
                candidates.add(s);
            }
        }
        for (String fn : candidates) {
            if (fn.endsWith(".json")) {
                String json = FileStorageService.getInstance().readProposalManifestJson(fn);
                if (json != null && !json.isBlank()) {
                    try {
                        Map<String, Object> parsed = JsonUtil.mapper().readValue(json, Map.class);
                        if (parsed != null) return parsed;
                    } catch (Exception ignored) {
                        // ignore malformed manifest
                    }
                }
            }
        }
        return Map.of();
    }

    private static List<String> extractManifestStringList(Map<String, Object> manifest, String key) {
        if (manifest == null || manifest.isEmpty()) return List.of();
        Object obj = manifest.get(key);
        if (!(obj instanceof List<?>)) return List.of();
        List<String> out = new ArrayList<>();
        for (Object item : (List<?>) obj) {
            if (item != null && !String.valueOf(item).isBlank()) {
                out.add(String.valueOf(item).trim().toUpperCase(Locale.ROOT));
            }
        }
        return out;
    }

    private static List<Integer> extractManifestIntList(Map<String, Object> manifest, String key) {
        if (manifest == null || manifest.isEmpty()) return List.of();
        Object obj = manifest.get(key);
        if (!(obj instanceof List<?>)) return List.of();
        List<Integer> out = new ArrayList<>();
        for (Object item : (List<?>) obj) {
            if (item instanceof Number) {
                out.add(((Number) item).intValue());
            } else if (item != null && String.valueOf(item).trim().matches("^\\d+$")) {
                out.add(Integer.parseInt(String.valueOf(item).trim()));
            }
        }
        return out;
    }

    private static String req(String val, String field) {
        if (val == null || val.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Trường bắt buộc [" + field + "] không được để trống.");
        }
        return val.trim();
    }
}
