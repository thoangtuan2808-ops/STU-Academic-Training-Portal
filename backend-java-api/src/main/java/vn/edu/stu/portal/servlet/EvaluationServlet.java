package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.EvaluationService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Module 7 Part C Servlet: Automated Academic Warning, Dismissal, Scholarship (Main Semester only)
 * & Pre-Graduation (Independent of Semester, Dynamic CTK Thresholds) Engine (UC-41 | API-099):
 * - GET  /api/v1/evaluations/summary  (Overview summaries for Portal 2)
 * - POST /api/v1/evaluations/run      (API-099: Batch evaluation engine < 60s / 5,000 students + optional TO_TRINH)
 */
@WebServlet(
        name = "EvaluationServlet",
        urlPatterns = {
                "/api/v1/evaluations",
                "/api/v1/evaluations/*"
        }
)
public class EvaluationServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        try {
            if (segs.isEmpty() || (segs.size() == 1 && "summary".equalsIgnoreCase(segs.get(0)))) {
                AuthAndRbacFilter.requireAnyPermission(req,
                        "ACAD_EVAL_RUN", "ACAD_EVAL_TPDT_APPROVE", "ACAD_EVAL_BGH_DECIDE",
                        "GRAD_EVAL_RUN", "DASHBOARD_BI_VIEW", "AUDIT_VIEW");
                List<Map<String, Object>> summaries = EvaluationService.getInstance().getEvaluationSummaries();
                writeSuccess(resp, summaries, "Tải tổng hợp tiến trình xét Học vụ, Học bổng và Tiền tốt nghiệp thành công.");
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
        List<String> segs = getPathSegments(req);
        try {
            // API-099: POST /api/v1/evaluations/run
            if (segs.size() == 1 && "run".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "ACAD_EVAL_RUN");
                Map<String, Object> body = readJsonMap(req);
                String evalType = str(body, "evaluationType", "maLoai", "type");
                String maHocKy = str(body, "maHocKy");
                boolean createApproval = boolVal(body, true, "createApproval");

                Map<String, Object> result = EvaluationService.getInstance().runEvaluation(
                        actor, evalType, maHocKy, createApproval,
                        str(body, "tieuDe"), str(body, "lyDo")
                );
                Object scanned = result.get("totalScanned");
                Object matched = result.get("soLuongDat");
                Object elapsed = result.get("elapsedMs");
                Object propObj = result.get("proposal");
                String propNote = (propObj instanceof Map<?, ?> && ((Map<?, ?>) propObj).get("maToTrinh") != null)
                        ? (" — Đã lập Tờ trình #" + ((Map<?, ?>) propObj).get("maToTrinh") + ".")
                        : ".";
                writeSuccess(resp, result,
                        "Quét [" + evalType + "] hoàn tất (" + scanned + " SV / " + elapsed + "ms): phát hiện "
                                + matched + " SV đạt điều kiện" + propNote);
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
