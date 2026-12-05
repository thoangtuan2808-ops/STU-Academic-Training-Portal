package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.ExamService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

/**
 * Module 6 Part B Servlet: Exam Nominations, Paper Handover, Eligibility (BM-EXAM-01),
 * Blind Phach Generation, Blind Grading (BR-13 / BM-EXAM-02), Atomic Merge & Publish (BR-14),
 * and Student Exam Schedules & Transcript (UC-33..UC-36 | API-078..087):
 * - GET          /api/v1/exams/overview                             (Portal 2 overview)
 * - POST         /api/v1/exams/nominations                          (API-078)
 * - PATCH        /api/v1/exams/{maLHP}/paper-handover               (API-079)
 * - POST         /api/v1/exams/eligibility/run                      (API-080)
 * - GET          /api/v1/exams/course-sections/{maLHP}/bm-exam-01   (API-080 BM-EXAM-01 .xlsx)
 * - GET          /api/v1/exams/bags/{maTui}/bm-exam-01              (API-080 BM-EXAM-01 .xlsx)
 * - POST         /api/v1/exams/bags/generate-phach                  (API-081)
 * - PUT          /api/v1/exams/bags/{maTui}/assign-grader           (API-082)
 * - GET          /api/v1/students/me/exam-schedules                 (API-083 - exact match)
 * - GET          /api/v1/exams/bags                                 (Portal 1 GV assigned bags)
 * - GET/PUT      /api/v1/exams/bags/{maTui}/grades                  (API-084 - strictly 5 anonymous cols)
 * - GET          /api/v1/exams/bags/{maTui}/grades/export           (API-084 - BM-EXAM-02 5-col .xlsx)
 * - POST         /api/v1/exams/bags/{maTui}/lock                    (API-085)
 * - POST         /api/v1/exams/course-sections/{maLHP}/merge-publish (API-086)
 * - GET          /api/v1/students/me/transcript                     (API-087 - exact match)
 */
