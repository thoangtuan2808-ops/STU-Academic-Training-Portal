package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.MasterDataService;
import vn.edu.stu.portal.service.PlanningService;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Student Profiles & Self-Service Servlet (UC-08, UC-09, UC-17 | API-023..026, API-044):
 * - GET/POST/PUT /api/v1/students (& /api/v1/students/{maSV})       (API-023: VAL-04, VAL-17 on INSERT only, exempt on UPDATE)
 * - POST         /api/v1/students/import                            (API-024: Excel <=10MB/5000 rows Partial Commit)
 * - GET          /api/v1/students/import-template                   (API-025: downloadable .xlsx template)
 * - GET          /api/v1/students/me/profile                        (API-026: JWT-pinned read-only + dynamic doTuoi)
 * - GET          /api/v1/students/me/curriculum                     (API-044: delegated to MasterDataService)
 * - GET          /api/v1/students/me/timetable                      (Portal 1 alias -> delegated to PlanningService)
 */
@WebServlet(
        name = "StudentServlet",
        urlPatterns = {
                "/api/v1/students",
                "/api/v1/students/*"
        }
)
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 12L * 1024 * 1024,
        maxRequestSize = 15L * 1024 * 1024
)
public class StudentServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        try {
            // API-026: GET /api/v1/students/me/profile
            if (segs.size() == 2 && "me".equalsIgnoreCase(segs.get(0)) && "profile".equalsIgnoreCase(segs.get(1))) {
                AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "SV_PROFILE_SELF_VIEW");
                Map<String, Object> profile = StudentService.getInstance().getMyProfile(principal);
                writeSuccess(resp, profile, "Tải hồ sơ cá nhân sinh viên thành công.");
                return;
            }

            // API-044: GET /api/v1/students/me/curriculum (delegated cleanly to MasterDataService)
            if (segs.size() == 2 && "me".equalsIgnoreCase(segs.get(0)) && "curriculum".equalsIgnoreCase(segs.get(1))) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req, "SV_PROFILE_SELF_VIEW", "MASTER_VIEW");
                Map<String, Object> curriculum = MasterDataService.getInstance().getMyCurriculum(principal);
                writeSuccess(resp, curriculum, "Tải Chương trình khung cá nhân thành công.");
                return;
            }

            // Portal 1 compatibility alias for API-050: GET /api/v1/students/me/timetable
            if (segs.size() == 2 && "me".equalsIgnoreCase(segs.get(0)) && "timetable".equalsIgnoreCase(segs.get(1))) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req, "SV_PROFILE_SELF_VIEW", "DKHP_REGISTER_SELF");
                Map<String, Object> tkb = PlanningService.getInstance().getMyTimetable(principal, req.getParameter("maHocKy"));
                writeSuccess(resp, tkb, "Tải thời khóa biểu tuần sinh viên thành công.");
                return;
            }

            // API-025: GET /api/v1/students/import-template
            if (segs.size() == 1 && "import-template".equalsIgnoreCase(segs.get(0))) {
                AuthAndRbacFilter.requirePermission(req, "SV_PROFILE_MANAGE");
                byte[] xlsx = StudentService.getInstance().buildStudentImportTemplateXlsx();
                resp.setStatus(HttpServletResponse.SC_OK);
                resp.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                resp.setContentLength(xlsx.length);
                resp.setHeader("Content-Disposition", "attachment; filename=\"MauImport_TanSinhVien_STU.xlsx\"");
                resp.setHeader("X-Content-Type-Options", "nosniff");
                resp.getOutputStream().write(xlsx);
                resp.getOutputStream().flush();
                return;
            }

            // API-023: GET /api/v1/students
            if (segs.isEmpty()) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req, "SV_PROFILE_VIEW", "SV_PROFILE_MANAGE");
                String trangThai = req.getParameter("trangThaiHocVu") != null
                        ? req.getParameter("trangThaiHocVu") : req.getParameter("trangThai");
                Object data = StudentService.getInstance().listStudents(
                        principal,
                        req.getParameter("keyword"),
                        trangThai,
                        req.getParameter("maLopHC"),
                        req.getParameter("maKhoa"),
                        req.getParameter("page"),
                        req.getParameter("pageSize"),
                        req.getParameter("sortDir")
                );
                writeSuccess(resp, data, "Tải danh sách hồ sơ sinh viên thành công.");
                return;
            }

            // API-023: GET /api/v1/students/{maSV}
            if (segs.size() == 1) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req, "SV_PROFILE_VIEW", "SV_PROFILE_MANAGE");
                Map<String, Object> sv = StudentService.getInstance().getStudentDetail(principal, segs.get(0));
                writeSuccess(resp, sv, "Tải chi tiết hồ sơ sinh viên thành công.");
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
            AuthPrincipal actor = enforceManagePermissionBlockingSelfEdit(req);

            // API-024: POST /api/v1/students/import
            if (segs.size() == 1 && "import".equalsIgnoreCase(segs.get(0))) {
                Map<String, Object> result;
                if (isMultipart(req)) {
                    Part filePart = findFilePart(req, "excelFile", "file", "xlsxFile");
                    if (filePart == null) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng đính kèm tệp Excel (.xlsx) danh sách tân sinh viên.");
                    }
                    byte[] bytes;
                    try (InputStream is = filePart.getInputStream()) {
                        bytes = is.readAllBytes();
                    }
                    result = StudentService.getInstance().importStudentsExcel(actor, filePart.getSubmittedFileName(), bytes);
                } else {
                    Map<String, Object> body = readJsonMap(req);
                    result = StudentService.getInstance().importStudentsRowsPartialCommit(
                            actor, str(body, "fileName"), (List<Map<String, Object>>) body.get("rows")
                    );
                }
                writeSuccess(resp, result, "Import Excel hồ sơ tân sinh viên hoàn tất (Partial Commit).");
                return;
            }

            // API-023: POST /api/v1/students
            if (segs.isEmpty()) {
                StudentPayload payload = parseStudentPayload(req);
                Map<String, Object> created = StudentService.getInstance()
                        .createStudent(actor, payload.fields, payload.avatarName, payload.avatarBytes);
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Thêm mới hồ sơ gốc sinh viên thành công.");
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
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        List<String> segs = getPathSegments(req);
        try {
            AuthPrincipal actor = enforceManagePermissionBlockingSelfEdit(req);

            // API-023: PUT /api/v1/students or PUT /api/v1/students/{maSV}
            if (segs.size() <= 1) {
                StudentPayload payload = parseStudentPayload(req);
                String maSV = segs.size() == 1 ? segs.get(0) : str(payload.fields, "maSV");
                Map<String, Object> updated = StudentService.getInstance()
                        .updateStudent(actor, maSV, payload.fields, payload.avatarName, payload.avatarBytes);
                writeSuccess(resp, updated, "Cập nhật hồ sơ gốc sinh viên thành công.");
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
        // BR-22: Strictly forbid hard deletion of student profiles
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }

    /**
     * AC-02 / UC-09: If a student attempts POST/PUT on /api/v1/students, strictly return 403 ERR-RBAC-003.
     * Any other role without SV_PROFILE_MANAGE gets 403 ERR-RBAC-001.
     */
    private static AuthPrincipal enforceManagePermissionBlockingSelfEdit(HttpServletRequest req) {
        AuthPrincipal principal = AuthAndRbacFilter.getPrincipal(req);
        if (principal.hasPermission("SV_PROFILE_MANAGE")) {
            return principal;
        }
        if (principal.hasRole("ROLE_SINHVIEN")) {
            throw AppException.of(ErrorCodes.ERR_RBAC_003,
                    "Sinh viên không được phép tự chỉnh sửa hồ sơ cá nhân (chế độ chỉ đọc 100%).");
        }
        throw AppException.of(ErrorCodes.ERR_RBAC_001,
                "Bạn không có quyền [SV_PROFILE_MANAGE] để quản lý hồ sơ gốc sinh viên.");
    }

    private static final class StudentPayload {
        final Map<String, Object> fields;
        final String avatarName;
        final byte[] avatarBytes;

        StudentPayload(Map<String, Object> fields, String avatarName, byte[] avatarBytes) {
            this.fields = fields;
            this.avatarName = avatarName;
            this.avatarBytes = avatarBytes;
        }
    }

    private StudentPayload parseStudentPayload(HttpServletRequest req) throws IOException, ServletException {
        if (!isMultipart(req)) {
            Map<String, Object> body = readJsonMap(req);
            String avatarB64 = str(body, "anhTheBase64", "avatarBase64");
            byte[] avatarBytes = decodeBase64File(avatarB64, "anhThe");
            String avatarName = str(body, "anhTheFileName", "avatarFileName");
            return new StudentPayload(body, avatarName, avatarBytes);
        }

        Map<String, Object> map = new LinkedHashMap<>();
        String[] keys = {
                "maSV", "hoTen", "ngaySinh", "gioiTinh", "soCCCD", "emailTruong", "email",
                "maLopHC", "maCTK", "dienThoai", "soDienThoai", "noiSinh", "danToc",
                "tonGiao", "quocTich", "diaChiThuongTru", "diaChiTamTru", "trangThaiHocVu"
        };
        for (String k : keys) {
            String v = readPartText(req, k);
            if (v != null) {
                map.put(k, v);
            }
        }
        Part avatarPart = findFilePart(req, "anhThe", "avatar", "file");
        String avatarName = null;
        byte[] avatarBytes = null;
        if (avatarPart != null && avatarPart.getSize() > 0) {
            avatarName = avatarPart.getSubmittedFileName();
            try (InputStream is = avatarPart.getInputStream()) {
                avatarBytes = is.readAllBytes();
            }
        }
        return new StudentPayload(map, avatarName, avatarBytes);
    }
}
