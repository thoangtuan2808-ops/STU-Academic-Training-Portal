package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.GraduationService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

/**
 * Module 7 Part E Servlet: 4-Condition Dynamic Graduation Batch Evaluation & Student Graduation Progress
 * (UC-43 | API-104..105 | BR-21, BR-24, NFR-05):
 * - GET  /api/v1/graduations/overview                           (Portal 2 Graduation/Thesis/Cert/Eval overview)
 * - POST /api/v1/graduations/batches/{maDotXetTN}/run           (API-104: Run 4-condition batch + TO_TRINH)
 * - POST /api/v1/graduations/batches/{maDotXetTN}/submit        (Portal 2 submit 4/4 eligible to TP.ĐT -> BGH)
 * - GET  /api/v1/students/me/graduation-progress                (API-105: 4 progress bars matching FRS v1.2 sample)
 */
@WebServlet(
        name = "GraduationServlet",
        urlPatterns = {
                "/api/v1/graduations",
                "/api/v1/graduations/*",
                "/api/v1/students/me/graduation-progress"
        }
)
public class GraduationServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            // API-105: GET /api/v1/students/me/graduation-progress (exact match overrides /api/v1/students/*)
            if ("/api/v1/students/me/graduation-progress".equals(sp)) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                        "SV_PROFILE_SELF_VIEW", "CERT_SUBMIT_SELF");
                Map<String, Object> progress = GraduationService.getInstance().getMyGraduationProgress(principal);
                writeSuccess(resp, progress, "Tải tiến độ xét tốt nghiệp thành công.");
                return;
            }

            // Portal 2 overview: GET /api/v1/graduations/overview
            if ("/api/v1/graduations".equals(sp) && (segs.isEmpty()
                    || (segs.size() == 1 && "overview".equalsIgnoreCase(segs.get(0))))) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                        "GRAD_EVAL_RUN", "THESIS_MANAGE", "CERT_VERIFY_ISSUE", "ACAD_EVAL_RUN",
                        "ACAD_EVAL_TPDT_APPROVE", "ACAD_EVAL_BGH_DECIDE", "DASHBOARD_BI_VIEW", "AUDIT_VIEW");
                Integer nam = parseOptionalInt(req.getParameter("namXetTN"));
                Map<String, Object> vm = GraduationService.getInstance()
                        .getGraduationOverview(principal, nam, req.getParameter("maDotXetTN"));
                writeSuccess(resp, vm, "Tải tổng quan Xét tốt nghiệp, Khóa luận, Chứng chỉ và Học vụ thành công.");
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
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            if ("/api/v1/graduations".equals(sp) && segs.size() == 3 && "batches".equalsIgnoreCase(segs.get(0))) {
                String maDotXetTN = segs.get(1);
                String action = segs.get(2);

                // API-104: POST /api/v1/graduations/batches/{maDotXetTN}/run
                if ("run".equalsIgnoreCase(action)) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "GRAD_EVAL_RUN");
                    Map<String, Object> body = readOptionalJsonMap(req);
                    Integer namXetTN = nullableIntVal(body, "namXetTN");
                    boolean createApproval = boolVal(body, true, "createApproval");

                    Map<String, Object> result = GraduationService.getInstance()
                            .runGraduationBatch(actor, maDotXetTN, namXetTN, createApproval);
                    writeSuccess(resp, result,
                            "Chạy xét công nhận tốt nghiệp 4 điều kiện cho đợt [" + maDotXetTN + "] thành công.");
                    return;
                }

                // Portal 2 explicit submit: POST /api/v1/graduations/batches/{maDotXetTN}/submit
                if ("submit".equalsIgnoreCase(action)) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "GRAD_EVAL_RUN");
                    Map<String, Object> body = readOptionalJsonMap(req);
                    Integer namXetTN = nullableIntVal(body, "namXetTN");
                    Map<String, Object> proposal = GraduationService.getInstance()
                            .submitGraduationProposal(actor, maDotXetTN, namXetTN);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, proposal,
                            "Đã lập và gửi Tờ trình Xét Công nhận Tốt nghiệp trình TP.ĐT & BGH.");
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
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) {
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }

    private Map<String, Object> readOptionalJsonMap(HttpServletRequest req) throws IOException {
        try (InputStream is = req.getInputStream()) {
            byte[] bytes = is.readAllBytes();
            if (bytes.length == 0) return Map.of();
            return JsonUtil.fromJsonToMap(new ByteArrayInputStream(bytes));
        }
    }

    private static Integer parseOptionalInt(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tham số năm xét tốt nghiệp không hợp lệ.");
        }
    }
}
