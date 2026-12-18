package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.CtsvService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Module 7 Part A Servlet: CTSV Discipline, Residence (VNeID), Social Work Activities (CTXH),
 * and 3-Level DRL Evaluation + BM-CTSV-01.xlsx Export (UC-38..UC-39 | API-090..API-095):
 * - GET          /api/v1/ctsv/overview                                  (Portal 2 CTSV overview)
 * - GET/PUT      /api/v1/ctsv/drl-config/{maHK}                         (Residence & 3-level DRL deadlines on MocDKHP_DRL_JSON)
 * - POST         /api/v1/ctsv/discipline/init-floor                     (Batch init floor 70đ - UNIQUE(MaSV, MaHocKy))
 * - POST         /api/v1/ctsv/discipline/import                         (API-090: SHCD -10 & Health Check -5 .xlsx Partial Commit)
 * - GET/POST     /api/v1/ctsv/residence/me                              (API-091: Residence + VNeID image Private Storage)
 * - POST         /api/v1/students/me/residence                          (Portal 1 alias for API-091)
 * - GET          /api/v1/students/me/ctsv                               (Portal 1 student CTSV summary)
 * - GET/POST/PUT/PATCH /api/v1/ctsv/activities[/{maHD}[/status]]        (API-092: CTSV/CTXH activities CRUD soft)
 * - POST         /api/v1/ctsv/activities/{maHD}/participants/import     (API-092: Import .xlsx skipping PK dupes - BR-19)
 * - GET/PUT      /api/v1/drl/me  (& POST /api/v1/drl/me/submit)         (API-093: SV Level 1 5-criteria VAL-07)
 * - GET          /api/v1/drl/advisor/pending                            (Portal 1 CVHT class DRL queue)
 * - POST         /api/v1/drl/{maPhieu}/cvht-decide                      (API-094: CVHT Level 2 approve/return own class)
 * - POST         /api/v1/drl/semesters/{maHK}/ctsv-lock                 (API-095: CTSV Level 3 lock + 6-level rank; anti-skip 409)
 * - POST         /api/v1/drl/{maPhieu}/ctsv-lock                        (Portal 2 single-form Level 3 lock)
 * - GET          /api/v1/drl/semesters/{maHK}/export                    (BM-CTSV-01.xlsx summary export)
 */