@WebServlet(
        name = "ExamServlet",
        urlPatterns = {
                "/api/v1/exams",
                "/api/v1/exams/*",
                "/api/v1/students/me/exam-schedules",
                "/api/v1/students/me/transcript"
        }
)
@MultipartConfig(
        fileSizeThreshold = 512 * 1024,
        maxFileSize = 6L * 1024 * 1024,
        maxRequestSize = 10L * 1024 * 1024
)
public class ExamServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            // API-083: GET /api/v1/students/me/exam-schedules
            if ("/api/v1/students/me/exam-schedules".equals(sp)) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                        "SV_PROFILE_SELF_VIEW", "DKHP_REGISTER_SELF");
                List<Map<String, Object>> schedules = ExamService.getInstance()
                        .getMyExamSchedules(principal, req.getParameter("maHocKy"));
                writeSuccess(resp, schedules, "Tải lịch thi và số báo danh sinh viên thành công.");
                return;
            }

            // API-087: GET /api/v1/students/me/transcript
            if ("/api/v1/students/me/transcript".equals(sp)) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                        "SV_PROFILE_SELF_VIEW", "APPEAL_SUBMIT_SELF");
                Map<String, Object> transcript = ExamService.getInstance().getMyTranscript(principal);
                writeSuccess(resp, transcript, "Tải bảng điểm cá nhân, GPA học kỳ và CPA toàn khóa thành công.");
                return;
            }

            if ("/api/v1/exams".equals(sp)) {
                // Portal 2 overview: GET /api/v1/exams/overview
                if (segs.size() == 1 && "overview".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                            "EXAM_NOMINATE_GV", "EXAM_ROOM_PHACH_MANAGE", "EXAM_MERGE_PUBLISH",
                            "APPEAL_PROCESS", "DASHBOARD_BI_VIEW", "AUDIT_VIEW");
                    Map<String, Object> vm = ExamService.getInstance()
                            .getExamsOverview(principal, req.getParameter("maKhoa"));
                    writeSuccess(resp, vm, "Tải tổng quan điều phối khảo thí & phúc khảo thành công.");
                    return;
                }

                // Portal 1 GV assigned bags: GET /api/v1/exams/bags
                if (segs.size() == 1 && "bags".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "EXAM_PHACH_GRADE");
                    List<Map<String, Object>> bags = ExamService.getInstance().listMyAssignedBags(principal);
                    writeSuccess(resp, bags, "Tải danh sách túi bài thi được giao chấm thành công.");
                    return;
                }

                // API-084: GET /api/v1/exams/bags/{maTui}/grades (JSON or ?format=xlsx BM-EXAM-02)
                if (segs.size() == 3 && "bags".equalsIgnoreCase(segs.get(0)) && "grades".equalsIgnoreCase(segs.get(2))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "EXAM_PHACH_GRADE");
                    String maTui = segs.get(1);
                    if ("xlsx".equalsIgnoreCase(req.getParameter("format"))) {
                        streamXlsx(resp, ExamService.getInstance().exportBmExam02Xlsx(principal, maTui),
                                "BM-EXAM-02_" + maTui + ".xlsx");
                        return;
                    }
                    Map<String, Object> data = ExamService.getInstance().getBlindGradesForBag(principal, maTui);
                    writeSuccess(resp, data, "Tải danh sách phách ẩn danh thành công.");
                    return;
                }

                // API-084: GET /api/v1/exams/bags/{maTui}/grades/export (BM-EXAM-02 5-column Excel)
                if (segs.size() == 4 && "bags".equalsIgnoreCase(segs.get(0))
                        && "grades".equalsIgnoreCase(segs.get(2)) && "export".equalsIgnoreCase(segs.get(3))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                            "EXAM_PHACH_GRADE", "EXAM_ROOM_PHACH_MANAGE", "EXAM_MERGE_PUBLISH");
                    String maTui = segs.get(1);
                    streamXlsx(resp, ExamService.getInstance().exportBmExam02Xlsx(principal, maTui),
                            "BM-EXAM-02_" + maTui + ".xlsx");
                    return;
                }

                // API-080: GET /api/v1/exams/bags/{maTui}/bm-exam-01 OR /api/v1/exams/course-sections/{maLHP}/bm-exam-01
                if (segs.size() == 3 && "bm-exam-01".equalsIgnoreCase(segs.get(2))
                        && ("bags".equalsIgnoreCase(segs.get(0)) || "course-sections".equalsIgnoreCase(segs.get(0)))) {
                    AuthAndRbacFilter.requireAnyPermission(req,
                            "EXAM_ROOM_PHACH_MANAGE", "EXAM_MERGE_PUBLISH", "DASHBOARD_BI_VIEW", "AUDIT_VIEW");
                    String code = segs.get(1);
                    streamXlsx(resp, ExamService.getInstance().exportBmExam01Xlsx(code),
                            "BM-EXAM-01_" + code + ".xlsx");
                    return;
                }
            }
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            if ("/api/v1/exams".equals(sp)) {
                // API-078: POST /api/v1/exams/nominations
                if (segs.size() == 1 && "nominations".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "EXAM_NOMINATE_GV");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> saved = ExamService.getInstance().saveNominations(actor, body);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, saved,
                            "Đã lưu danh sách giảng viên Khoa đề cử coi/chấm thi & phúc khảo.");
                    return;
                }

                // API-080: POST /api/v1/exams/eligibility/run
                if (segs.size() == 2 && "eligibility".equalsIgnoreCase(segs.get(0)) && "run".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "EXAM_ROOM_PHACH_MANAGE");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> res = ExamService.getInstance().runEligibility(actor, body);
                    writeSuccess(resp, res,
                            "Đã xét điều kiện dự thi (chỉ cấm thi khi vắng > 20%; nợ học phí gắn cờ cam kết, không cấm thi).");
                    return;
                }

                // API-081: POST /api/v1/exams/bags/generate-phach
                if (segs.size() == 2 && "bags".equalsIgnoreCase(segs.get(0)) && "generate-phach".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "EXAM_ROOM_PHACH_MANAGE");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> bag = ExamService.getInstance().generateBlindPhachBag(actor, body);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, bag,
                            "Đã đóng túi bài thi và dọc phách ẩn danh (SoPhachAnDanh UNIQUE) thành công.");
                    return;
                }

                // API-085: POST /api/v1/exams/bags/{maTui}/lock
                if (segs.size() == 3 && "bags".equalsIgnoreCase(segs.get(0)) && "lock".equalsIgnoreCase(segs.get(2))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "EXAM_PHACH_GRADE");
                    Map<String, Object> locked = ExamService.getInstance().lockBlindBag(principal, segs.get(1));
                    writeSuccess(resp, locked,
                            "Đã khóa điểm túi phách thành công! Sẵn sàng cho Phòng Đào tạo ghép phách & công bố.");
                    return;
                }

                // API-086: POST /api/v1/exams/course-sections/{maLHP}/merge-publish
                if (segs.size() == 3 && "course-sections".equalsIgnoreCase(segs.get(0))
                        && "merge-publish".equalsIgnoreCase(segs.get(2))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "EXAM_MERGE_PUBLISH");
                    Map<String, Object> merged = ExamService.getInstance().mergeAndPublishSection(actor, segs.get(1));
                    writeSuccess(resp, merged,
                            "Đã ghép phách, tính điểm tổng kết (BR-14), cập nhật CPA toàn khóa và công bố điểm thành công.");
                    return;
                }
            }
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            if ("/api/v1/exams".equals(sp)) {
                // API-082: PUT /api/v1/exams/bags/{maTui}/assign-grader
                if (segs.size() == 3 && "bags".equalsIgnoreCase(segs.get(0)) && "assign-grader".equalsIgnoreCase(segs.get(2))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "EXAM_ROOM_PHACH_MANAGE");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> updated = ExamService.getInstance()
                            .assignGraderToBag(actor, segs.get(1), str(body, "maGVCham", "maGV"));
                    writeSuccess(resp, updated, "Đã giao túi bài thi dọc phách cho giảng viên chấm thành công.");
                    return;
                }

                // API-084: PUT /api/v1/exams/bags/{maTui}/grades (JSON or BM-EXAM-02 .xlsx upload)
                if (segs.size() == 3 && "bags".equalsIgnoreCase(segs.get(0)) && "grades".equalsIgnoreCase(segs.get(2))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "EXAM_PHACH_GRADE");
                    Map<String, Object> body = null;
                    byte[] xlsxBytes = null;
                    if (isMultipart(req)) {
                        Part p = findFilePart(req, "excelFile", "file", "xlsxFile");
                        if (p != null && p.getSize() > 0) {
                            try (InputStream is = p.getInputStream()) {
                                xlsxBytes = is.readAllBytes();
                            }
                        }
                    } else {
                        body = readJsonMap(req);
                    }
                    Map<String, Object> saved = ExamService.getInstance()
                            .saveBlindGrades(principal, segs.get(1), body, xlsxBytes);
                    writeSuccess(resp, saved, "Đã lưu tạm điểm túi phách ẩn danh thành công.");
                    return;
                }
            }
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }

    @Override
    protected void doPatch(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        // API-079: PATCH /api/v1/exams/{maLHP}/paper-handover
        if ("/api/v1/exams".equals(sp) && segs.size() == 2 && "paper-handover".equalsIgnoreCase(segs.get(1))) {
            try {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "EXAM_NOMINATE_GV");
                boolean handedOver = true;
                String ct = req.getContentType();
                if (ct != null && ct.toLowerCase().contains("json") && req.getContentLengthLong() != 0) {
                    Map<String, Object> body = readJsonMap(req);
                    if (!body.isEmpty()) {
                        handedOver = boolVal(body, true, "coBanGiaoDeThi", "daBanGiaoDeThi");
                    }
                }
                Map<String, Object> res = ExamService.getInstance().confirmPaperHandover(actor, segs.get(0), handedOver);
                writeSuccess(resp, res, "Đã xác nhận bàn giao đề thi cho Phòng Đào tạo thành công.");
                return;
            } catch (AppException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) {
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }

    private static void streamXlsx(HttpServletResponse resp, byte[] bytes, String fileName) throws IOException {
        resp.setStatus(HttpServletResponse.SC_OK);
        resp.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        resp.setContentLength(bytes.length);
        resp.setHeader("Content-Disposition", "attachment; filename=\"" + fileName.replaceAll("[^A-Za-z0-9_.-]", "_") + "\"");
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.getOutputStream().write(bytes);
        resp.getOutputStream().flush();
    }
}
