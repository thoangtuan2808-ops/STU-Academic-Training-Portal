package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.ApprovalDao;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.CertificateDao;
import vn.edu.stu.portal.dao.EvaluationDao;
import vn.edu.stu.portal.dao.GraduationDao;
import vn.edu.stu.portal.dao.MasterDataDao;
import vn.edu.stu.portal.dao.ThesisDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.math.BigDecimal;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Business service for Module 7 Part E: Independent 4-Condition Dynamic Graduation Batch Evaluation,
 * 2-Tier Graduation Proposal (TP.ĐT -> BGH via API-077), and Student 4-Bar Graduation Progress
 * (UC-43 | API-104..105 | BR-21, BR-24, NFR-05).
 */
public class GraduationService {

    private static final Pattern YEAR_PATTERN = Pattern.compile("(20\\d{2})");

    private static volatile GraduationService instance;

    public static GraduationService getInstance() {
        if (instance == null) {
            synchronized (GraduationService.class) {
                if (instance == null) {
                    instance = new GraduationService();
                }
            }
        }
        return instance;
    }

    /**
     * Portal 2 Overview: GET /api/v1/graduations/overview?namXetTN=&maDotXetTN=
     */
    public Map<String, Object> getGraduationOverview(AuthPrincipal principal, Integer namXetTNParam,
                                                     String maDotXetTNParam) throws Exception {
        int nam = namXetTNParam != null ? namXetTNParam : TimeUtil.today().getYear();
        String maDot = (maDotXetTNParam != null && !maDotXetTNParam.isBlank())
                ? maDotXetTNParam.trim().toUpperCase(Locale.ROOT)
                : ("DOT_TN_" + nam + "_01");
        String khoaScope = (principal.hasRole("ROLE_GIAOVUKHOA")
                && !principal.hasAnyPermission("GRAD_EVAL_RUN", "ACAD_EVAL_RUN", "ACAD_EVAL_TPDT_APPROVE", "ACAD_EVAL_BGH_DECIDE"))
                ? principal.getMaKhoa() : null;

        try (Connection conn = DataSourceProvider.getConnection()) {
            Map<String, Object> vm = new LinkedHashMap<>();
            vm.put("namXetTN", nam);
            vm.put("maDotXetTN", maDot);
            vm.put("gradEvals", GraduationDao.getInstance().listGraduationRecordsByBatch(conn, nam, maDot));
            vm.put("thesisBatches", ThesisDao.getInstance().listBatches(conn, null, null));
            vm.put("thesisRegs", ThesisDao.getInstance().listRegistrations(conn, null, khoaScope, null, null));
            vm.put("pendingCerts", CertificateDao.getInstance().listCertificates(conn, null, "Quốc tế", null, null, null));
            vm.put("internalCerts", CertificateDao.getInstance().listCertificates(conn, null, "Nội bộ", null, null, null));
            vm.put("internalCertTypes", CertificateDao.getInstance().listInternalCertTypes(conn));
            vm.put("academicEvals", EvaluationDao.getInstance().listRecentEvaluationSummaries(conn));
            vm.put("semesters", MasterDataDao.getInstance().listSemesters());
            return vm;
        }
    }

