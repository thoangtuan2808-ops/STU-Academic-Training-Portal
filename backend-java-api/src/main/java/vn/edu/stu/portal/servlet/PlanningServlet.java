package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.PlanningService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Course Section Planning, Weekly Timetable, Makeup Classes & Cancel Requests Servlet
 * (UC-19..UC-21, UC-24 | API-047..052, API-058..059):
 * - GET          /api/v1/planning                                 (Portal 2 Planning overview)
 * - GET/POST/PUT /api/v1/course-sections[/{maLHP}]                (API-047)
 * - PATCH        /api/v1/course-sections/{maLHP}/capacity         (API-047 adjustment capacity/open)
 * - POST         /api/v1/course-sections/check-conflict           (API-048 BR-07 3D conflict check)
 * - PUT          /api/v1/course-sections/{maLHP}/assign-lecturer  (API-049 GVK assign lecturer)
 * - GET          /api/v1/course-sections/under-enrolled           (API-058 under-enrolled filter)
 * - POST         /api/v1/course-sections/cancel-requests          (API-059 cancel/special-open proposal)
 * - GET          /api/v1/timetables/me                            (API-050 merged SV/GV weekly timetable)
 * - GET/POST     /api/v1/makeup-classes                           (API-051 lecturer makeup request)
 * - POST         /api/v1/makeup-classes/{id}/decide               (API-052 P.ĐT approve/reject makeup)
 * (Note: API-053 & API-054 on /api/v1/semesters/{maHK}/* are delegated from MasterDataServlet to PlanningService.)
 */
@WebServlet(
        name = "PlanningServlet",
        urlPatterns = {
                "/api/v1/planning",
                "/api/v1/course-sections",
                "/api/v1/course-sections/*",
                "/api/v1/timetables/me",
                "/api/v1/makeup-classes",
                "/api/v1/makeup-classes/*"
        }
)
@MultipartConfig(
        fileSizeThreshold = 512 * 1024,
        maxFileSize = 6L * 1024 * 1024,
        maxRequestSize = 10L * 1024 * 1024
)
public class PlanningServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        if (isAttendanceOrMidtermRoute(sp, segs)) {
            req.getServletContext().getNamedDispatcher("AttendanceAndMidtermServlet").forward(req, resp);
            return;
        }

        try {
            if ("/api/v1/planning".equals(sp)) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                        "LHP_OPEN_SCHEDULE", "LHP_ASSIGN_GV", "DAYBU_APPROVE",
                        "DKHP_PERIOD_CONFIG", "LHP_CANCEL_REQUEST", "LHP_CANCEL_APPROVE");
                Map<String, Object> vm = PlanningService.getInstance()
                        .getPlanningOverview(principal, req.getParameter("maKhoa"));
                writeSuccess(resp, vm, "Tải dữ liệu kế hoạch đào tạo & mở lớp học phần thành công.");
                return;
            }

            // API-050: GET /api/v1/timetables/me
            if ("/api/v1/timetables/me".equals(sp)) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                        "SV_PROFILE_SELF_VIEW", "DKHP_REGISTER_SELF", "GV_PROFILE_SELF_VIEW", "DAYBU_REQUEST");
                Map<String, Object> tkb = PlanningService.getInstance()
                        .getMyTimetable(principal, req.getParameter("maHocKy"));
                writeSuccess(resp, tkb, "Tải thời khóa biểu tuần thành công.");
                return;
            }

            if ("/api/v1/course-sections".equals(sp)) {
                // API-058: GET /api/v1/course-sections/under-enrolled
                if (segs.size() == 1 && "under-enrolled".equalsIgnoreCase(segs.get(0))) {
                    AuthAndRbacFilter.requireAnyPermission(req,
                            "LHP_CANCEL_REQUEST", "LHP_CANCEL_APPROVE", "LHP_OPEN_SCHEDULE");
                    boolean includePostLock = "true".equalsIgnoreCase(req.getParameter("includePostLock"))
                            || "1".equals(req.getParameter("includePostLock"));
                    List<Map<String, Object>> list = PlanningService.getInstance()
                            .listUnderEnrolledSections(req.getParameter("maHocKy"), includePostLock);
                    writeSuccess(resp, list, "Tải danh sách lớp học phần thiếu sĩ số thành công.");
                    return;
                }

                // API-047: GET /api/v1/course-sections
                if (segs.isEmpty()) {
                    AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                            "LHP_OPEN_SCHEDULE", "LHP_ASSIGN_GV", "MASTER_VIEW",
                            "LHP_CANCEL_REQUEST", "LHP_CANCEL_APPROVE", "EXAM_NOMINATE_GV", "EXAM_ROOM_PHACH_MANAGE");
                    List<Map<String, Object>> list = PlanningService.getInstance().listCourseSections(
                            principal, req.getParameter("maHocKy"), req.getParameter("maKhoa"),
                            req.getParameter("maMonHoc"), req.getParameter("trangThaiLHP"), req.getParameter("maGV")
                    );
                    writeSuccess(resp, list, "Tải danh sách lớp học phần thành công.");
                    return;
                }
            }

            if ("/api/v1/makeup-classes".equals(sp) && segs.isEmpty()) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req, "DAYBU_APPROVE", "DAYBU_REQUEST");
                List<Map<String, Object>> list = PlanningService.getInstance()
                        .listMakeupRequests(principal, req.getParameter("maHocKy"), req.getParameter("trangThai"));
                writeSuccess(resp, list, "Tải danh sách phiếu báo nghỉ – dạy bù thành công.");
                return;
            }
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        if (isAttendanceOrMidtermRoute(sp, segs)) {
            req.getServletContext().getNamedDispatcher("AttendanceAndMidtermServlet").forward(req, resp);
            return;
        }

        try {
            if ("/api/v1/course-sections".equals(sp)) {
                // API-048: POST /api/v1/course-sections/check-conflict
                if (segs.size() == 1 && "check-conflict".equalsIgnoreCase(segs.get(0))) {
                    AuthAndRbacFilter.requireAnyPermission(req,
                            "LHP_OPEN_SCHEDULE", "LHP_ASSIGN_GV", "DAYBU_REQUEST", "DAYBU_APPROVE");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> result = PlanningService.getInstance().checkSectionConflict(body);
                    writeSuccess(resp, result, "Không có xung đột lịch phòng học hoặc giảng viên (BR-07).");
                    return;
                }

                // API-059: POST /api/v1/course-sections/cancel-requests
                if (segs.size() == 1 && "cancel-requests".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "LHP_CANCEL_REQUEST");
                    List<String> maLHPList;
                    String loaiDeXuat;
                    String lyDo;
                    String evidenceName = null;
                    byte[] evidenceBytes = null;
                    String fallbackFile = null;

                    if (isMultipart(req)) {
                        String codesRaw = readPartText(req, "maLHPList");
                        maLHPList = codesRaw == null ? List.of() : Arrays.asList(codesRaw.split(","));
                        loaiDeXuat = readPartText(req, "loaiDeXuat");
                        lyDo = readPartText(req, "lyDo");
                        Part p = findFilePart(req, "fileMinhChung", "file");
                        if (p != null && p.getSize() > 0) {
                            evidenceName = p.getSubmittedFileName();
                            try (InputStream is = p.getInputStream()) {
                                evidenceBytes = is.readAllBytes();
                            }
                        }
                    } else {
                        Map<String, Object> body = readJsonMap(req);
                        maLHPList = stringList(body, "maLHPList", "maLHPs");
                        loaiDeXuat = str(body, "loaiDeXuat");
                        lyDo = str(body, "lyDo");
                        String b64 = str(body, "fileBase64", "minhChungBase64");
                        if (b64 != null) {
                            evidenceName = str(body, "fileName", "fileMinhChung");
                            evidenceBytes = decodeBase64File(b64, "fileMinhChung");
                        } else {
                            fallbackFile = str(body, "fileMinhChung");
                        }
                    }

                    Map<String, Object> created = PlanningService.getInstance().createCancelSectionsRequest(
                            actor, maLHPList, loaiDeXuat, lyDo, evidenceName, evidenceBytes, fallbackFile
                    );
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, created,
                            "Đã lập tờ trình xử lý lớp học phần (Chờ Trưởng P.ĐT phê duyệt bất kiêm nhiệm).");
                    return;
                }

                // API-047: POST /api/v1/course-sections
                if (segs.isEmpty()) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "LHP_OPEN_SCHEDULE");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> created = PlanningService.getInstance().createCourseSection(actor, body);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Mở lớp học phần dự kiến thành công.");
                    return;
                }
            }

            if ("/api/v1/makeup-classes".equals(sp)) {
                // API-051: POST /api/v1/makeup-classes
                if (segs.isEmpty()) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "DAYBU_REQUEST");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> created = PlanningService.getInstance().createMakeupRequest(actor, body);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, created,
                            "Đã lập phiếu báo nghỉ – dạy bù (Chờ Phòng Đào tạo phê duyệt).");
                    return;
                }

                // API-052: POST /api/v1/makeup-classes/{id}/decide
                if (segs.size() == 2 && "decide".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "DAYBU_APPROVE");
                    int id = parseIntId(segs.get(0));
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> decided = PlanningService.getInstance().decideMakeupRequest(
                            actor, id, str(body, "action", "decision"), str(body, "ghiChu", "ghiChuDuyet", "lyDo")
                    );
                    writeSuccess(resp, decided, "Xử lý phê duyệt phiếu báo nghỉ – dạy bù thành công.");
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

        if (isAttendanceOrMidtermRoute(sp, segs)) {
            req.getServletContext().getNamedDispatcher("AttendanceAndMidtermServlet").forward(req, resp);
            return;
        }

        try {
            if ("/api/v1/course-sections".equals(sp)) {
                // API-049: PUT /api/v1/course-sections/{maLHP}/assign-lecturer
                if (segs.size() == 2 && "assign-lecturer".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "LHP_ASSIGN_GV");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> updated = PlanningService.getInstance()
                            .assignLecturer(actor, segs.get(0), str(body, "maGV"));
                    writeSuccess(resp, updated, "Phân công giảng viên giảng dạy lớp học phần thành công.");
                    return;
                }

                // API-047: PUT /api/v1/course-sections or PUT /api/v1/course-sections/{maLHP}
                if (segs.size() <= 1) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "LHP_OPEN_SCHEDULE");
                    Map<String, Object> body = readJsonMap(req);
                    String maLHP = segs.size() == 1 ? segs.get(0) : str(body, "maLHP");
                    Map<String, Object> updated = PlanningService.getInstance().updateCourseSection(actor, maLHP, body);
                    writeSuccess(resp, updated, "Cập nhật lớp học phần thành công.");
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

        // Portal 2: PATCH /api/v1/course-sections/{maLHP}/capacity
        if ("/api/v1/course-sections".equals(sp) && segs.size() == 2 && "capacity".equalsIgnoreCase(segs.get(1))) {
            try {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "LHP_OPEN_SCHEDULE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> updated = PlanningService.getInstance().updateCourseSection(actor, segs.get(0), body);
                writeSuccess(resp, updated, "Cập nhật sĩ số tối đa / mở lớp học phần thành công.");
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
        // BR-22: Strictly forbid hard deletion of course sections or makeup classes
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }

    private static boolean isAttendanceOrMidtermRoute(String sp, List<String> segs) {
        if (!"/api/v1/course-sections".equals(sp) || segs.size() < 2) {
            return false;
        }
        if ("attendance".equalsIgnoreCase(segs.get(1))) {
            return true;
        }
        return segs.size() >= 3 && "grades".equalsIgnoreCase(segs.get(1)) && "midterm".equalsIgnoreCase(segs.get(2));
    }

    private static int parseIntId(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã phiếu dạy bù không hợp lệ.");
        }
    }
}
