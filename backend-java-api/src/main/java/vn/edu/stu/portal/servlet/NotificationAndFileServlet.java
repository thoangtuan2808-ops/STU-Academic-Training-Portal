package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.NotificationAndFileService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * 2-Level PDF Notifications & Private File Download Servlet (UC-05 | API-014 through API-017):
 * - GET   /api/v1/notifications                 (API-014)
 * - POST  /api/v1/notifications                 (API-015 create, multipart/form-data or JSON+pdfBase64)
 * - PUT   /api/v1/notifications/{id}            (API-015 update)
 * - PATCH /api/v1/notifications/{id}/visibility (API-016 soft hide/show)
 * - GET   /api/v1/files/{guid}                  (API-017 authorized Private Storage streaming)
 */
@WebServlet(
        name = "NotificationAndFileServlet",
        urlPatterns = {
                "/api/v1/notifications",
                "/api/v1/notifications/*",
                "/api/v1/files/*"
        }
)
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 12L * 1024 * 1024,
        maxRequestSize = 15L * 1024 * 1024
)
public class NotificationAndFileServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String servletPath = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            // API-017: GET /api/v1/files/{guid}
            if ("/api/v1/files".equals(servletPath)) {
                if (segs.size() != 1) {
                    throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
                }
                AuthPrincipal principal = AuthAndRbacFilter.getPrincipal(req);
                NotificationAndFileService.AuthorizedFileDownload download =
                        NotificationAndFileService.getInstance().authorizeAndLocateFile(principal, segs.get(0));

                resp.setStatus(HttpServletResponse.SC_OK);
                resp.setContentType(download.getContentType());
                resp.setContentLengthLong(Files.size(download.getFilePath()));
                resp.setHeader("X-Content-Type-Options", "nosniff");
                resp.setHeader("Cache-Control", "private, no-store");

                String dispositionType = download.isInline() ? "inline" : "attachment";
                String encodedName = URLEncoder.encode(download.getDisplayName(), StandardCharsets.UTF_8)
                        .replace("+", "%20");
                resp.setHeader("Content-Disposition",
                        dispositionType + "; filename=\"" + asciiSafe(download.getDisplayName())
                                + "\"; filename*=UTF-8''" + encodedName);

                Files.copy(download.getFilePath(), resp.getOutputStream());
                resp.getOutputStream().flush();
                return;
            }

            // API-014: GET /api/v1/notifications
            if ("/api/v1/notifications".equals(servletPath) && segs.isEmpty()) {
                AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "NOTI_VIEW");
                boolean includeHidden = "true".equalsIgnoreCase(req.getParameter("includeHidden"))
                        || "1".equals(req.getParameter("includeHidden"));
                List<Map<String, Object>> list = NotificationAndFileService.getInstance().listNotifications(
                        principal,
                        req.getParameter("capThongBao"),
                        req.getParameter("maKhoa"),
                        req.getParameter("keyword"),
                        includeHidden
                );
                writeSuccess(resp, list, "Tải danh sách thông báo PDF thành công.");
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

        // API-015: POST /api/v1/notifications
        if ("/api/v1/notifications".equals(servletPath) && segs.isEmpty()) {
            try {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                        "NOTI_SCHOOL_MANAGE", "NOTI_FACULTY_MANAGE");

                String tieuDe;
                String tomTat;
                boolean coGhimTin;
                String clientCap;
                String clientMaKhoa;
                String fileName;
                byte[] pdfBytes;

                if (isMultipart(req)) {
                    tieuDe = readPartText(req, "tieuDe");
                    tomTat = readPartText(req, "tomTat");
                    if (tomTat == null) tomTat = readPartText(req, "summary");
                    String ghimStr = readPartText(req, "coGhimTin");
                    coGhimTin = "true".equalsIgnoreCase(ghimStr) || "1".equals(ghimStr);
                    clientCap = readPartText(req, "capThongBao");
                    clientMaKhoa = readPartText(req, "maKhoa");

                    Part pdfPart = findFilePart(req, "pdfFile", "file");
                    if (pdfPart == null) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng đính kèm tệp thông báo định dạng .pdf (<= 10MB).");
                    }
                    fileName = pdfPart.getSubmittedFileName();
                    try (InputStream is = pdfPart.getInputStream()) {
                        pdfBytes = is.readAllBytes();
                    }
                } else {
                    Map<String, Object> body = readJsonMap(req);
                    tieuDe = str(body, "tieuDe");
                    tomTat = str(body, "tomTat", "summary");
                    coGhimTin = boolVal(body, false, "coGhimTin");
                    clientCap = str(body, "capThongBao");
                    clientMaKhoa = str(body, "maKhoa");
                    fileName = str(body, "fileName", "tenFileGoc");
                    String base64 = str(body, "pdfBase64", "fileContentBase64");
                    if (base64 == null || base64.isBlank()) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001,
                                "Vui lòng gửi tệp PDF qua multipart/form-data (pdfFile) hoặc trường pdfBase64.");
                    }
                    try {
                        pdfBytes = Base64.getDecoder().decode(base64);
                    } catch (IllegalArgumentException ex) {
                        throw AppException.of(ErrorCodes.ERR_FILE_001, "Dữ liệu Base64 của tệp PDF không hợp lệ.");
                    }
                }

                Map<String, Object> created = NotificationAndFileService.getInstance().createNotification(
                        principal, tieuDe, tomTat, coGhimTin, clientCap, clientMaKhoa, fileName, pdfBytes
                );
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Đăng thông báo PDF thành công.");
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
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        String servletPath = req.getServletPath();
        List<String> segs = getPathSegments(req);

        // API-015: PUT /api/v1/notifications/{id}
        if ("/api/v1/notifications".equals(servletPath) && segs.size() == 1) {
            try {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                        "NOTI_SCHOOL_MANAGE", "NOTI_FACULTY_MANAGE");
                int maThongBao = parseIntId(segs.get(0));

                String tieuDe;
                String tomTat;
                Boolean coGhimTin = null;
                String newFileName = null;
                byte[] newPdfBytes = null;

                if (isMultipart(req)) {
                    tieuDe = readPartText(req, "tieuDe");
                    tomTat = readPartText(req, "tomTat");
                    if (tomTat == null) tomTat = readPartText(req, "summary");
                    String ghimStr = readPartText(req, "coGhimTin");
                    if (ghimStr != null && !ghimStr.isBlank()) {
                        coGhimTin = "true".equalsIgnoreCase(ghimStr) || "1".equals(ghimStr);
                    }
                    Part pdfPart = findFilePart(req, "pdfFile", "file");
                    if (pdfPart != null && pdfPart.getSize() > 0) {
                        newFileName = pdfPart.getSubmittedFileName();
                        try (InputStream is = pdfPart.getInputStream()) {
                            newPdfBytes = is.readAllBytes();
                        }
                    }
                } else {
                    Map<String, Object> body = readJsonMap(req);
                    tieuDe = str(body, "tieuDe");
                    tomTat = str(body, "tomTat", "summary");
                    if (body.containsKey("coGhimTin") && body.get("coGhimTin") != null) {
                        coGhimTin = boolVal(body, false, "coGhimTin");
                    }
                    String base64 = str(body, "pdfBase64", "fileContentBase64");
                    if (base64 != null && !base64.isBlank()) {
                        newFileName = str(body, "fileName", "tenFileGoc");
                        try {
                            newPdfBytes = Base64.getDecoder().decode(base64);
                        } catch (IllegalArgumentException ex) {
                            throw AppException.of(ErrorCodes.ERR_FILE_001, "Dữ liệu Base64 của tệp PDF không hợp lệ.");
                        }
                    }
                }

                Map<String, Object> updated = NotificationAndFileService.getInstance().updateNotification(
                        principal, maThongBao, tieuDe, tomTat, coGhimTin, newFileName, newPdfBytes
                );
                writeSuccess(resp, updated, "Cập nhật thông báo PDF thành công.");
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
        String servletPath = req.getServletPath();
        List<String> segs = getPathSegments(req);

        // API-016: PATCH /api/v1/notifications/{id}/visibility
        if ("/api/v1/notifications".equals(servletPath) && segs.size() == 2
                && "visibility".equalsIgnoreCase(segs.get(1))) {
            try {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                        "NOTI_SCHOOL_MANAGE", "NOTI_FACULTY_MANAGE");
                int maThongBao = parseIntId(segs.get(0));
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> updated = NotificationAndFileService.getInstance()
                        .toggleOrSetVisibility(principal, maThongBao, str(body, "trangThai"));
                writeSuccess(resp, updated, "Cập nhật trạng thái hiển thị thông báo thành công.");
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
        // BR-22: Strictly forbid physical DELETE of notifications or files
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }

    private static int parseIntId(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã thông báo không hợp lệ.");
        }
    }

    private static String asciiSafe(String s) {
        if (s == null || s.isBlank()) return "document.pdf";
        return s.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