    /**
     * API-104: POST /api/v1/graduations/batches/{maDotXetTN}/run
     * Runs independently of NAM_HOC_HOC_KY by (NamXetTN, MaDotXetTN):
     * - Bulk-loads all students, dynamic CTK thresholds, mandatory/replacement courses, locked grades & locked theses,
     *   required certificates per (MaNganh, NienKhoaApDung), and student certificates (0 N+1 queries -> < 60s / 5,000 SV).
     * - Snapshots NguongApDungJSON + 4 flags DatDK1..DatDK4 into HO_SO_XET_TOT_NGHIEP.
     * - Groups ONLY students passing all 4/4 conditions into TO_TRINH_PHE_DUYET for 2-tier approval (TP.ĐT -> BGH via API-077).
     */
    public Map<String, Object> runGraduationBatch(AuthPrincipal actor, String maDotXetTNRaw,
                                                  Integer namXetTNInput, boolean createApproval) throws Exception {
        if (maDotXetTNRaw == null || maDotXetTNRaw.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng nhập mã đợt xét tốt nghiệp (maDotXetTN).");
        }
        String maDot = maDotXetTNRaw.trim().toUpperCase(Locale.ROOT);
        if (maDot.length() > 20 || !maDot.matches("^[A-Z0-9_-]{3,20}$")) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã đợt xét tốt nghiệp phải dài 3–20 ký tự (chữ hoa, số, gạch dưới/ngang).");
        }
        int namXet = resolveNamXetTN(namXetTNInput, maDot);
        if (namXet < 2000 || namXet > 2100) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Năm xét tốt nghiệp (namXetTN) phải trong [2000..2100].");
        }

        long startedMs = System.currentTimeMillis();

        Map<String, Object> result = DataSourceProvider.inTransaction(conn -> {
            GraduationDao dao = GraduationDao.getInstance();

            // 6 Bulk SQL loads (ZERO N+1 queries -> NFR-05 < 60s for 5,000 students)
            List<GraduationDao.StudentGraduationCandidate> candidates = dao.loadCandidates(conn, null);
            Map<String, List<DrlAndEvaluationUtil.CurriculumCourseSpec>> ctkCoursesMap = dao.loadCurriculumCoursesByCtk(conn, null);
            Map<String, Map<String, BigDecimal>> bestGradesBySv = dao.loadBestCourseGradesByStudent(conn, null);
            Set<String> passedThesisSvs = dao.loadStudentsWithPassedLockedThesis(conn, null);
            Map<String, List<DrlAndEvaluationUtil.RequiredCertificateSpec>> reqCertsMap = dao.loadRequiredCertsByMajorCohort(conn);
            Map<String, List<DrlAndEvaluationUtil.StudentCertificateRecord>> svCertsMap = dao.loadStudentCertificates(conn, null);

            List<GraduationDao.UpsertGraduationRecord> toPersist = new ArrayList<>(candidates.size());
            int eligibleCount = 0;
            int ineligibleCount = 0;

            for (GraduationDao.StudentGraduationCandidate sv : candidates) {
                String certKey = GraduationDao.majorCohortKey(sv.maNganh, sv.nienKhoaApDung);
                DrlAndEvaluationUtil.Graduation4ConditionResult eval = DrlAndEvaluationUtil.evaluateGraduation4Conditions(
                        sv.maCTK, sv.maNganh, sv.nienKhoaApDung,
                        sv.tinChiTichLuy, sv.tongTinChiChuan,
                        sv.cpaToanKhoa, sv.cpaToiThieuTN,
                        sv.tongNgayCTXH, sv.soNgayCTXHToiThieu,
                        ctkCoursesMap.getOrDefault(sv.maCTK, List.of()),
                        bestGradesBySv.getOrDefault(sv.maSV, Map.of()),
                        passedThesisSvs.contains(sv.maSV),
                        reqCertsMap.getOrDefault(certKey, List.of()),
                        svCertsMap.getOrDefault(sv.maSV, List.of())
                );

                GraduationDao.UpsertGraduationRecord rec = new GraduationDao.UpsertGraduationRecord();
                rec.maSV = sv.maSV;
                rec.maToTrinh = null;
                rec.namXetTN = namXet;
                rec.maDotXetTN = maDot;
                rec.nguongApDungJson = eval.nguongApDungJson;
                rec.dk1 = eval.dk1TinChi;
                rec.dk2 = eval.dk2MonBatBuocCpa;
                rec.dk3 = eval.dk3Ctxh;
                rec.dk4 = eval.dk4ChungChi;
                rec.ketQuaXet = eval.ketQuaXet;
                rec.lyDoChuaDat = eval.lyDoChuaDat;
                rec.xepLoaiTN = eval.xepLoaiTN;
                toPersist.add(rec);

                if (eval.eligibleAll4) eligibleCount++;
                else ineligibleCount++;
            }

            // Persist all HO_SO_XET_TOT_NGHIEP snapshots in JDBC batch
            dao.batchUpsertGraduationRecords(conn, maDot, toPersist);

            // Auto-create/link TO_TRINH_PHE_DUYET ONLY for students passing all 4/4 conditions (BR-21 / AC-21)
            Map<String, Object> proposal = null;
            if (createApproval && eligibleCount > 0) {
                proposal = createOrReuseGraduationProposalTx(conn, actor, namXet, maDot, eligibleCount);
            }

            List<Map<String, Object>> persistedRows = dao.listGraduationRecordsByBatch(conn, namXet, maDot);
            long elapsedMs = System.currentTimeMillis() - startedMs;

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Chạy Xét Công nhận Tốt nghiệp 4 ĐK", "HO_SO_XET_TOT_NGHIEP", maDot,
                    null, Map.of("namXetTN", namXet, "maDotXetTN", maDot, "totalEvaluated", candidates.size(),
                            "eligibleCount", eligibleCount, "ineligibleCount", ineligibleCount,
                            "elapsedMs", elapsedMs, "maToTrinh", proposal != null ? proposal.get("maToTrinh") : 0),
                    "Xét công nhận tốt nghiệp 4 ĐK độc lập học kỳ theo ngưỡng động CTK & Chứng chỉ (BR-21 / API-104).");

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("namXetTN", namXet);
            out.put("maDotXetTN", maDot);
            out.put("totalEvaluated", candidates.size());
            out.put("eligibleCount", eligibleCount);
            out.put("ineligibleCount", ineligibleCount);
            out.put("elapsedMs", elapsedMs);
            out.put("proposal", proposal);
            out.put("items", persistedRows);
            return out;
        });
        AnalyticsService.getInstance().invalidateCache();
        return result;
    }

    /**
     * Explicit submit endpoint for Portal 2: POST /api/v1/graduations/batches/{maDotXetTN}/submit
     */
    public Map<String, Object> submitGraduationProposal(AuthPrincipal actor, String maDotXetTNRaw,
                                                        Integer namXetTNInput) throws Exception {
        String maDot = maDotXetTNRaw == null ? "" : maDotXetTNRaw.trim().toUpperCase(Locale.ROOT);
        int namXet = resolveNamXetTN(namXetTNInput, maDot);
        return DataSourceProvider.inTransaction(conn -> {
            List<Map<String, Object>> rows = GraduationDao.getInstance().listGraduationRecordsByBatch(conn, namXet, maDot);
            int eligibleCount = 0;
            for (Map<String, Object> r : rows) {
                if (Boolean.TRUE.equals(r.get("duDieuKien")) && !"Đã tốt nghiệp".equals(r.get("ketQuaXet"))) {
                    eligibleCount++;
                }
            }
            if (eligibleCount == 0) {
                throw new AppException(422, ErrorCodes.ERR_VAL_001.getCode(),
                        "Không có sinh viên nào đạt đủ 4/4 điều kiện tốt nghiệp trong đợt [" + maDot + "] để trình duyệt.");
            }
            return createOrReuseGraduationProposalTx(conn, actor, namXet, maDot, eligibleCount);
        });
    }

    /**
     * API-105: GET /api/v1/students/me/graduation-progress
     * Returns exact 4-bar graduation progress JSON matching FRS v1.2 Final Section 8.6.
     */
    public Map<String, Object> getMyGraduationProgress(AuthPrincipal principal) throws Exception {
        String maSV = principal.getMaTaiKhoan();
        try (Connection conn = DataSourceProvider.getConnection()) {
            GraduationDao dao = GraduationDao.getInstance();
            List<GraduationDao.StudentGraduationCandidate> list = dao.loadCandidates(conn, maSV);
            if (list.isEmpty()) {
                throw AppException.of(ErrorCodes.ERR_NOTFOUND_001, "Không tìm thấy hồ sơ sinh viên [" + maSV + "].");
            }
            GraduationDao.StudentGraduationCandidate sv = list.get(0);

            Map<String, List<DrlAndEvaluationUtil.CurriculumCourseSpec>> ctkCoursesMap = dao.loadCurriculumCoursesByCtk(conn, sv.maCTK);
            Map<String, Map<String, BigDecimal>> bestGradesBySv = dao.loadBestCourseGradesByStudent(conn, maSV);
            Set<String> passedThesis = dao.loadStudentsWithPassedLockedThesis(conn, maSV);
            Map<String, List<DrlAndEvaluationUtil.RequiredCertificateSpec>> reqCertsMap = dao.loadRequiredCertsByMajorCohort(conn);
            Map<String, List<DrlAndEvaluationUtil.StudentCertificateRecord>> svCertsMap = dao.loadStudentCertificates(conn, maSV);
            List<Map<String, Object>> myTheses = ThesisDao.getInstance().listRegistrations(conn, null, null, maSV, null);

            String certKey = GraduationDao.majorCohortKey(sv.maNganh, sv.nienKhoaApDung);
            DrlAndEvaluationUtil.Graduation4ConditionResult eval = DrlAndEvaluationUtil.evaluateGraduation4Conditions(
                    sv.maCTK, sv.maNganh, sv.nienKhoaApDung,
                    sv.tinChiTichLuy, sv.tongTinChiChuan,
                    sv.cpaToanKhoa, sv.cpaToiThieuTN,
                    sv.tongNgayCTXH, sv.soNgayCTXHToiThieu,
                    ctkCoursesMap.getOrDefault(sv.maCTK, List.of()),
                    bestGradesBySv.getOrDefault(maSV, Map.of()),
                    passedThesis.contains(maSV),
                    reqCertsMap.getOrDefault(certKey, List.of()),
                    svCertsMap.getOrDefault(maSV, List.of())
            );

            // Exact FRS v1.2 Final Section 8.6 JSON schema (+ Portal 1 friendly aliases)
            Map<String, Object> dk1 = new LinkedHashMap<>();
            dk1.put("dat", eval.dk1TinChi);
            dk1.put("hienTai", sv.tinChiTichLuy);
            dk1.put("yeuCauTheoCTK", sv.tongTinChiChuan);
            dk1.put("yeuCau", sv.tongTinChiChuan);

            Map<String, Object> dk2 = new LinkedHashMap<>();
            dk2.put("dat", eval.dk2MonBatBuocCpa);
            dk2.put("soMonBatBuocNo", eval.soMonBatBuocNo);
            dk2.put("monBatBuocConThieu", eval.missingMandatoryCourses);
            dk2.put("cpaToanKhoa", sv.cpaToanKhoa);
            dk2.put("yeuCauCPATheoCTK", sv.cpaToiThieuTN);
            dk2.put("yeuCauCPA", sv.cpaToiThieuTN);

            Map<String, Object> dk3 = new LinkedHashMap<>();
            dk3.put("dat", eval.dk3Ctxh);
            dk3.put("hienTai", sv.tongNgayCTXH);
            dk3.put("yeuCauCTXHTheoCTK", sv.soNgayCTXHToiThieu);
            dk3.put("yeuCau", sv.soNgayCTXHToiThieu);

            Map<String, Object> dk4 = new LinkedHashMap<>();
            dk4.put("dat", eval.dk4ChungChi);
            dk4.put("chiTiet", eval.certDetails);

            Map<String, Object> studentSummary = new LinkedHashMap<>();
            studentSummary.put("maSV", sv.maSV);
            studentSummary.put("hoTen", sv.hoTen);
            studentSummary.put("maLopHC", sv.maLopHC);
            studentSummary.put("coDatTienTN", sv.coDatTienTN);
            studentSummary.put("trangThaiHocVu", sv.trangThaiHocVu);

            Map<String, Object> ctkSummary = new LinkedHashMap<>();
            ctkSummary.put("maCTK", sv.maCTK);
            ctkSummary.put("nienKhoaApDung", sv.nienKhoaApDung);
            ctkSummary.put("tongTinChiChuan", sv.tongTinChiChuan);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("student", studentSummary);
            data.put("ctk", ctkSummary);
            data.put("maSV", sv.maSV);
            data.put("hoTen", sv.hoTen);
            data.put("maLopHC", sv.maLopHC);
            data.put("nienKhoaApDung", sv.nienKhoaApDung);
            data.put("maCTK", sv.maCTK);
            data.put("trangThaiHocVu", sv.trangThaiHocVu);
            data.put("dk1_TinChi", dk1);
            data.put("dk2_MonVaCPA", dk2);
            data.put("dk3_CTXH", dk3);
            data.put("dk4_ChungChi", dk4);
            data.put("ketLuanTamThoi", eval.ketQuaXet);
            data.put("xepLoaiDuKien", eval.xepLoaiTN);
            data.put("lyDoChuaDat", eval.lyDoChuaDat == null ? "" : eval.lyDoChuaDat);
            data.put("theses", myTheses);
            return data;
        }
    }

    // ==================== Helpers ====================

    private Map<String, Object> createOrReuseGraduationProposalTx(Connection conn, AuthPrincipal actor,
                                                                  int namXet, String maDot, int eligibleCount)
            throws java.sql.SQLException {
        GraduationDao dao = GraduationDao.getInstance();
        Integer existingProposalId = dao.findActiveProposalForBatch(conn, maDot);
        int maToTrinh;
        if (existingProposalId != null) {
            maToTrinh = existingProposalId;
        } else {
            String tieuDe = "Công nhận Tốt nghiệp đợt " + maDot + " năm " + namXet + " (" + eligibleCount + " SV đạt 4/4 ĐK)";
            String lyDo = "Tổng hợp sinh viên đạt đủ 4/4 điều kiện tốt nghiệp theo ngưỡng động CTK & Chứng chỉ từng khóa (BR-21).";
            maToTrinh = ApprovalDao.getInstance().insertProposal(
                    conn, actor.getMaTaiKhoan(), "Quyết định Tốt nghiệp", maDot,
                    tieuDe,
                    "Đạt 4/4 ĐK (" + eligibleCount + " SV)",
                    "TP.ĐT duyệt -> Đủ điều kiện tốt nghiệp; BGH ký QĐ -> Đã tốt nghiệp & cấp SoHieuVanBang",
                    lyDo, null, null, "Chờ Trưởng P.ĐT duyệt"
            );
        }
        dao.linkEligibleBatchRecordsToProposal(conn, maDot, maToTrinh);
        return ApprovalDao.getInstance().findById(conn, maToTrinh);
    }

    private static int resolveNamXetTN(Integer input, String maDot) {
        if (input != null && input > 0) return input;
        if (maDot != null) {
            Matcher m = YEAR_PATTERN.matcher(maDot);
            if (m.find()) return Integer.parseInt(m.group(1));
        }
        return TimeUtil.today().getYear();
    }
}
