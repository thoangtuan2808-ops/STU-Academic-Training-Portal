package vn.edu.stu.portal.service;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.DrlAndEvaluationUtil;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.FileStorageService;
import vn.edu.stu.portal.common.GradeCalculationUtil;
import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.config.TimeUtil;
import vn.edu.stu.portal.dao.ApprovalDao;
import vn.edu.stu.portal.dao.AuditLogDao;
import vn.edu.stu.portal.dao.EvaluationDao;
import vn.edu.stu.portal.security.AuthPrincipal;

import java.math.BigDecimal;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Business service for Module 7 Part C: Automated Batch Evaluation Engine
 * (ACADEMIC_WARNING, DISMISSAL, SCHOLARSHIP, PRE_GRADUATION | UC-41 | API-099 | BR-20, NFR-05).
 */
public class EvaluationService {

    private static final Set<String> VALID_TYPES = Set.of(
            "ACADEMIC_WARNING", "DISMISSAL", "SCHOLARSHIP", "PRE_GRADUATION"
    );
    private static final BigDecimal PASS_GRADE_4 = new BigDecimal("1.0");

    private static volatile EvaluationService instance;

    public static EvaluationService getInstance() {
        if (instance == null) {
            synchronized (EvaluationService.class) {
                if (instance == null) {
                    instance = new EvaluationService();
                }
            }
        }
        return instance;
    }

    public List<Map<String, Object>> getEvaluationSummaries() throws Exception {
        try (Connection conn = DataSourceProvider.getConnection()) {
            return EvaluationDao.getInstance().listRecentEvaluationSummaries(conn);
        }
    }

    /**
     * API-099: POST /api/v1/evaluations/run
     * - ACADEMIC_WARNING, DISMISSAL, SCHOLARSHIP: strictly require Main Semester (LoaiKy = 'Chính'; Summer -> 422 ERR-VAL-001).
     * - PRE_GRADUATION: independent of semester; dynamically reads CTK thresholds & CoTienQuyetKL = 1 per student.
     * - Set-based bulk queries achieve < 60s for 5,000 students (NFR-05).
     */
    public Map<String, Object> runEvaluation(AuthPrincipal actor, String evaluationTypeRaw,
                                             String maHocKyRaw, boolean createApproval,
                                             String tieuDeRaw, String lyDoRaw) throws Exception {
        if (evaluationTypeRaw == null || evaluationTypeRaw.isBlank()) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Vui lòng chọn loại tiến trình xét (ACADEMIC_WARNING, DISMISSAL, SCHOLARSHIP hoặc PRE_GRADUATION).");
        }
        String evalType = evaluationTypeRaw.trim().toUpperCase(Locale.ROOT);
        if (!VALID_TYPES.contains(evalType)) {
            throw AppException.of(ErrorCodes.ERR_VAL_001,
                    "Loại tiến trình xét [" + evalType + "] không hợp lệ.");
        }

        long startedMs = System.currentTimeMillis();

