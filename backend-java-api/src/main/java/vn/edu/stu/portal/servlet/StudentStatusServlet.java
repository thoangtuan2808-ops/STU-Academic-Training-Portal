package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.StudentService;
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
 * Student Academic Status Requests & Approval Listing Servlet (UC-11 | API-029, API-030):
 * - POST /api/v1/student-status-requests         (API-029: DOI_TRANG_THAI_SV requiring soQuyetDinh & lyDo)
 * - GET  /api/v1/student-status-requests         (convenience alias filtered to STATUS_CHANGE)
 * - GET  /api/v1/approvals?type=STATUS_CHANGE    (API-030: list approval proposals)
 * - GET  /api/v1/approvals/{maToTrinh}           (API-030: single proposal detail)
 */
@WebServlet(
        name = "StudentStatusServlet",
        urlPatterns = {
                "/api/v1/student-status-requests",
                "/api/v1/student-status-requests/*",
                "/api/v1/approvals",
                "/api/v1/approvals/*"
        }
)
@MultipartConfig(
        fileSizeThreshold = 512 * 1024,
        maxFileSize = 6L * 1024 * 1024,
        maxRequestSize = 10L * 1024 * 1024
)
public class StudentStatusServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String servletPath = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            AuthAndRbacFilter.requireAnyPermission(req,
                    "SV_STATUS_REQUEST", "SV_STATUS_APPROVE",
                    "LHP_CANCEL_REQUEST", "LHP_CANCEL_APPROVE",
                    "GRADE_UNLOCK_REQUEST", "GRADE_UNLOCK_APPROVE",
                    "ACAD_EVAL_TPDT_APPROVE", "ACAD_EVAL_BGH_DECIDE", "AUDIT_VIEW");

            if ("/api/v1/student-status-requests".equals(servletPath) && segs.isEmpty()) {
                Object data = StudentService.getInstance().listApprovals(
                        "STATUS_CHANGE",
                        req.getParameter("stage") != null ? req.getParameter("stage") : req.getParameter("trangThai"),
                        req.getParameter("keyword"),
                        req.getParameter("page"),
                        req.getParameter("pageSize"),
                        req.getParameter("sortDir")
                );
                writeSuccess(resp, data, "Tải danh sách tờ trình sửa trạng thái học vụ thành công.");
                return;
            }

            if ("/api/v1/approvals".equals(servletPath) && segs.isEmpty()) {
                String type = req.getParameter("type");
                String stage = req.getParameter("stage") != null ? req.getParameter("stage") : req.getParameter("trangThai");
                Object data = StudentService.getInstance().listApprovals(
                        type, stage, req.getParameter("keyword"),
                        req.getParameter("page"), req.getParameter("pageSize"), req.getParameter("sortDir")
                );
                writeSuccess(resp, data, "Tải danh sách tờ trình phê duyệt thành công.");
                return;
            }

            if ("/api/v1/approvals".equals(servletPath) && segs.size() == 1) {
                int id = parseId(segs.get(0));
                Map<String, Object> detail = StudentService.getInstance().getApprovalById(id);
                writeSuccess(resp, detail, "Tải chi tiết tờ trình phê duyệt thành công.");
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
        String servletPath = req.getServletPath();
        List<String> segs = getPathSegments(req);

        // API-029: POST /api/v1/student-status-requests
        if ("/api/v1/student-status-requests".equals(servletPath) && segs.isEmpty()) {
            try {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "SV_STATUS_REQUEST");

                String maSV;
                String trangThaiMoi;
                String soQuyetDinh;
                String lyDo;
                String evidenceName = null;
                byte[] evidenceBytes = null;
                String fallbackFileRef = null;

                if (isMultipart(req)) {
                    maSV = readPartText(req, "maSV");
                    trangThaiMoi = readPartText(req, "trangThaiMoi");
                    if (trangThaiMoi == null || trangThaiMoi.isBlank()) {
                        trangThaiMoi = readPartText(req, "newStatus");
                    }
                    soQuyetDinh = readPartText(req, "soQuyetDinh");
                    lyDo = readPartText(req, "lyDo");
                    Part filePart = findFilePart(req, "fileMinhChung", "minhChungFile", "file");
                    if (filePart != null && filePart.getSize() > 0) {
                        evidenceName = filePart.getSubmittedFileName();
                        try (InputStream is = filePart.getInputStream()) {
                            evidenceBytes = is.readAllBytes();
                        }
                    }
                } else {
                    Map<String, Object> body = readJsonMap(req);
                    maSV = str(body, "maSV");
                    trangThaiMoi = str(body, "trangThaiMoi", "newStatus");
                    soQuyetDinh = str(body, "soQuyetDinh");
                    lyDo = str(body, "lyDo");
                    String b64 = str(body, "fileBase64", "minhChungBase64");
                    if (b64 != null) {
                        evidenceName = str(body, "fileName", "minhChungFile", "fileMinhChung");
                        evidenceBytes = decodeBase64File(b64, "fileMinhChung");
                    } else {
                        fallbackFileRef = str(body, "minhChungFile", "fileMinhChung");
                    }
                }

                Map<String, Object> created = StudentService.getInstance().createStudentStatusRequest(
                        actor, maSV, trangThaiMoi, soQuyetDinh, lyDo, evidenceName, evidenceBytes, fallbackFileRef
                );
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created,
                        "Đã lập tờ trình đề nghị đổi trạng thái học vụ sinh viên (Chờ Trưởng P.ĐT duyệt).");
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

    private static int parseId(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã tờ trình không hợp lệ.");
        }
    }
}
