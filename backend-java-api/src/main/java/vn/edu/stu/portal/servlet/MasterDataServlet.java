package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.MasterDataService;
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
import java.util.List;
import java.util.Map;

/**
 * Master Data & Curriculum Servlet (UC-13..UC-18 | API-034..046, plus delegated API-053 & API-054 on /semesters/*):
 * - GET             /api/v1/master-data                          (Portal 2 overview)
 * - GET/POST/PUT/PATCH /api/v1/faculties[/{maKhoa}[/status]]     (API-034)
 * - GET/POST/PUT/PATCH /api/v1/majors[/{maNganh}[/status]]       (API-035)
 * - GET/POST/PUT/PATCH /api/v1/admin-classes[/{maLopHC}[/status]](API-036)
 * - PUT             /api/v1/admin-classes/{maLopHC}/advisor      (API-037 Atomic CVHT transfer)
 * - GET/POST/PUT/PATCH /api/v1/rooms[/{maPhong}[/status]]        (API-038)
 * - GET/PUT         /api/v1/semesters/{maHK}/holidays            (API-039)
 * - GET/POST/PUT/PATCH /api/v1/courses[/{maMon}[/status]]        (API-040)
 * - POST            /api/v1/courses/{maMon}/syllabus             (API-041 PDF + QT+GK+CK=100)
 * - GET/POST/PUT    /api/v1/curricula[/{maCTK}[/courses]]        (API-042 BR-24 lock)
 * - POST            /api/v1/curricula/{maCTK}/clone              (API-043)
 * - GET/POST/PUT    /api/v1/semesters[/{maHK}]                   (API-045 VAL-15)
 * - PUT             /api/v1/semesters/{maHK}/registration-periods(API-053 -> PlanningService)
 * - POST            /api/v1/semesters/{maHK}/lock-registrations  (API-054 -> PlanningService)
 * - GET/POST/PUT/PATCH /api/v1/certificate-types[/{maLoaiCC}]    (API-046)
 */
