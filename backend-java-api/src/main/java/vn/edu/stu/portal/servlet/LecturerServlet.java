package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.LecturerService;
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
 * Lecturer Management & Self-Profile Servlet (UC-12 | API-031..033):
 * - GET/POST/PUT /api/v1/lecturers (& PUT /api/v1/lecturers/{maGV})            (API-031)
 * - PATCH        /api/v1/lecturers/{maGV}/toggle-status (& /status)            (API-031 soft delete BR-03/22)
 * - POST         /api/v1/lecturers/import                                      (API-032 Excel <=5MB/1000 rows Upsert)
 * - GET          /api/v1/lecturers/me/profile                                  (API-033 JWT-pinned self profile)
 */
@WebServlet(
        name = "LecturerServlet",
        urlPatterns = {
                "/api/v1/lecturers",
                "/api/v1/lecturers/*"
        }
)
@MultipartConfig(
        fileSizeThreshold = 512 * 1024,
        maxFileSize = 6L * 1024 * 1024,
        maxRequestSize = 8L * 1024 * 1024
)
public class LecturerServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        try {
            // API-033: GET /api/v1/lecturers/me/profile
            if (segs.size() == 2 && "me".equalsIgnoreCase(segs.get(0)) && "profile".equalsIgnoreCase(segs.get(1))) {
                AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "GV_PROFILE_SELF_VIEW");
                Map<String, Object> profile = LecturerService.getInstance().getMyProfile(principal);
                writeSuccess(resp, profile, "Tải hồ sơ cá nhân giảng viên thành công.");
                return;
            }

            // API-031: GET /api/v1/lecturers
            if (segs.isEmpty()) {
                AuthAndRbacFilter.requireAnyPermission(req,
                        "GV_PROFILE_MANAGE", "MASTER_VIEW", "LHP_ASSIGN_GV",
                        "MASTER_CVHT_ASSIGN", "EXAM_NOMINATE_GV", "THESIS_MANAGE");
                Object data = LecturerService.getInstance().listLecturers(
                        req.getParameter("maKhoa"),
                        req.getParameter("trangThaiGV"),
                        req.getParameter("keyword"),
                        req.getParameter("page"),
                        req.getParameter("pageSize"),
                        req.getParameter("sortDir")
                );
                writeSuccess(resp, data, "Tải danh sách giảng viên thành công.");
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
    @SuppressWarnings("unchecked")
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        List<String> segs = getPathSegments(req);
        try {
            // API-031: POST /api/v1/lecturers
            if (segs.isEmpty()) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "GV_PROFILE_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> created = LecturerService.getInstance().createLecturer(actor, body);
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Thêm mới hồ sơ giảng viên thành công.");
                return;
            }

            // API-032: POST /api/v1/lecturers/import
            if (segs.size() == 1 && "import".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "GV_PROFILE_MANAGE");
                Map<String, Object> result;
                if (isMultipart(req)) {
                    Part filePart = findFilePart(req, "excelFile", "file", "xlsxFile");
                    if (filePart == null) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng đính kèm tệp Excel (.xlsx) danh sách giảng viên.");
                    }
                    byte[] bytes;
                    try (InputStream is = filePart.getInputStream()) {
                        bytes = is.readAllBytes();
                    }
                    result = LecturerService.getInstance().importLecturersExcel(actor, filePart.getSubmittedFileName(), bytes);
                } else {
                    Map<String, Object> body = readJsonMap(req);
                    result = LecturerService.getInstance().importLecturersRowsPartialCommit(
                            actor, str(body, "fileName"), (List<Map<String, Object>>) body.get("rows")
                    );
                }
                writeSuccess(resp, result, "Đồng bộ danh sách giảng viên (Upsert + Partial Commit) hoàn tất.");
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
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        // API-031: PUT /api/v1/lecturers or PUT /api/v1/lecturers/{maGV}
        if (segs.size() <= 1) {
            try {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "GV_PROFILE_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                String maGV = segs.size() == 1 ? segs.get(0) : str(body, "maGV");
                Map<String, Object> updated = LecturerService.getInstance().updateLecturer(actor, maGV, body);
                writeSuccess(resp, updated, "Cập nhật hồ sơ giảng viên thành công.");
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
    protected void doPatch(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        if (segs.size() == 2 && ("toggle-status".equalsIgnoreCase(segs.get(1)) || "status".equalsIgnoreCase(segs.get(1)))) {
            try {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "GV_PROFILE_MANAGE");
                String requestedStatus = null;
                if (req.getContentLength() > 0) {
                    Map<String, Object> body = readJsonMap(req);
                    requestedStatus = str(body, "trangThaiGV", "status");
                }
                Map<String, Object> updated = LecturerService.getInstance()
                        .toggleOrSetLecturerStatus(actor, segs.get(0), requestedStatus);
                writeSuccess(resp, updated, "Cập nhật trạng thái giảng dạy thành công.");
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
        // BR-03 & BR-22: Strictly forbid hard deletion of lecturers
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }
}
