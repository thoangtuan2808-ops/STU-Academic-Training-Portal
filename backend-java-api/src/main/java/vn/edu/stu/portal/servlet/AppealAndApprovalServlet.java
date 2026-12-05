package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.AppealAndApprovalService;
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
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Module 6 Part C & Unified Segregation-of-Duties Approval Servlet (UC-37, UC-11, UC-24, UC-40, UC-41, UC-43):
 * - GET/POST/PATCH /api/v1/grade-appeals[/{maDonPK}]       (API-088: 7-day window & max 1 appeal/course)
 * - GET            /api/v1/grade-appeals/unlock-requests/me (Portal 1 GV unlock history)
 * - POST           /api/v1/grade-appeals/unlock-requests    (API-089: <= 5 evidence files <= 5MB each -> Private Storage)
 * - GET            /api/v1/approvals[/{maToTrinh}]          (API-030: unified proposal listing/detail)
 * - POST           /api/v1/approvals/{maToTrinh}/decide     (API-077: SoD JWT.maTK != NguoiLap -> 403 ERR-RBAC-002)
 */
@WebServlet(
        name = "AppealAndApprovalServlet",
        urlPatterns = {
                "/api/v1/grade-appeals",
                "/api/v1/grade-appeals/*",
                "/api/v1/approvals",
                "/api/v1/approvals/*"
        }
)
@MultipartConfig(
        fileSizeThreshold = 512 * 1024,
        maxFileSize = 6L * 1024 * 1024,
        maxRequestSize = 32L * 1024 * 1024
)
public class AppealAndApprovalServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            if ("/api/v1/grade-appeals".equals(sp)) {
                // Portal 1 convenience: GET /api/v1/grade-appeals/unlock-requests/me
                if (segs.size() == 2 && "unlock-requests".equalsIgnoreCase(segs.get(0)) && "me".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "GRADE_UNLOCK_REQUEST");
                    List<Map<String, Object>> list = AppealAndApprovalService.getInstance().listMyGradeUnlockRequests(principal);
                    writeSuccess(resp, list, "Tải danh sách tờ trình mở khóa sửa điểm của bạn thành công.");
                    return;
                }

                // API-088: GET /api/v1/grade-appeals
                if (segs.isEmpty()) {
                    AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                            "APPEAL_SUBMIT_SELF", "APPEAL_PROCESS", "GRADE_UNLOCK_APPROVE", "DASHBOARD_BI_VIEW", "AUDIT_VIEW");
                    List<Map<String, Object>> list = AppealAndApprovalService.getInstance().listAppeals(
                            principal, req.getParameter("maHocKy"), req.getParameter("maKhoa"), req.getParameter("trangThai"));
                    writeSuccess(resp, list, "Tải danh sách đơn phúc khảo điểm thành công.");
                    return;
                }
            }

            if ("/api/v1/approvals".equals(sp)) {
                AuthAndRbacFilter.requireAnyPermission(req,
                        "SV_STATUS_REQUEST", "SV_STATUS_APPROVE",
                        "LHP_CANCEL_REQUEST", "LHP_CANCEL_APPROVE",
                        "GRADE_UNLOCK_REQUEST", "GRADE_UNLOCK_APPROVE",
                        "ACAD_EVAL_TPDT_APPROVE", "ACAD_EVAL_BGH_DECIDE", "AUDIT_VIEW");

                // API-030: GET /api/v1/approvals
                if (segs.isEmpty()) {
                    String type = req.getParameter("type");
                    String stage = req.getParameter("stage") != null ? req.getParameter("stage") : req.getParameter("trangThai");
                    Object data = StudentService.getInstance().listApprovals(
                            type, stage, req.getParameter("keyword"),
                            req.getParameter("page"), req.getParameter("pageSize"), req.getParameter("sortDir")
                    );
                    writeSuccess(resp, data, "Tải danh sách tờ trình phê duyệt thành công.");
                    return;
                }

                // API-030: GET /api/v1/approvals/{maToTrinh}
                if (segs.size() == 1) {
                    int id = parseIntId(segs.get(0), "maToTrinh");
                    Map<String, Object> detail = StudentService.getInstance().getApprovalById(id);
                    writeSuccess(resp, detail, "Tải chi tiết tờ trình phê duyệt thành công.");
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
            if ("/api/v1/grade-appeals".equals(sp)) {
                // API-088: POST /api/v1/grade-appeals (Student submits appeal <= 7 days, 1/course)
                if (segs.isEmpty()) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "APPEAL_SUBMIT_SELF");
                    Map<String, Object> body = readJsonMap(req);
                    Long maDK = nullableLongVal(body, "maDK_KQHT");
                    if (maDK == null) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu mã kết quả học phần (maDK_KQHT).");
                    }
                    Map<String, Object> created = AppealAndApprovalService.getInstance()
                            .submitAppeal(principal, maDK, str(body, "lyDoPhucKhao", "lyDo"));
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, created,
                            "Đã gửi đơn phúc khảo thành công. Phòng Đào tạo sẽ rút bài theo Số phách chuyển Khoa chấm lại.");
                    return;
                }

                // API-089: POST /api/v1/grade-appeals/unlock-requests (<= 5 evidence files <= 5MB each)
                if (segs.size() == 1 && "unlock-requests".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "GRADE_UNLOCK_REQUEST");
                    Long maDK = null;
                    String maSV = null;
                    String maLHP = null;
                    String loaiDiemSua;
                    BigDecimal diemDeXuat;
                    String lyDoSuaDiem;
                    Integer maDonPK = null;
                    List<AppealAndApprovalService.EvidenceUpload> uploads = new ArrayList<>();
                    List<String> fallbackFileNames = new ArrayList<>();

                    if (isMultipart(req)) {
                        String dkStr = readPartText(req, "maDK_KQHT");
                        if (dkStr != null && !dkStr.isBlank()) maDK = Long.parseLong(dkStr.trim());
                        maSV = readPartText(req, "maSV");
                        maLHP = readPartText(req, "maLHP");
                        loaiDiemSua = readPartText(req, "loaiDiemSua");
                        String dStr = readPartText(req, "diemDeXuat");
                        diemDeXuat = (dStr == null || dStr.isBlank()) ? null : new BigDecimal(dStr.trim().replace(',', '.'));
                        lyDoSuaDiem = readPartText(req, "lyDoSuaDiem");
                        if (lyDoSuaDiem == null || lyDoSuaDiem.isBlank()) lyDoSuaDiem = readPartText(req, "lyDo");
                        String pkStr = readPartText(req, "maDonPK");
                        if (pkStr != null && !pkStr.isBlank()) maDonPK = Integer.parseInt(pkStr.trim());

                        Collection<Part> parts = req.getParts();
                        for (Part p : parts) {
                            if (p.getSubmittedFileName() != null && !p.getSubmittedFileName().isBlank() && p.getSize() > 0) {
                                try (InputStream is = p.getInputStream()) {
                                    uploads.add(new AppealAndApprovalService.EvidenceUpload(p.getSubmittedFileName(), is.readAllBytes()));
                                }
                            }
                        }
                    } else {
                        Map<String, Object> body = readJsonMap(req);
                        maDK = nullableLongVal(body, "maDK_KQHT");
                        maSV = str(body, "maSV");
                        maLHP = str(body, "maLHP");
                        loaiDiemSua = str(body, "loaiDiemSua");
                        diemDeXuat = decimalVal(body, "diemDeXuat");
                        lyDoSuaDiem = str(body, "lyDoSuaDiem", "lyDo");
                        maDonPK = nullableIntVal(body, "maDonPK");

                        Object filesB64Obj = body.get("filesBase64");
                        if (filesB64Obj instanceof List<?>) {
                            for (Object o : (List<?>) filesB64Obj) {
                                if (o instanceof Map<?, ?>) {
                                    Map<String, Object> fm = (Map<String, Object>) o;
                                    String fn = str(fm, "fileName", "name");
                                    byte[] raw = decodeBase64File(str(fm, "base64", "content"), fn == null ? "file" : fn);
                                    if (raw != null && raw.length > 0) {
                                        uploads.add(new AppealAndApprovalService.EvidenceUpload(fn, raw));
                                    }
                                }
                            }
                        }
                        List<String> fns = stringList(body, "fileNames", "files");
                        if (fns != null) fallbackFileNames.addAll(fns);
                    }

                    Map<String, Object> created = AppealAndApprovalService.getInstance().createGradeUnlockRequest(
                            actor, maDK, maSV, maLHP, loaiDiemSua, diemDeXuat, lyDoSuaDiem, maDonPK,
                            uploads, fallbackFileNames);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, created,
                            "Đã lập Tờ trình Mở khóa Sửa điểm (Chờ Trưởng P.ĐT phê duyệt bất kiêm nhiệm – BR-15).");
                    return;
                }
            }

            if ("/api/v1/approvals".equals(sp)) {
                // API-077: POST /api/v1/approvals/{maToTrinh}/decide (Unified SoD Decision Engine - SSD-03)
                // Also admit proposal creators so self-approval attempts strictly return 403 ERR-RBAC-002 (AC-15 / BR-15).
                if (segs.size() == 2 && "decide".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal approver = AuthAndRbacFilter.requireAnyPermission(req,
                            "SV_STATUS_APPROVE", "LHP_CANCEL_APPROVE", "GRADE_UNLOCK_APPROVE",
                            "ACAD_EVAL_TPDT_APPROVE", "ACAD_EVAL_BGH_DECIDE",
                            "SV_STATUS_REQUEST", "LHP_CANCEL_REQUEST", "GRADE_UNLOCK_REQUEST",
                            "ACAD_EVAL_RUN", "GRAD_EVAL_RUN");
                    int maToTrinh = parseIntId(segs.get(0), "maToTrinh");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> decided = AppealAndApprovalService.getInstance().decideApproval(
                            approver, maToTrinh,
                            str(body, "action", "decision"),
                            str(body, "soQuyetDinh"),
                            str(body, "ghiChu", "yKien", "lyDo")
                    );
                    writeSuccess(resp, decided,
                            "Đã xử lý phê duyệt tờ trình bất kiêm nhiệm thành công và ghi nhật ký kiểm toán AUDIT_LOG.");
                    return;
                }
            }
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Dữ liệu số trong yêu cầu không hợp lệ.");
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

        // API-088: PATCH /api/v1/grade-appeals/{maDonPK} or PATCH /api/v1/grade-appeals
        if ("/api/v1/grade-appeals".equals(sp) && segs.size() <= 1) {
            try {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "APPEAL_PROCESS");
                Map<String, Object> body = readJsonMap(req);
                int maDonPK = segs.size() == 1
                        ? parseIntId(segs.get(0), "maDonPK")
                        : requireInt(nullableIntVal(body, "maDonPK"), "maDonPK");

                Map<String, Object> updated = AppealAndApprovalService.getInstance().processAppeal(
                        actor, maDonPK,
                        str(body, "maGVChamPK"),
                        decimalVal(body, "diemMoi"),
                        str(body, "ghiChuKetQua", "ghiChu")
                );
                boolean needProposal = Boolean.TRUE.equals(updated.get("requiresUnlockProposal"));
                writeSuccess(resp, updated, needProposal
                        ? "Điểm phúc khảo có thay đổi — bắt buộc lập Tờ trình Mở khóa Sửa điểm (API-089) để Trưởng P.ĐT duyệt bất kiêm nhiệm."
                        : "Đã cập nhật kết quả chấm phúc khảo thành công.");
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

    private static int parseIntId(String raw, String field) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tham số [" + field + "] không hợp lệ.");
        }
    }

    private static int requireInt(Integer v, String field) {
        if (v == null) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu trường bắt buộc [" + field + "].");
        }
        return v;
    }
}