@WebServlet(
        name = "MasterDataServlet",
        urlPatterns = {
                "/api/v1/master-data",
                "/api/v1/faculties",
                "/api/v1/faculties/*",
                "/api/v1/majors",
                "/api/v1/majors/*",
                "/api/v1/admin-classes",
                "/api/v1/admin-classes/*",
                "/api/v1/rooms",
                "/api/v1/rooms/*",
                "/api/v1/courses",
                "/api/v1/courses/*",
                "/api/v1/curricula",
                "/api/v1/curricula/*",
                "/api/v1/semesters",
                "/api/v1/semesters/*",
                "/api/v1/certificate-types",
                "/api/v1/certificate-types/*"
        }
)
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 12L * 1024 * 1024,
        maxRequestSize = 15L * 1024 * 1024
)
public class MasterDataServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);
        try {
            if ("/api/v1/master-data".equals(sp)) {
                AuthAndRbacFilter.requireAnyPermission(req,
                        "MASTER_VIEW", "MASTER_ORG_MANAGE", "MASTER_CVHT_ASSIGN",
                        "MASTER_ROOM_HOLIDAY_MANAGE", "MASTER_COURSE_MANAGE", "MASTER_SYLLABUS_MANAGE",
                        "MASTER_CTK_MANAGE", "MASTER_SEMESTER_CC_MANAGE", "GV_PROFILE_MANAGE");
                Map<String, Object> vm = MasterDataService.getInstance().getMasterDataOverview(req.getParameter("maKhoa"));
                writeSuccess(resp, vm, "Tải dữ liệu danh mục đào tạo nền thành công.");
                return;
            }

            if ("/api/v1/faculties".equals(sp) && segs.isEmpty()) {
                AuthAndRbacFilter.requireAnyPermission(req, "MASTER_VIEW", "MASTER_ORG_MANAGE");
                writeSuccess(resp, MasterDataService.getInstance()
                        .listFaculties(req.getParameter("trangThai"), req.getParameter("keyword")),
                        "Tải danh mục Khoa thành công.");
                return;
            }

            if ("/api/v1/majors".equals(sp) && segs.isEmpty()) {
                AuthAndRbacFilter.requireAnyPermission(req, "MASTER_VIEW", "MASTER_ORG_MANAGE");
                writeSuccess(resp, MasterDataService.getInstance()
                        .listMajors(req.getParameter("maKhoa"), req.getParameter("trangThai"), req.getParameter("keyword")),
                        "Tải danh mục Ngành đào tạo thành công.");
                return;
            }

            if ("/api/v1/admin-classes".equals(sp) && segs.isEmpty()) {
                AuthAndRbacFilter.requireAnyPermission(req, "MASTER_VIEW", "MASTER_ORG_MANAGE", "MASTER_CVHT_ASSIGN");
                writeSuccess(resp, MasterDataService.getInstance()
                        .listAdminClasses(req.getParameter("maKhoa"), req.getParameter("maNganh"),
                                req.getParameter("nienKhoa"), req.getParameter("trangThai"), req.getParameter("keyword")),
                        "Tải danh mục Lớp hành chính thành công.");
                return;
            }

            if ("/api/v1/rooms".equals(sp) && segs.isEmpty()) {
                AuthAndRbacFilter.requireAnyPermission(req, "MASTER_VIEW", "MASTER_ROOM_HOLIDAY_MANAGE",
                        "LHP_OPEN_SCHEDULE", "DAYBU_REQUEST", "DAYBU_APPROVE");
                writeSuccess(resp, MasterDataService.getInstance()
                        .listRooms(req.getParameter("loaiPhong"), req.getParameter("trangThai"), req.getParameter("keyword")),
                        "Tải danh mục Phòng học thành công.");
                return;
            }

            if ("/api/v1/courses".equals(sp) && segs.isEmpty()) {
                AuthAndRbacFilter.requireAnyPermission(req, "MASTER_VIEW", "MASTER_COURSE_MANAGE", "MASTER_SYLLABUS_MANAGE");
                writeSuccess(resp, MasterDataService.getInstance()
                        .listCourses(req.getParameter("maKhoa"), req.getParameter("trangThai"), req.getParameter("keyword")),
                        "Tải danh mục Môn học thành công.");
                return;
            }

            if ("/api/v1/curricula".equals(sp) && segs.isEmpty()) {
                AuthAndRbacFilter.requireAnyPermission(req, "MASTER_VIEW", "MASTER_CTK_MANAGE");
                writeSuccess(resp, MasterDataService.getInstance()
                        .listCurricula(req.getParameter("maNganh"), req.getParameter("nienKhoa")),
                        "Tải danh sách Chương trình khung thành công.");
                return;
            }

            if ("/api/v1/semesters".equals(sp)) {
                if (segs.isEmpty()) {
                    AuthAndRbacFilter.requireAnyPermission(req, "MASTER_VIEW", "MASTER_SEMESTER_CC_MANAGE",
                            "DKHP_PERIOD_CONFIG", "LHP_OPEN_SCHEDULE", "FIN_FEE_CONFIG");
                    writeSuccess(resp, MasterDataService.getInstance().listSemesters(),
                            "Tải danh mục Năm học – Học kỳ thành công.");
                    return;
                }
                if (segs.size() == 2 && "holidays".equalsIgnoreCase(segs.get(1))) {
                    AuthAndRbacFilter.requireAnyPermission(req, "MASTER_VIEW", "MASTER_ROOM_HOLIDAY_MANAGE");
                    writeSuccess(resp, MasterDataService.getInstance().getSemesterHolidays(segs.get(0)),
                            "Tải lịch nghỉ lễ học kỳ thành công.");
                    return;
                }
            }

            if ("/api/v1/certificate-types".equals(sp) && segs.isEmpty()) {
                AuthAndRbacFilter.requireAnyPermission(req, "MASTER_VIEW", "MASTER_SEMESTER_CC_MANAGE",
                        "CERT_VERIFY_ISSUE", "CERT_SUBMIT_SELF");
                writeSuccess(resp, MasterDataService.getInstance()
                        .listCertificateTypes(req.getParameter("maNganh"), req.getParameter("nienKhoa"),
                                req.getParameter("loaiCapPhat"), req.getParameter("trangThai")),
                        "Tải danh mục Chứng chỉ chuẩn đầu ra thành công.");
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

        try {
            if ("/api/v1/faculties".equals(sp) && segs.isEmpty()) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ORG_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> created = MasterDataService.getInstance().createFaculty(
                        actor, str(body, "maKhoa"), str(body, "maSoKhoa"),
                        str(body, "tenKhoa"), str(body, "dienThoai"), str(body, "emailKhoa")
                );
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Tạo danh mục Khoa thành công.");
                return;
            }

            if ("/api/v1/majors".equals(sp) && segs.isEmpty()) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ORG_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> created = MasterDataService.getInstance().createMajor(
                        actor, str(body, "maNganh"), str(body, "maKhoa"), str(body, "tenNganh"),
                        str(body, "bacHeDaoTao", "bacHe"), str(body, "kyHieuBacHe"),
                        decimalVal(body, "thoiGianDaoTaoToiDa", "thoiGianToiDa")
                );
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Tạo danh mục Ngành đào tạo thành công.");
                return;
            }

            if ("/api/v1/admin-classes".equals(sp) && segs.isEmpty()) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ORG_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> created = MasterDataService.getInstance().createAdminClass(
                        actor, str(body, "maLopHC"), str(body, "maNganh"), str(body, "tenLopHC"),
                        str(body, "nienKhoa"), str(body, "maCVHT"), str(body, "ngayHieuLucCVHT", "ngayHieuLuc")
                );
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Tạo Lớp hành chính thành công.");
                return;
            }

            if ("/api/v1/rooms".equals(sp) && segs.isEmpty()) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ROOM_HOLIDAY_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> created = MasterDataService.getInstance().createRoom(
                        actor, str(body, "maPhong"), str(body, "tenPhong"),
                        intVal(body, 0, "sucChuaToiDa", "sucChua"), str(body, "loaiPhong")
                );
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Tạo danh mục Phòng học thành công.");
                return;
            }

            if ("/api/v1/courses".equals(sp)) {
                if (segs.isEmpty()) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_COURSE_MANAGE");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> created = MasterDataService.getInstance().createCourse(actor, body);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Tạo danh mục Môn học thành công.");
                    return;
                }
                // API-041: POST /api/v1/courses/{maMon}/syllabus
                if (segs.size() == 2 && "syllabus".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requireAnyPermission(req,
                            "MASTER_SYLLABUS_MANAGE", "MASTER_COURSE_MANAGE");
                    Integer qt;
                    Integer gk;
                    Integer ck;
                    String pdfName = null;
                    byte[] pdfBytes = null;
                    String fallbackName = null;

                    if (isMultipart(req)) {
                        qt = parseNullableInt(readPartText(req, "tyTrongQT"));
                        gk = parseNullableInt(readPartText(req, "tyTrongGK"));
                        ck = parseNullableInt(readPartText(req, "tyTrongCK"));
                        Part pdfPart = findFilePart(req, "fileDeCuongPDF", "pdfFile", "file");
                        if (pdfPart != null && pdfPart.getSize() > 0) {
                            pdfName = pdfPart.getSubmittedFileName();
                            try (InputStream is = pdfPart.getInputStream()) {
                                pdfBytes = is.readAllBytes();
                            }
                        }
                    } else {
                        Map<String, Object> body = readJsonMap(req);
                        qt = nullableIntVal(body, "tyTrongQT", "qt");
                        gk = nullableIntVal(body, "tyTrongGK", "gk");
                        ck = nullableIntVal(body, "tyTrongCK", "ck");
                        String b64 = str(body, "pdfBase64", "fileContentBase64");
                        if (b64 != null) {
                            pdfName = str(body, "fileName", "fileDeCuongPDF");
                            pdfBytes = decodeBase64File(b64, "fileDeCuongPDF");
                        } else {
                            fallbackName = str(body, "fileName", "fileDeCuongPDF", "fileDeCuong");
                        }
                    }

                    Map<String, Object> updated = MasterDataService.getInstance().updateCourseSyllabus(
                            actor, segs.get(0), qt, gk, ck, pdfName, pdfBytes, fallbackName
                    );
                    writeSuccess(resp, updated, "Cập nhật Đề cương PDF và tỷ trọng điểm môn học thành công.");
                    return;
                }
            }

            if ("/api/v1/curricula".equals(sp)) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_CTK_MANAGE");
                if (segs.isEmpty()) {
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> created = MasterDataService.getInstance().createCurriculum(actor, body);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Tạo phiên bản Chương trình khung thành công.");
                    return;
                }
                // API-043: POST /api/v1/curricula/{maCTK}/clone
                if (segs.size() == 2 && "clone".equalsIgnoreCase(segs.get(1))) {
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> cloned = MasterDataService.getInstance().cloneCurriculum(actor, segs.get(0), body);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, cloned, "Nhân bản Chương trình khung cho khóa mới thành công.");
                    return;
                }
                // Portal 2: POST /api/v1/curricula/{maCTK}/courses
                if (segs.size() == 2 && "courses".equalsIgnoreCase(segs.get(1))) {
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> item = MasterDataService.getInstance().addCourseToCurriculum(actor, segs.get(0), body);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, item, "Đã bổ sung học phần vào Chương trình khung.");
                    return;
                }
            }

            if ("/api/v1/semesters".equals(sp)) {
                if (segs.isEmpty()) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_SEMESTER_CC_MANAGE");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> created = MasterDataService.getInstance().createSemester(actor, body);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Tạo Năm học – Học kỳ thành công.");
                    return;
                }
                // API-054: POST /api/v1/semesters/{maHK}/lock-registrations (delegated cleanly to PlanningService)
                if (segs.size() == 2 && "lock-registrations".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "DKHP_PERIOD_CONFIG");
                    Map<String, Object> res = PlanningService.getInstance().lockSemesterRegistrations(actor, segs.get(0));
                    writeSuccess(resp, res, "Chốt sổ đăng ký học phần học kỳ, khóa biểu phí (BR-09) và sinh bảng kê công nợ thành công.");
                    return;
                }
            }

            if ("/api/v1/certificate-types".equals(sp) && segs.isEmpty()) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_SEMESTER_CC_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> created = MasterDataService.getInstance().createCertificateType(actor, body);
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Tạo danh mục Chứng chỉ chuẩn đầu ra thành công.");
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
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            if ("/api/v1/faculties".equals(sp) && segs.size() <= 1) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ORG_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                String maKhoa = segs.size() == 1 ? segs.get(0) : str(body, "maKhoa");
                Map<String, Object> updated = MasterDataService.getInstance().updateFaculty(
                        actor, maKhoa, str(body, "maSoKhoa"), str(body, "tenKhoa"),
                        str(body, "dienThoai"), str(body, "emailKhoa"), str(body, "trangThai")
                );
                writeSuccess(resp, updated, "Cập nhật danh mục Khoa thành công.");
                return;
            }

            if ("/api/v1/majors".equals(sp) && segs.size() <= 1) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ORG_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                String maNganh = segs.size() == 1 ? segs.get(0) : str(body, "maNganh");
                Map<String, Object> updated = MasterDataService.getInstance().updateMajor(
                        actor, maNganh, str(body, "maKhoa"), str(body, "tenNganh"),
                        str(body, "bacHeDaoTao", "bacHe"), str(body, "kyHieuBacHe"),
                        decimalVal(body, "thoiGianDaoTaoToiDa", "thoiGianToiDa"), str(body, "trangThai")
                );
                writeSuccess(resp, updated, "Cập nhật danh mục Ngành đào tạo thành công.");
                return;
            }

            if ("/api/v1/admin-classes".equals(sp)) {
                // API-037: PUT /api/v1/admin-classes/{maLopHC}/advisor
                if (segs.size() == 2 && "advisor".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_CVHT_ASSIGN");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> updated = MasterDataService.getInstance().changeClassAdvisor(
                            actor, segs.get(0), str(body, "maCVHTMoi", "maCVHT"),
                            str(body, "ngayHieuLuc", "ngayHieuLucCVHT"), str(body, "lyDo")
                    );
                    writeSuccess(resp, updated,
                            "Phân công / chuyển đổi CVHT và tự động chuyển giao phiếu ĐRL chờ duyệt thành công.");
                    return;
                }
                if (segs.size() <= 1) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ORG_MANAGE");
                    Map<String, Object> body = readJsonMap(req);
                    String maLopHC = segs.size() == 1 ? segs.get(0) : str(body, "maLopHC");
                    Map<String, Object> updated = MasterDataService.getInstance().updateAdminClass(
                            actor, maLopHC, str(body, "maNganh"), str(body, "tenLopHC"),
                            str(body, "nienKhoa"), str(body, "trangThai")
                    );
                    writeSuccess(resp, updated, "Cập nhật Lớp hành chính thành công.");
                    return;
                }
            }

            if ("/api/v1/rooms".equals(sp) && segs.size() <= 1) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ROOM_HOLIDAY_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                String maPhong = segs.size() == 1 ? segs.get(0) : str(body, "maPhong");
                Map<String, Object> updated = MasterDataService.getInstance().updateRoom(
                        actor, maPhong, str(body, "tenPhong"),
                        nullableIntVal(body, "sucChuaToiDa", "sucChua"),
                        str(body, "loaiPhong"), str(body, "trangThai")
                );
                writeSuccess(resp, updated, "Cập nhật Phòng học thành công.");
                return;
            }

            if ("/api/v1/courses".equals(sp) && segs.size() <= 1) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_COURSE_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                String maMon = segs.size() == 1 ? segs.get(0) : str(body, "maMonHoc");
                Map<String, Object> updated = MasterDataService.getInstance().updateCourse(actor, maMon, body);
                writeSuccess(resp, updated, "Cập nhật danh mục Môn học thành công.");
                return;
            }

            if ("/api/v1/curricula".equals(sp) && segs.size() <= 1) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_CTK_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                String maCTK = segs.size() == 1 ? segs.get(0) : str(body, "maCTK");
                Map<String, Object> updated = MasterDataService.getInstance().updateCurriculum(actor, maCTK, body);
                writeSuccess(resp, updated, "Cập nhật phiên bản Chương trình khung thành công.");
                return;
            }

            if ("/api/v1/semesters".equals(sp)) {
                // API-039: PUT /api/v1/semesters/{maHK}/holidays
                if (segs.size() == 2 && "holidays".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ROOM_HOLIDAY_MANAGE");
                    Map<String, Object> body = readJsonMap(req);
                    Object result = MasterDataService.getInstance().updateSemesterHolidays(actor, segs.get(0), body);
                    writeSuccess(resp, result, "Cập nhật Lịch nghỉ Lễ học kỳ thành công.");
                    return;
                }
                // API-053: PUT /api/v1/semesters/{maHK}/registration-periods (delegated to PlanningService)
                if (segs.size() == 2 && "registration-periods".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "DKHP_PERIOD_CONFIG");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> updated = PlanningService.getInstance()
                            .configureRegistrationPeriods(actor, segs.get(0), body);
                    writeSuccess(resp, updated, "Cập nhật cấu hình 2 đợt Đăng ký học phần thành công.");
                    return;
                }
                // API-045: PUT /api/v1/semesters or PUT /api/v1/semesters/{maHK}
                if (segs.size() <= 1) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_SEMESTER_CC_MANAGE");
                    Map<String, Object> body = readJsonMap(req);
                    String maHK = segs.size() == 1 ? segs.get(0) : str(body, "maHocKy");
                    Map<String, Object> updated = MasterDataService.getInstance().updateSemester(actor, maHK, body);
                    writeSuccess(resp, updated, "Cập nhật Năm học – Học kỳ thành công.");
                    return;
                }
            }

            if ("/api/v1/certificate-types".equals(sp) && segs.size() <= 1) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_SEMESTER_CC_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                String maLoaiCC = segs.size() == 1 ? segs.get(0) : str(body, "maLoaiCC");
                Map<String, Object> updated = MasterDataService.getInstance().updateCertificateType(actor, maLoaiCC, body);
                writeSuccess(resp, updated, "Cập nhật Chứng chỉ chuẩn đầu ra thành công.");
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
    protected void doPatch(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            String requestedStatus = null;
            if (req.getContentLength() > 0) {
                Map<String, Object> body = readJsonMap(req);
                requestedStatus = str(body, "trangThai", "status");
            }

            if ("/api/v1/faculties".equals(sp) && (segs.size() == 1 || (segs.size() == 2 && "status".equalsIgnoreCase(segs.get(1))))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ORG_MANAGE");
                writeSuccess(resp, MasterDataService.getInstance().toggleFacultyStatus(actor, segs.get(0), requestedStatus),
                        "Cập nhật trạng thái Khoa thành công.");
                return;
            }

            if ("/api/v1/majors".equals(sp) && (segs.size() == 1 || (segs.size() == 2 && "status".equalsIgnoreCase(segs.get(1))))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ORG_MANAGE");
                writeSuccess(resp, MasterDataService.getInstance().toggleMajorStatus(actor, segs.get(0), requestedStatus),
                        "Cập nhật trạng thái Ngành đào tạo thành công.");
                return;
            }

            if ("/api/v1/admin-classes".equals(sp) && (segs.size() == 1 || (segs.size() == 2 && "status".equalsIgnoreCase(segs.get(1))))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ORG_MANAGE");
                writeSuccess(resp, MasterDataService.getInstance().toggleAdminClassStatus(actor, segs.get(0), requestedStatus),
                        "Cập nhật trạng thái Lớp hành chính thành công.");
                return;
            }

            if ("/api/v1/rooms".equals(sp) && (segs.size() == 1 || (segs.size() == 2 && "status".equalsIgnoreCase(segs.get(1))))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_ROOM_HOLIDAY_MANAGE");
                writeSuccess(resp, MasterDataService.getInstance().updateRoom(actor, segs.get(0), null, null, null, requestedStatus),
                        "Cập nhật trạng thái Phòng học thành công.");
                return;
            }

            if ("/api/v1/courses".equals(sp) && (segs.size() == 1 || (segs.size() == 2 && "status".equalsIgnoreCase(segs.get(1))))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_COURSE_MANAGE");
                writeSuccess(resp, MasterDataService.getInstance().toggleCourseStatus(actor, segs.get(0), requestedStatus),
                        "Cập nhật trạng thái Môn học thành công.");
                return;
            }

            if ("/api/v1/curricula".equals(sp) && segs.size() == 4
                    && "courses".equalsIgnoreCase(segs.get(1)) && "remove".equalsIgnoreCase(segs.get(3))) {
                AuthAndRbacFilter.requirePermission(req, "MASTER_CTK_MANAGE");
                // BR-24 check first, then BR-22 forbids physical deletion of CT_CHUONG_TRINH_KHUNG
                MasterDataService.getInstance().updateCurriculum(AuthAndRbacFilter.getPrincipal(req), segs.get(0), Map.of());
                throw AppException.of(ErrorCodes.ERR_DATA_002,
                        "Hệ thống không cho phép xóa cứng môn học khỏi Chương trình khung (BR-22). Vui lòng nhân bản sang phiên bản mới.");
            }

            if ("/api/v1/certificate-types".equals(sp) && (segs.size() == 1 || (segs.size() == 2 && "status".equalsIgnoreCase(segs.get(1))))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MASTER_SEMESTER_CC_MANAGE");
                writeSuccess(resp, MasterDataService.getInstance().toggleCertificateTypeStatus(actor, segs.get(0), requestedStatus),
                        "Cập nhật trạng thái Chứng chỉ chuẩn đầu ra thành công.");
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
        // BR-22: Strictly forbid hard deletion of all Master Data & Curriculum catalogs
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }

    private static Integer parseNullableInt(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Giá trị tỷ trọng phải là số nguyên hợp lệ.");
        }
    }
}