@WebServlet(
        name = "CtsvServlet",
        urlPatterns = {
                "/api/v1/ctsv",
                "/api/v1/ctsv/*",
                "/api/v1/drl",
                "/api/v1/drl/*",
                "/api/v1/students/me/ctsv",
                "/api/v1/students/me/residence"
        }
)
@MultipartConfig(
        fileSizeThreshold = 512 * 1024,
        maxFileSize = 12L * 1024 * 1024,
        maxRequestSize = 15L * 1024 * 1024
)
public class CtsvServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            // Portal 1 student CTSV overview: GET /api/v1/students/me/ctsv
            if ("/api/v1/students/me/ctsv".equals(sp)) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                        "CTSV_RESIDENCE_SUBMIT", "DRL_SELF_SUBMIT", "SV_PROFILE_SELF_VIEW");
                Map<String, Object> data = CtsvService.getInstance()
                        .getMyCtsvOverview(principal, req.getParameter("maHocKy"));
                writeSuccess(resp, data, "Tải dữ liệu Công tác Sinh viên và Điểm rèn luyện thành công.");
                return;
            }

            if ("/api/v1/ctsv".equals(sp)) {
                // Portal 2 CTSV overview: GET /api/v1/ctsv/overview
                if (segs.size() == 1 && "overview".equalsIgnoreCase(segs.get(0))) {
                    AuthAndRbacFilter.requireAnyPermission(req,
                            "CTSV_DISCIPLINE_MANAGE", "CTSV_ACTIVITY_MANAGE", "DRL_CTSV_LOCK",
                            "BHYT_EXEMPT_APPROVE", "DASHBOARD_BI_VIEW", "AUDIT_VIEW");
                    Map<String, Object> vm = CtsvService.getInstance().getCtsvOverview(req.getParameter("maHocKy"));
                    writeSuccess(resp, vm, "Tải tổng quan Công tác Sinh viên & ĐRL 3 cấp thành công.");
                    return;
                }

                // GET /api/v1/ctsv/drl-config/{maHK}
                if (segs.size() == 2 && "drl-config".equalsIgnoreCase(segs.get(0))) {
                    AuthAndRbacFilter.requireAnyPermission(req,
                            "CTSV_DISCIPLINE_MANAGE", "DRL_CTSV_LOCK", "DRL_CVHT_APPROVE",
                            "DRL_SELF_SUBMIT", "MASTER_VIEW", "DASHBOARD_BI_VIEW");
                    Map<String, Object> cfg = CtsvService.getInstance().getDrlPeriodConfig(segs.get(1));
                    writeSuccess(resp, cfg, "Tải cấu hình mốc Cư trú và 3 cấp ĐRL thành công.");
                    return;
                }

                // GET /api/v1/ctsv/residence/me (strictly own student)
                if (segs.size() == 2 && "residence".equalsIgnoreCase(segs.get(0)) && "me".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "CTSV_RESIDENCE_SUBMIT");
                    String maSvParam = req.getParameter("maSV");
                    if (maSvParam != null && !maSvParam.isBlank()
                            && !principal.getMaTaiKhoan().equalsIgnoreCase(maSvParam.trim())) {
                        throw AppException.of(ErrorCodes.ERR_RBAC_003);
                    }
                    Map<String, Object> data = CtsvService.getInstance()
                            .getMyCtsvOverview(principal, req.getParameter("maHocKy"));
                    writeSuccess(resp, data.get("residence"), "Tải thông tin khai báo cư trú cá nhân thành công.");
                    return;
                }

                // API-092: GET /api/v1/ctsv/activities
                if (segs.size() == 1 && "activities".equalsIgnoreCase(segs.get(0))) {
                    AuthAndRbacFilter.requireAnyPermission(req,
                            "CTSV_ACTIVITY_MANAGE", "CTSV_DISCIPLINE_MANAGE", "DRL_CTSV_LOCK",
                            "DRL_SELF_SUBMIT", "DRL_CVHT_APPROVE", "DASHBOARD_BI_VIEW");
                    List<Map<String, Object>> list = CtsvService.getInstance()
                            .listActivities(req.getParameter("maHocKy"), req.getParameter("trangThai"));
                    writeSuccess(resp, list, "Tải danh sách hoạt động CTSV / CTXH thành công.");
                    return;
                }

                // Export BM-CTSV-01 alias: GET /api/v1/ctsv/drl/export
                if (segs.size() == 2 && "drl".equalsIgnoreCase(segs.get(0)) && "export".equalsIgnoreCase(segs.get(1))) {
                    AuthAndRbacFilter.requireAnyPermission(req,
                            "DRL_CTSV_LOCK", "CTSV_DISCIPLINE_MANAGE", "DRL_CVHT_APPROVE", "DASHBOARD_BI_VIEW");
                    streamBmCtsv01(resp, req.getParameter("maHocKy"), req.getParameter("maLopHC"));
                    return;
                }
            }

            if ("/api/v1/drl".equals(sp)) {
                // API-093: GET /api/v1/drl/me
                if (segs.size() == 1 && "me".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "DRL_SELF_SUBMIT");
                    Map<String, Object> data = CtsvService.getInstance()
                            .getMyDrl(principal, req.getParameter("maHocKy"));
                    writeSuccess(resp, data, "Tải phiếu đánh giá Điểm rèn luyện cá nhân thành công.");
                    return;
                }

                // API-094 queue: GET /api/v1/drl/advisor/pending
                if (segs.size() == 2 && "advisor".equalsIgnoreCase(segs.get(0)) && "pending".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal advisor = AuthAndRbacFilter.requirePermission(req, "DRL_CVHT_APPROVE");
                    List<Map<String, Object>> list = CtsvService.getInstance()
                            .listAdvisorDrlQueue(advisor, req.getParameter("maHocKy"), req.getParameter("maLopHC"));
                    writeSuccess(resp, list, "Tải danh sách phiếu ĐRL lớp chủ nhiệm thành công.");
                    return;
                }

                // API-095 export: GET /api/v1/drl/semesters/{maHK}/export (BM-CTSV-01.xlsx)
                if (segs.size() == 3 && "semesters".equalsIgnoreCase(segs.get(0)) && "export".equalsIgnoreCase(segs.get(2))) {
                    AuthAndRbacFilter.requireAnyPermission(req,
                            "DRL_CTSV_LOCK", "CTSV_DISCIPLINE_MANAGE", "DRL_CVHT_APPROVE", "DASHBOARD_BI_VIEW");
                    streamBmCtsv01(resp, segs.get(1), req.getParameter("maLopHC"));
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
    @SuppressWarnings("unchecked")
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            // Portal 1 alias for API-091: POST /api/v1/students/me/residence
            if ("/api/v1/students/me/residence".equals(sp)) {
                handleResidenceSubmission(req, resp);
                return;
            }

            if ("/api/v1/ctsv".equals(sp)) {
                // Init Floor 70 batch: POST /api/v1/ctsv/discipline/init-floor
                if (segs.size() == 2 && "discipline".equalsIgnoreCase(segs.get(0)) && "init-floor".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "CTSV_DISCIPLINE_MANAGE");
                    Map<String, Object> body = readOptionalJsonMap(req);
                    Map<String, Object> res = CtsvService.getInstance().initFloor70(
                            actor,
                            str(body, "maHocKy") != null ? str(body, "maHocKy") : req.getParameter("maHocKy"),
                            boolVal(body, false, "openLevel1", "openLevel1Immediately")
                    );
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, res,
                            "Khởi tạo lô Phiếu ĐRL điểm sàn 70đ đầu kỳ thành công.");
                    return;
                }

                // API-090: POST /api/v1/ctsv/discipline/import
                if (segs.size() == 2 && "discipline".equalsIgnoreCase(segs.get(0)) && "import".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "CTSV_DISCIPLINE_MANAGE");
                    Map<String, Object> result;
                    if (isMultipart(req)) {
                        String maHK = readPartText(req, "maHocKy");
                        Part filePart = findFilePart(req, "excelSHCD_SK", "excelFile", "file", "xlsxFile");
                        if (filePart == null) {
                            throw AppException.of(ErrorCodes.ERR_VAL_001,
                                    "Vui lòng đính kèm tệp Excel (.xlsx) kết quả Tuần SHCD & Khám sức khỏe.");
                        }
                        byte[] bytes;
                        try (InputStream is = filePart.getInputStream()) {
                            bytes = is.readAllBytes();
                        }
                        result = CtsvService.getInstance().importDisciplineExcel(
                                actor, maHK, filePart.getSubmittedFileName(), bytes);
                    } else {
                        Map<String, Object> body = readJsonMap(req);
                        result = CtsvService.getInstance().importDisciplineRowsPartialCommit(
                                actor,
                                str(body, "maHocKy"),
                                str(body, "fileName"),
                                (List<Map<String, Object>>) body.get("rows")
                        );
                    }
                    writeSuccess(resp, result, "Import kết quả Tuần SHCD & Khám sức khỏe hoàn tất (Partial Commit).");
                    return;
                }

                // API-091: POST /api/v1/ctsv/residence/me
                if (segs.size() == 2 && "residence".equalsIgnoreCase(segs.get(0)) && "me".equalsIgnoreCase(segs.get(1))) {
                    handleResidenceSubmission(req, resp);
                    return;
                }

                // API-092: POST /api/v1/ctsv/activities
                if (segs.size() == 1 && "activities".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "CTSV_ACTIVITY_MANAGE");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> created = CtsvService.getInstance().createActivity(
                            actor,
                            str(body, "maHoatDong"),
                            str(body, "maHocKy"),
                            str(body, "tenHoatDong"),
                            str(body, "ngayToChuc"),
                            nullableIntVal(body, "diemCongMuc3", "diemCongM3"),
                            decimalVal(body, "soNgayCTXH", "ngayCTXH")
                    );
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, created,
                            "Tạo hoạt động CTSV / CTXH mới thành công.");
                    return;
                }

                // API-092: POST /api/v1/ctsv/activities/{maHoatDong}/participants/import
                if ((segs.size() == 3 && "activities".equalsIgnoreCase(segs.get(0))
                        && "participants".equalsIgnoreCase(segs.get(2)))
                        || (segs.size() == 4 && "activities".equalsIgnoreCase(segs.get(0))
                        && "participants".equalsIgnoreCase(segs.get(2))
                        && "import".equalsIgnoreCase(segs.get(3)))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "CTSV_ACTIVITY_MANAGE");
                    String maHD = segs.get(1);
                    Map<String, Object> result;
                    if (isMultipart(req)) {
                        Part filePart = findFilePart(req, "excelParticipants", "excelFile", "file", "xlsxFile");
                        if (filePart == null) {
                            throw AppException.of(ErrorCodes.ERR_VAL_001,
                                    "Vui lòng đính kèm tệp Excel (.xlsx) danh sách sinh viên tham gia hoạt động.");
                        }
                        byte[] bytes;
                        try (InputStream is = filePart.getInputStream()) {
                            bytes = is.readAllBytes();
                        }
                        result = CtsvService.getInstance().importActivityParticipantsExcel(
                                actor, maHD, filePart.getSubmittedFileName(), bytes);
                    } else {
                        Map<String, Object> body = readJsonMap(req);
                        List<String> svList = stringList(body, "maSvList", "maSVList", "students", "rows");
                        result = CtsvService.getInstance().importActivityParticipantsList(
                                actor, maHD, str(body, "fileName"), svList);
                    }
                    writeSuccess(resp, result,
                            "Import danh sách sinh viên tham gia hoạt động hoàn tất (đã chống cộng trùng BR-19).");
                    return;
                }
            }

            if ("/api/v1/drl".equals(sp)) {
                // Portal 1 alias for API-093: POST /api/v1/drl/me/submit
                if (segs.size() == 2 && "me".equalsIgnoreCase(segs.get(0)) && "submit".equalsIgnoreCase(segs.get(1))) {
                    handleStudentDrlLevel1(req, resp);
                    return;
                }

                // API-094: POST /api/v1/drl/{maPhieu}/cvht-decide
                if (segs.size() == 2 && "cvht-decide".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal advisor = AuthAndRbacFilter.requirePermission(req, "DRL_CVHT_APPROVE");
                    long maPhieu = parseLongId(segs.get(0), "maPhieuDRL");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> updated = CtsvService.getInstance().cvhtDecideDrl(
                            advisor, maPhieu,
                            str(body, "cvhtAction", "action"),
                            nullableIntVal(body, "m1", "muc1_HocTap"),
                            nullableIntVal(body, "m2", "muc2_NoiQuy"),
                            nullableIntVal(body, "m3", "muc3_HoatDong"),
                            nullableIntVal(body, "m4", "muc4_CongDan"),
                            nullableIntVal(body, "m5", "muc5_CanBoThanhTich"),
                            str(body, "lyDoTraVe", "lyDo", "ghiChuCVHT")
                    );
                    writeSuccess(resp, updated, "Cố vấn học tập xử lý phiếu ĐRL Cấp 2 thành công.");
                    return;
                }

                // API-095 (Semester batch lock): POST /api/v1/drl/semesters/{maHK}/ctsv-lock
                if (segs.size() == 3 && "semesters".equalsIgnoreCase(segs.get(0)) && "ctsv-lock".equalsIgnoreCase(segs.get(2))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "DRL_CTSV_LOCK");
                    Map<String, Object> body = readOptionalJsonMap(req);
                    List<Long> explicitIds = parseLongList(body.get("maPhieuList"));
                    Map<String, Object> result = CtsvService.getInstance()
                            .ctsvLockSemesterDrl(actor, segs.get(1), explicitIds);
                    writeSuccess(resp, result, "Phòng CTSV chốt Điểm rèn luyện Cấp 3 và xếp loại 6 mức thành công.");
                    return;
                }

                // API-095 (Single-form lock - Portal 2): POST /api/v1/drl/{maPhieu}/ctsv-lock
                if (segs.size() == 2 && "ctsv-lock".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "DRL_CTSV_LOCK");
                    long maPhieu = parseLongId(segs.get(0), "maPhieuDRL");
                    Map<String, Object> body = readOptionalJsonMap(req);
                    Map<String, Object> locked = CtsvService.getInstance().ctsvLockSingleDrl(
                            actor, maPhieu,
                            nullableIntVal(body, "diemChot", "diemCap3_CTSV", "diemC3"),
                            nullableIntVal(body, "m1", "muc1_HocTap"),
                            nullableIntVal(body, "m2", "muc2_NoiQuy"),
                            nullableIntVal(body, "m3", "muc3_HoatDong"),
                            nullableIntVal(body, "m4", "muc4_CongDan"),
                            nullableIntVal(body, "m5", "muc5_CanBoThanhTich")
                    );
                    writeSuccess(resp, locked, "Phòng CTSV đã chốt Cấp 3 phiếu Điểm rèn luyện thành công.");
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
            if ("/api/v1/ctsv".equals(sp)) {
                // PUT /api/v1/ctsv/drl-config/{maHK}
                if (segs.size() == 2 && "drl-config".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "CTSV_DISCIPLINE_MANAGE");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> saved = CtsvService.getInstance().saveDrlPeriodConfig(
                            actor, segs.get(1),
                            str(body, "hanCuTru"),
                            str(body, "hanCap1SV"),
                            str(body, "hanCap2CVHT"),
                            str(body, "hanCap3CTSV")
                    );
                    writeSuccess(resp, saved, "Cập nhật cấu hình hạn Cư trú và 3 cấp ĐRL thành công.");
                    return;
                }

                // API-092: PUT /api/v1/ctsv/activities/{maHoatDong}
                if (segs.size() == 2 && "activities".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "CTSV_ACTIVITY_MANAGE");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> updated = CtsvService.getInstance().updateActivity(
                            actor, segs.get(1),
                            str(body, "tenHoatDong"),
                            str(body, "ngayToChuc"),
                            nullableIntVal(body, "diemCongMuc3", "diemCongM3"),
                            decimalVal(body, "soNgayCTXH", "ngayCTXH")
                    );
                    writeSuccess(resp, updated, "Cập nhật thông tin hoạt động CTSV thành công.");
                    return;
                }
            }

            // API-093: PUT /api/v1/drl/me
            if ("/api/v1/drl".equals(sp) && segs.size() == 1 && "me".equalsIgnoreCase(segs.get(0))) {
                handleStudentDrlLevel1(req, resp);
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
            // Soft disable/enable activity: PATCH /api/v1/ctsv/activities/{maHD}/status
            if ("/api/v1/ctsv".equals(sp) && segs.size() == 3
                    && "activities".equalsIgnoreCase(segs.get(0))
                    && "status".equalsIgnoreCase(segs.get(2))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "CTSV_ACTIVITY_MANAGE");
                Map<String, Object> body = readOptionalJsonMap(req);
                Map<String, Object> updated = CtsvService.getInstance()
                        .toggleActivityStatus(actor, segs.get(1), str(body, "trangThai"));
                writeSuccess(resp, updated, "Cập nhật trạng thái hoạt động CTSV thành công.");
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
        // BR-22: Strictly prohibit physical DELETE on business tables
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }

    // ==================== Shared Handlers & Helpers ====================

    private void handleResidenceSubmission(HttpServletRequest req, HttpServletResponse resp)
            throws Exception {
        AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "CTSV_RESIDENCE_SUBMIT");
        String maSVCheck;
        String maHK;
        String loaiCuTru;
        String diaChi;
        String fileName = null;
        byte[] imageBytes = null;

        if (isMultipart(req)) {
            maSVCheck = readPartText(req, "maSV");
            maHK = readPartText(req, "maHocKy");
            loaiCuTru = readPartText(req, "loaiCuTru");
            diaChi = readPartText(req, "diaChiCuTru");
            Part p = findFilePart(req, "anhVNeID", "file", "image");
            if (p != null && p.getSize() > 0) {
                fileName = p.getSubmittedFileName();
                try (InputStream is = p.getInputStream()) {
                    imageBytes = is.readAllBytes();
                }
            }
        } else {
            Map<String, Object> body = readJsonMap(req);
            maSVCheck = str(body, "maSV");
            maHK = str(body, "maHocKy");
            loaiCuTru = str(body, "loaiCuTru");
            diaChi = str(body, "diaChiCuTru");
            fileName = str(body, "fileName", "anhVNeIDFileName", "anhVNeID");
            imageBytes = decodeBase64File(str(body, "anhVNeIDBase64", "fileBase64", "imageBase64"), "anhVNeID");
        }

        Map<String, Object> saved = CtsvService.getInstance()
                .submitMyResidence(principal, maSVCheck, maHK, loaiCuTru, diaChi, fileName, imageBytes);
        writeSuccess(resp, saved,
                "Đã lưu khai báo cư trú kèm ảnh minh chứng VNeID (Private Storage) thành công.");
    }

    private void handleStudentDrlLevel1(HttpServletRequest req, HttpServletResponse resp)
            throws Exception {
        AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "DRL_SELF_SUBMIT");
        String maHK;
        Integer m1, m2, m3, m4, m5;
        boolean isDraft;
        String m5FileName = null;
        byte[] m5Bytes = null;
        String m5NoteText = null;

        if (isMultipart(req)) {
            maHK = readPartText(req, "maHocKy");
            m1 = parseNullableIntText(readPartText(req, "m1"), readPartText(req, "muc1_HocTap"));
            m2 = parseNullableIntText(readPartText(req, "m2"), readPartText(req, "muc2_NoiQuy"));
            m3 = parseNullableIntText(readPartText(req, "m3"), readPartText(req, "muc3_HoatDong"));
            m4 = parseNullableIntText(readPartText(req, "m4"), readPartText(req, "muc4_CongDan"));
            m5 = parseNullableIntText(readPartText(req, "m5"), readPartText(req, "muc5_CanBoThanhTich"));
            String draftRaw = readPartText(req, "isDraft");
            isDraft = "true".equalsIgnoreCase(draftRaw) || "1".equals(draftRaw);
            m5NoteText = readPartText(req, "minhChungM5");
            Part p = findFilePart(req, "minhChungM5", "file");
            if (p != null && p.getSize() > 0) {
                m5FileName = p.getSubmittedFileName();
                try (InputStream is = p.getInputStream()) {
                    m5Bytes = is.readAllBytes();
                }
            }
        } else {
            Map<String, Object> body = readJsonMap(req);
            maHK = str(body, "maHocKy");
            m1 = nullableIntVal(body, "m1", "muc1_HocTap");
            m2 = nullableIntVal(body, "m2", "muc2_NoiQuy");
            m3 = nullableIntVal(body, "m3", "muc3_HoatDong");
            m4 = nullableIntVal(body, "m4", "muc4_CongDan");
            m5 = nullableIntVal(body, "m5", "muc5_CanBoThanhTich");
            isDraft = boolVal(body, false, "isDraft");
            m5NoteText = body.containsKey("minhChungM5") ? (body.get("minhChungM5") == null ? "" : String.valueOf(body.get("minhChungM5"))) : null;
            m5FileName = str(body, "minhChungM5FileName", "fileName");
            m5Bytes = decodeBase64File(str(body, "minhChungM5Base64", "fileBase64"), "minhChungM5");
        }

        Map<String, Object> updated = CtsvService.getInstance()
                .submitMyDrlLevel1(principal, maHK, m1, m2, m3, m4, m5, isDraft, m5FileName, m5Bytes, m5NoteText);
        writeSuccess(resp, updated, isDraft
                ? "Đã lưu nháp Phiếu ĐRL Cấp 1 thành công."
                : "Đã nộp Phiếu ĐRL Cấp 1 thành công (chuyển sang Chờ CVHT duyệt).");
    }

    private void streamBmCtsv01(HttpServletResponse resp, String maHK, String maLopHC) throws Exception {
        byte[] xlsx = CtsvService.getInstance().exportBmCtsv01Xlsx(maHK, maLopHC);
        String tag = (maHK == null || maHK.isBlank()) ? "HienHanh" : maHK.trim().replaceAll("[^A-Za-z0-9_]", "");
        resp.setStatus(HttpServletResponse.SC_OK);
        resp.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        resp.setContentLength(xlsx.length);
        resp.setHeader("Content-Disposition", "attachment; filename=\"BM-CTSV-01_" + tag + ".xlsx\"");
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.getOutputStream().write(xlsx);
        resp.getOutputStream().flush();
    }

    private Map<String, Object> readOptionalJsonMap(HttpServletRequest req) throws IOException {
        try (InputStream is = req.getInputStream()) {
            byte[] bytes = is.readAllBytes();
            if (bytes.length == 0) return Map.of();
            return vn.edu.stu.portal.config.JsonUtil.fromJsonToMap(new java.io.ByteArrayInputStream(bytes));
        }
    }

    private static long parseLongId(String raw, String field) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tham số [" + field + "] phải là số nguyên hợp lệ.");
        }
    }

    private static Integer parseNullableIntText(String... rawVals) {
        for (String r : rawVals) {
            if (r != null && !r.isBlank()) {
                try {
                    return Integer.parseInt(r.trim());
                } catch (NumberFormatException ex) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Điểm tiêu chí ĐRL phải là số nguyên hợp lệ (VAL-07).");
                }
            }
        }
        return null;
    }

    private static List<Long> parseLongList(Object raw) {
        if (!(raw instanceof List<?>)) return null;
        List<Long> out = new ArrayList<>();
        for (Object item : (List<?>) raw) {
            if (item instanceof Number) {
                out.add(((Number) item).longValue());
            } else if (item != null && !String.valueOf(item).isBlank()) {
                out.add(parseLongId(String.valueOf(item), "maPhieuList"));
            }
        }
        return out;
    }
}
