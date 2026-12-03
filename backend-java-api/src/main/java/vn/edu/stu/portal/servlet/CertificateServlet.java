package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.CertificateService;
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
 * Module 7 Part B Servlet: Student International Certificate Submission, CV.PĐT Verification,
 * and Internal Certificate 2-Tier Issuance via API-077 (UC-40 | API-096..098):
 * - GET  /api/v1/certificates/me             (Student own certificates + required catalog)
 * - GET  /api/v1/certificates                (Admin list / verification queue)
 * - POST /api/v1/certificates/me             (API-096: Submit international cert + Private Storage scan)
 * - POST /api/v1/certificates/{id}/verify    (API-097: CV.PĐT verify VALID / REJECT)
 * - POST /api/v1/certificates/internal-issue (API-098: Internal cert list -> 2-tier TO_TRINH TP.ĐT -> BGH)
 */
@WebServlet(
        name = "CertificateServlet",
        urlPatterns = {
                "/api/v1/certificates",
                "/api/v1/certificates/*"
        }
)
@MultipartConfig(
        fileSizeThreshold = 512 * 1024,
        maxFileSize = 6L * 1024 * 1024,
        maxRequestSize = 10L * 1024 * 1024
)
public class CertificateServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        try {
            // GET /api/v1/certificates/me
            if (segs.size() == 1 && "me".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                        "CERT_SUBMIT_SELF", "SV_PROFILE_SELF_VIEW");
                Map<String, Object> data = CertificateService.getInstance().listMyCertificates(principal);
                writeSuccess(resp, data, "Tải danh sách chứng chỉ chuẩn đầu ra cá nhân thành công.");
                return;
            }

            // GET /api/v1/certificates
            if (segs.isEmpty()) {
                AuthAndRbacFilter.requireAnyPermission(req,
                        "CERT_VERIFY_ISSUE", "GRAD_EVAL_RUN", "ACAD_EVAL_TPDT_APPROVE",
                        "ACAD_EVAL_BGH_DECIDE", "DASHBOARD_BI_VIEW", "AUDIT_VIEW");
                List<Map<String, Object>> list = CertificateService.getInstance().listCertificatesAdmin(
                        req.getParameter("maSV"),
                        req.getParameter("loaiCapPhat"),
                        req.getParameter("trangThaiCC"),
                        req.getParameter("maLoaiCC"),
                        req.getParameter("keyword")
                );
                writeSuccess(resp, list, "Tải danh sách hồ sơ chứng chỉ sinh viên thành công.");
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
            // API-096: POST /api/v1/certificates/me
            if (segs.size() == 1 && "me".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "CERT_SUBMIT_SELF");
                String maLoaiCC;
                String soHieu;
                String ngayCap;
                String ketQua;
                String fileName = null;
                byte[] fileBytes = null;

                if (isMultipart(req)) {
                    maLoaiCC = readPartText(req, "maLoaiCC");
                    soHieu = readPartText(req, "soHieuChungChi");
                    if (soHieu == null || soHieu.isBlank()) soHieu = readPartText(req, "soHieu");
                    ngayCap = readPartText(req, "ngayCap");
                    ketQua = readPartText(req, "ketQuaDiemSo");
                    if (ketQua == null || ketQua.isBlank()) ketQua = readPartText(req, "ketQua");
                    Part p = findFilePart(req, "fileScan", "file");
                    if (p != null && p.getSize() > 0) {
                        fileName = p.getSubmittedFileName();
                        try (InputStream is = p.getInputStream()) {
                            fileBytes = is.readAllBytes();
                        }
                    }
                } else {
                    Map<String, Object> body = readJsonMap(req);
                    maLoaiCC = str(body, "maLoaiCC");
                    soHieu = str(body, "soHieuChungChi", "soHieu");
                    ngayCap = str(body, "ngayCap");
                    ketQua = str(body, "ketQuaDiemSo", "ketQua");
                    fileName = str(body, "fileName", "fileScanFileName", "fileScan");
                    fileBytes = decodeBase64File(str(body, "fileScanBase64", "fileBase64"), "fileScan");
                }

                Map<String, Object> created = CertificateService.getInstance()
                        .submitMyInternationalCertificate(principal, maLoaiCC, soHieu, ngayCap, ketQua, fileName, fileBytes);
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created,
                        "Đã nộp minh chứng chứng chỉ quốc tế thành công (Trạng thái: Chờ duyệt).");
                return;
            }

            // API-097: POST /api/v1/certificates/{id}/verify
            if (segs.size() == 2 && "verify".equalsIgnoreCase(segs.get(1))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "CERT_VERIFY_ISSUE");
                int maCC = parseIntId(segs.get(0), "maCC_SV");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> updated = CertificateService.getInstance().verifyCertificate(
                        actor, maCC,
                        str(body, "decision", "action"),
                        str(body, "lyDoTuChoi", "lyDo")
                );
                writeSuccess(resp, updated, "Hậu kiểm chứng chỉ quốc tế thành công.");
                return;
            }

            // API-098: POST /api/v1/certificates/internal-issue
            if (segs.size() == 1 && "internal-issue".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "CERT_VERIFY_ISSUE");
                Map<String, Object> body = readJsonMap(req);
                List<Map<String, Object>> items;
                if (body.get("items") instanceof List<?>) {
                    items = (List<Map<String, Object>>) body.get("items");
                } else {
                    items = List.of(body);
                }
                Map<String, Object> res = CertificateService.getInstance().createInternalCertificateIssueProposal(
                        actor, items, str(body, "tieuDe"), str(body, "lyDo")
                );
                writeSuccess(resp, HttpServletResponse.SC_CREATED, res,
                        "Đã lập danh sách cấp phát chứng chỉ nội bộ và gửi Tờ trình duyệt 2 cấp (TP.ĐT -> BGH).");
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

    private static int parseIntId(String raw, String field) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tham số [" + field + "] phải là số nguyên hợp lệ.");
        }
    }
}