        return DataSourceProvider.inTransaction(conn -> {
            EvaluationDao dao = EvaluationDao.getInstance();
            EvaluationDao.SemesterInfo sem = null;

            // BR-20: Main semester mandatory for ACADEMIC_WARNING, DISMISSAL, SCHOLARSHIP; Summer -> 422 ERR-VAL-001
            if (!"PRE_GRADUATION".equals(evalType)) {
                if (maHocKyRaw == null || maHocKyRaw.isBlank()) {
                    throw new AppException(422, ErrorCodes.ERR_VAL_001.getCode(),
                            "Tiến trình [" + evalType + "] bắt buộc phải chọn Học kỳ Chính (maHocKy).");
                }
                sem = dao.findSemesterInfo(conn, maHocKyRaw.trim().toUpperCase(Locale.ROOT));
                if (sem == null) {
                    throw AppException.of(ErrorCodes.ERR_NOTFOUND_001,
                            "Không tìm thấy học kỳ [" + maHocKyRaw + "].");
                }
                if (!"Chính".equals(sem.loaiKy)) {
                    throw new AppException(422, ErrorCodes.ERR_VAL_001.getCode(),
                            "BR-20: Không được chạy xét Cảnh báo học vụ, Buộc thôi học hoặc Học bổng trên Học kỳ Hè ("
                                    + sem.maHocKy + "). Chỉ áp dụng trên Học kỳ Chính.");
                }
            }

            List<Map<String, Object>> matchedItems = new ArrayList<>();
            List<String> primaryStudentCodes = new ArrayList<>();
            List<String> liftWarningCodes = new ArrayList<>();
            List<String> previewLabels = new ArrayList<>();

            int totalScanned;
            String loaiToTrinh;
            String loaiXetLabel;
            String capDuyetLabel;
            String phamViLabel;

            switch (evalType) {
                case "ACADEMIC_WARNING": {
                    loaiToTrinh = "CANH_BAO_HOC_VU";
                    loaiXetLabel = "Cảnh báo học vụ (Học kỳ Chính)";
                    capDuyetLabel = "1 cấp: TP.ĐT duyệt áp dụng ngay";
                    phamViLabel = sem.maHocKy;

                    List<EvaluationDao.StudentEvalProfile> students = dao.loadCandidateStudents(conn, false);
                    totalScanned = students.size();
                    Map<String, List<GradeCalculationUtil.CourseAttempt>> attemptsBySv =
                            dao.loadSemesterLockedAttempts(conn, sem.maHocKy);

                    for (EvaluationDao.StudentEvalProfile sv : students) {
                        List<GradeCalculationUtil.CourseAttempt> attempts = attemptsBySv.get(sv.maSV);
                        if (attempts == null || attempts.isEmpty()) continue;

                        BigDecimal gpa = GradeCalculationUtil.computeSemesterGpa(attempts);
                        int yearOfStudy = DrlAndEvaluationUtil.resolveYearOfStudy(sv.nienKhoa, sem.namHoc, sem.maHocKy);
                        DrlAndEvaluationUtil.WarningEvaluation eval = DrlAndEvaluationUtil.evaluateAcademicWarning(
                                sv.trangThaiHocVu, gpa, sv.cpaToanKhoa, yearOfStudy, sem.maHocKy);

                        if (eval.outcome == DrlAndEvaluationUtil.WarningOutcome.WARN) {
                            primaryStudentCodes.add(sv.maSV);
                            Map<String, Object> item = baseStudentItem(sv);
                            item.put("action", "WARN");
                            item.put("gpaHocKy", gpa);
                            item.put("gpaThreshold", eval.gpaThreshold);
                            item.put("cpaThreshold", eval.cpaThreshold);
                            item.put("namThu", yearOfStudy);
                            item.put("lyDo", eval.reason);
                            matchedItems.add(item);
                            if (previewLabels.size() < 50) {
                                previewLabels.add(sv.maSV + " – " + sv.hoTen + " [Cảnh báo: " + eval.reason + "]");
                            }
                        } else if (eval.outcome == DrlAndEvaluationUtil.WarningOutcome.LIFT_WARNING) {
                            liftWarningCodes.add(sv.maSV);
                            Map<String, Object> item = baseStudentItem(sv);
                            item.put("action", "LIFT_WARNING");
                            item.put("gpaHocKy", gpa);
                            item.put("gpaThreshold", eval.gpaThreshold);
                            item.put("cpaThreshold", eval.cpaThreshold);
                            item.put("namThu", yearOfStudy);
                            item.put("lyDo", eval.reason);
                            matchedItems.add(item);
                            if (previewLabels.size() < 50) {
                                previewLabels.add(sv.maSV + " – " + sv.hoTen + " [Gỡ cảnh báo: " + eval.reason + "]");
                            }
                        }
                    }
                    break;
                }

                case "DISMISSAL": {
                    loaiToTrinh = "BUOC_THOI_HOC";
                    loaiXetLabel = "Buộc thôi học (Học kỳ Chính)";
                    capDuyetLabel = "2 cấp: TP.ĐT thẩm định -> BGH ký QĐ";
                    phamViLabel = sem.maHocKy;

                    List<EvaluationDao.StudentEvalProfile> students = dao.loadCandidateStudents(conn, true);
                    totalScanned = students.size();
                    Map<String, List<GradeCalculationUtil.CourseAttempt>> attemptsBySv =
                            dao.loadSemesterLockedAttempts(conn, sem.maHocKy);

                    for (EvaluationDao.StudentEvalProfile sv : students) {
                        List<GradeCalculationUtil.CourseAttempt> attempts = attemptsBySv.get(sv.maSV);
                        boolean warnedThisTerm = false;
                        BigDecimal gpa = null;
                        if (attempts != null && !attempts.isEmpty()) {
                            gpa = GradeCalculationUtil.computeSemesterGpa(attempts);
                            int yearOfStudy = DrlAndEvaluationUtil.resolveYearOfStudy(sv.nienKhoa, sem.namHoc, sem.maHocKy);
                            DrlAndEvaluationUtil.WarningEvaluation w = DrlAndEvaluationUtil.evaluateAcademicWarning(
                                    sv.trangThaiHocVu, gpa, sv.cpaToanKhoa, yearOfStudy, sem.maHocKy);
                            warnedThisTerm = (w.outcome == DrlAndEvaluationUtil.WarningOutcome.WARN);
                        }

                        DrlAndEvaluationUtil.DismissalEvaluation dis = DrlAndEvaluationUtil.evaluateDismissal(
                                sv.coCanhBaoKyTruoc, sv.soLanCanhBaoLuyKe, warnedThisTerm,
                                sv.nienKhoa, sem.ngayKetThuc, sv.thoiGianDaoTaoToiDa);
                        if (dis.dismissed) {
                            primaryStudentCodes.add(sv.maSV);
                            Map<String, Object> item = baseStudentItem(sv);
                            item.put("gpaHocKy", gpa);
                            item.put("soLanCanhBaoLuyKe", sv.soLanCanhBaoLuyKe);
                            item.put("coCanhBaoKyTruoc", sv.coCanhBaoKyTruoc);
                            item.put("lyDo", dis.reason);
                            matchedItems.add(item);
                            if (previewLabels.size() < 50) {
                                previewLabels.add(sv.maSV + " – " + sv.hoTen + " [" + dis.reason + "]");
                            }
                        }
                    }
                    break;
                }

                case "SCHOLARSHIP": {
                    loaiToTrinh = "HOC_BONG";
                    loaiXetLabel = "Học bổng Khuyến khích học tập (Học kỳ Chính)";
                    capDuyetLabel = "2 cấp: TP.ĐT thẩm định -> BGH ký QĐ";
                    phamViLabel = sem.maHocKy;

                    List<EvaluationDao.StudentEvalProfile> students = dao.loadCandidateStudents(conn, false);
                    totalScanned = students.size();
                    Map<String, List<DrlAndEvaluationUtil.ScholarshipCourseRow>> coursesBySv =
                            dao.loadSemesterScholarshipCourses(conn, sem.maHocKy);
                    Map<String, EvaluationDao.StudentDrlSnapshot> drlBySv =
                            dao.loadSemesterDrlSnapshots(conn, sem.maHocKy);

                    for (EvaluationDao.StudentEvalProfile sv : students) {
                        EvaluationDao.StudentDrlSnapshot drl = drlBySv.get(sv.maSV);
                        DrlAndEvaluationUtil.ScholarshipEvaluation sc = DrlAndEvaluationUtil.evaluateScholarship(
                                sv.trangThaiHocVu,
                                coursesBySv.get(sv.maSV),
                                drl != null ? drl.diemCap3Ctsv : null,
                                drl != null && drl.lockedLevel3,
                                drl != null ? drl.diemTruMuc2 : 0
                        );
                        if (sc.eligible) {
                            primaryStudentCodes.add(sv.maSV);
                            Map<String, Object> item = baseStudentItem(sv);
                            item.put("loaiHocBong", sc.tier);
                            item.put("tinChiHocMoiLan1", sc.firstAttemptCredits);
                            item.put("gpaLan1", sc.firstAttemptGpa);
                            item.put("diemDRLCap3", sc.drlScore);
                            item.put("lyDo", sc.reason);
                            matchedItems.add(item);
                            if (previewLabels.size() < 50) {
                                previewLabels.add(sv.maSV + " – " + sv.hoTen + " [" + sc.tier + ": GPA " + sc.firstAttemptGpa + ", ĐRL " + sc.drlScore + "]");
                            }
                        }
                    }
                    break;
                }

                default: {
                    // PRE_GRADUATION: Independent of semester, dynamic per CHUONG_TRINH_KHUNG(MaCTK)
                    loaiToTrinh = "TIEN_TOT_NGHIEP";
                    loaiXetLabel = "Xét Tiền tốt nghiệp (Độc lập học kỳ – Ngưỡng động CTK)";
                    capDuyetLabel = "1 cấp: TP.ĐT duyệt bật ngay CoDatTienTN = 1";
                    phamViLabel = "Độc lập học kỳ (toàn trường theo CTK từng khóa)";

                    List<EvaluationDao.StudentEvalProfile> students = dao.loadCandidateStudents(conn, false);
                    totalScanned = students.size();
                    Map<String, List<String>> prereqsByCtk = dao.loadThesisPrereqsByCtk(conn);
                    Map<String, List<EvaluationDao.StudentCourseBest>> bestBySv = dao.loadBestCourseGradesAllStudents(conn);

                    for (EvaluationDao.StudentEvalProfile sv : students) {
                        if (sv.coDatTienTN) continue; // Already achieved pre-graduation

                        List<EvaluationDao.StudentCourseBest> bestRows = bestBySv.getOrDefault(sv.maSV, List.of());
                        int owedCredits = 0;
                        Map<String, BigDecimal> gradeMap = new HashMap<>();
                        for (EvaluationDao.StudentCourseBest b : bestRows) {
                            gradeMap.put(b.maMonHoc, b.bestHe4);
                            if (b.bestHe4.compareTo(PASS_GRADE_4) < 0) {
                                owedCredits += b.soTinChi;
                            }
                        }

                        DrlAndEvaluationUtil.PreGraduationEvaluation pg = DrlAndEvaluationUtil.evaluatePreGraduation(
                                sv.tinChiTichLuy, sv.cpaToanKhoa,
                                sv.tongTinChiChuan, sv.tyLeTinChiTienTN, sv.soTinChiNoToiDaTienTN, sv.cpaToiThieuTienTN,
                                owedCredits, prereqsByCtk.getOrDefault(sv.maCTK, List.of()), gradeMap
                        );
                        if (pg.eligible) {
                            primaryStudentCodes.add(sv.maSV);
                            Map<String, Object> item = baseStudentItem(sv);
                            item.put("tyLeTinChiTienTN", sv.tyLeTinChiTienTN);
                            item.put("tinChiYeuCauTienTN", pg.requiredCredits);
                            item.put("soTinChiNo", pg.owedCredits);
                            item.put("soTinChiNoToiDa", sv.soTinChiNoToiDaTienTN);
                            item.put("cpaToiThieuTienTN", sv.cpaToiThieuTienTN);
                            item.put("lyDo", pg.reason);
                            matchedItems.add(item);
                            if (previewLabels.size() < 50) {
                                previewLabels.add(sv.maSV + " – " + sv.hoTen + " (" + sv.maCTK + ") [" + pg.reason + "]");
                            }
                        }
                    }
                    break;
                }
            }

            // Optionally persist approval proposal (TO_TRINH_PHE_DUYET + Private Storage manifest for API-077)
            Map<String, Object> proposal = null;
            int totalTargeted = primaryStudentCodes.size() + liftWarningCodes.size();
            if (createApproval && totalTargeted > 0) {
                Map<String, Object> manifest = new LinkedHashMap<>();
                manifest.put("evaluationType", evalType);
                manifest.put("maHocKy", sem != null ? sem.maHocKy : null);
                if ("ACADEMIC_WARNING".equals(evalType)) {
                    manifest.put("warnStudents", primaryStudentCodes);
                    manifest.put("liftWarningStudents", liftWarningCodes);
                } else {
                    manifest.put("students", primaryStudentCodes);
                }
                String manifestFile = FileStorageService.getInstance()
                        .storeProposalManifestJson("eval_" + evalType.toLowerCase(Locale.ROOT), JsonUtil.toJson(manifest));

                String ref = ("EVAL_" + evalType + "_" + (sem != null ? sem.maHocKy : TimeUtil.today().toString()));
                if (ref.length() > 50) ref = ref.substring(0, 50);

                String tieuDe = (tieuDeRaw != null && !tieuDeRaw.isBlank())
                        ? tieuDeRaw.trim()
                        : ("Tờ trình " + loaiXetLabel + " (" + totalTargeted + " SV)");
                String chiTietDeXuat = "ACADEMIC_WARNING".equals(evalType)
                        ? ("Cảnh báo " + primaryStudentCodes.size() + " SV; Gỡ cảnh báo " + liftWarningCodes.size() + " SV.")
                        : ("Đề nghị áp dụng cho " + primaryStudentCodes.size() + " sinh viên đạt điều kiện (" + phamViLabel + ").");
                String lyDo = (lyDoRaw != null && !lyDoRaw.isBlank())
                        ? lyDoRaw.trim()
                        : ("Kết quả quét tự động " + loaiXetLabel + " theo quy tắc BR-20 (API-099).");

                int maToTrinh = ApprovalDao.getInstance().insertProposal(
                        conn, actor.getMaTaiKhoan(), loaiToTrinh, ref,
                        tieuDe, "Quét " + totalScanned + " SV", chiTietDeXuat,
                        lyDo, manifestFile, null, "Chờ Trưởng P.ĐT duyệt"
                );
                proposal = ApprovalDao.getInstance().findById(conn, maToTrinh);
            }

            long elapsedMs = System.currentTimeMillis() - startedMs;

            AuditLogDao.getInstance().insert(conn, actor.getMaTaiKhoan(), null,
                    "Chạy quét tự động " + evalType, "SINH_VIEN",
                    sem != null ? sem.maHocKy : "PRE_GRADUATION",
                    null, Map.of("evaluationType", evalType, "scanned", totalScanned,
                            "matched", matchedItems.size(), "elapsedMs", elapsedMs,
                            "maToTrinh", proposal != null ? proposal.get("maToTrinh") : 0),
                    "Chạy tiến trình xét tự động theo ngưỡng BR-20 (API-099).");

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("maLoai", evalType);
            out.put("evaluationType", evalType);
            out.put("loaiXet", loaiXetLabel);
            out.put("phamVi", phamViLabel);
            out.put("maHocKy", sem != null ? sem.maHocKy : null);
            out.put("capDuyet", capDuyetLabel);
            out.put("lanChayCuoi", TimeUtil.nowIso());
            out.put("totalScanned", totalScanned);
            out.put("soLuongDat", matchedItems.size());
            out.put("warnCount", "ACADEMIC_WARNING".equals(evalType) ? primaryStudentCodes.size() : 0);
            out.put("liftWarningCount", liftWarningCodes.size());
            out.put("elapsedMs", elapsedMs);
            out.put("previewStudents", previewLabels);
            out.put("items", matchedItems);
            out.put("proposal", proposal);
            return out;
        });
    }

    private static Map<String, Object> baseStudentItem(EvaluationDao.StudentEvalProfile sv) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maSV", sv.maSV);
        m.put("hoTen", sv.hoTen);
        m.put("maLopHC", sv.maLopHC);
        m.put("nienKhoa", sv.nienKhoa);
        m.put("maCTK", sv.maCTK);
        m.put("tinChiTichLuy", sv.tinChiTichLuy);
        m.put("cpaToanKhoa", sv.cpaToanKhoa);
        m.put("trangThaiHocVu", sv.trangThaiHocVu);
        return m;
    }
}
