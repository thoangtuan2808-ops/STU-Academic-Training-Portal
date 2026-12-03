package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.AttendanceAndMidtermService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Module 6 Part A Servlet: Session Attendance (BR-12) & Midterm/Process Grades (UC-31, UC-32 | API-073..076):
 * - GET          /api/v1/lecturer/classes                         (Portal 1 lecturer teaching classes & rosters)
 * - GET/POST     /api/v1/course-sections/{maLHP}/attendance       (API-073, forwarded from PlanningServlet)
 * - POST         /api/v1/course-sections/{maLHP}/attendance/lock  (API-074, forwarded from PlanningServlet)
 * - GET/PUT      /api/v1/course-sections/{maLHP}/grades/midterm   (API-075, forwarded from PlanningServlet)
 * - POST         /api/v1/course-sections/{maLHP}/grades/midterm/lock (API-076, forwarded from PlanningServlet)
 */
@WebServlet(
        name = "AttendanceAndMidtermServlet",
        urlPatterns = {
                "/api/v1/lecturer/classes",
                "/api/v1/attendance",
                "/api/v1/attendance/*"
        }
)
public class AttendanceAndMidtermServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            // Portal 1 convenience endpoint: GET /api/v1/lecturer/classes
            if ("/api/v1/lecturer/classes".equals(sp)) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                        "ATTENDANCE_MANAGE", "GRADE_QTGK_MANAGE", "GV_PROFILE_SELF_VIEW");
                List<Map<String, Object>> classes = AttendanceAndMidtermService.getInstance()
                        .listMyTeachingClasses(principal, req.getParameter("maHocKy"));
                writeSuccess(resp, classes, "Tải danh sách lớp giảng dạy của giảng viên thành công.");
                return;
            }

            if ("/api/v1/course-sections".equals(sp)) {
                // API-073: GET /api/v1/course-sections/{maLHP}/attendance
                if (segs.size() == 2 && "attendance".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "ATTENDANCE_MANAGE");
                    String buoiStr = req.getParameter("buoiSo");
                    Integer buoiSo = (buoiStr == null || buoiStr.isBlank()) ? null : Integer.parseInt(buoiStr.trim());
                    Map<String, Object> data = AttendanceAndMidtermService.getInstance()
                            .getAttendance(principal, segs.get(0), buoiSo);
                    writeSuccess(resp, data, "Tải bảng điểm danh chuyên cần lớp học phần thành công.");
                    return;
                }

                // API-075: GET /api/v1/course-sections/{maLHP}/grades/midterm
                if (segs.size() == 3 && "grades".equalsIgnoreCase(segs.get(1)) && "midterm".equalsIgnoreCase(segs.get(2))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "GRADE_QTGK_MANAGE");
                    Map<String, Object> data = AttendanceAndMidtermService.getInstance()
                            .getMidtermGrades(principal, segs.get(0));
                    writeSuccess(resp, data, "Tải bảng điểm quá trình & giữa kỳ lớp học phần thành công.");
                    return;
                }
            }
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tham số buoiSo không hợp lệ.");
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
            if ("/api/v1/course-sections".equals(sp)) {
                // API-073: POST /api/v1/course-sections/{maLHP}/attendance
                if (segs.size() == 2 && "attendance".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "ATTENDANCE_MANAGE");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> saved = AttendanceAndMidtermService.getInstance()
                            .saveAttendance(principal, segs.get(0), body);
                    writeSuccess(resp, saved, "Đã lưu điểm danh buổi học thành công (quy đổi 02 đi trễ = 01 vắng KP).");
                    return;
                }

                // API-074: POST /api/v1/course-sections/{maLHP}/attendance/lock
                if (segs.size() == 3 && "attendance".equalsIgnoreCase(segs.get(1)) && "lock".equalsIgnoreCase(segs.get(2))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "ATTENDANCE_MANAGE");
                    Map<String, Object> locked = AttendanceAndMidtermService.getInstance()
                            .lockFinalAttendance(principal, segs.get(0));
                    writeSuccess(resp, locked,
                            "Đã khóa điểm danh buổi cuối. Trạng thái lớp học phần đã chuyển sang 'Chờ điểm thi'.");
                    return;
                }

                // API-076: POST /api/v1/course-sections/{maLHP}/grades/midterm/lock
                if (segs.size() == 4 && "grades".equalsIgnoreCase(segs.get(1))
                        && "midterm".equalsIgnoreCase(segs.get(2)) && "lock".equalsIgnoreCase(segs.get(3))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "GRADE_QTGK_MANAGE");
                    Map<String, Object> locked = AttendanceAndMidtermService.getInstance()
                            .lockMidtermGrades(principal, segs.get(0));
                    writeSuccess(resp, locked,
                            "Đã khóa Điểm quá trình & Giữa kỳ. Điểm đã công bố ngay trên cổng Sinh viên.");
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
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            // API-075: PUT /api/v1/course-sections/{maLHP}/grades/midterm
            if ("/api/v1/course-sections".equals(sp) && segs.size() == 3
                    && "grades".equalsIgnoreCase(segs.get(1)) && "midterm".equalsIgnoreCase(segs.get(2))) {
                AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "GRADE_QTGK_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> saved = AttendanceAndMidtermService.getInstance()
                        .saveMidtermGrades(principal, segs.get(0), body);
                writeSuccess(resp, saved, "Đã lưu tạm điểm quá trình & giữa kỳ thành công.");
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
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) {
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }
}
