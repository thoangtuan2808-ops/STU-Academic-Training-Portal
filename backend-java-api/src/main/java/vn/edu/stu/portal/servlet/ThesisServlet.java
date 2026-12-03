package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.ThesisService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Module 7 Part D Servlet: Independent Thesis Batches (DotSo 1..12, T5/T11),
 * Topic/Committee Assignment (CoDatTienTN == 1), Advisor Defense Eligibility,
 * and 3-Component Grading + Defense Lock -> Atomic CPA Recalculation (UC-42 | API-100..103):
 * - GET/POST/PUT/PATCH /api/v1/theses/batches[/{maKhoaLuan}]                     (API-100)
 * - GET/POST           /api/v1/theses/registrations                              (API-101)
 * - GET                /api/v1/theses/supervisions/me                            (Portal 1 GVHD supervisions)
 * - PATCH              /api/v1/theses/registrations/{id}/defense-eligibility     (API-102)
 * - PUT                /api/v1/theses/registrations/{id}/grades                  (API-103)
 */
@WebServlet(
        name = "ThesisServlet",
        urlPatterns = {
                "/api/v1/theses",
                "/api/v1/theses/*"
        }
)
public class ThesisServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        try {
            // API-100: GET /api/v1/theses/batches
            if (segs.size() == 1 && "batches".equalsIgnoreCase(segs.get(0))) {
                AuthAndRbacFilter.requireAnyPermission(req,
                        "THESIS_MANAGE", "THESIS_GV_GRADE", "GRAD_EVAL_RUN",
                        "SV_PROFILE_SELF_VIEW", "MASTER_VIEW", "DASHBOARD_BI_VIEW");
                Integer nam = parseOptionalInt(req.getParameter("namToChuc"));
                List<Map<String, Object>> list = ThesisService.getInstance()
                        .listBatches(nam, req.getParameter("trangThaiDot"));
                writeSuccess(resp, list, "Tải danh sách Đợt Khóa luận Tốt nghiệp (độc lập học kỳ) thành công.");
                return;
            }

            // Portal 1 GVHD supervisions: GET /api/v1/theses/supervisions/me
            if (segs.size() == 2 && "supervisions".equalsIgnoreCase(segs.get(0)) && "me".equalsIgnoreCase(segs.get(1))) {
                AuthPrincipal lecturer = AuthAndRbacFilter.requirePermission(req, "THESIS_GV_GRADE");
                List<Map<String, Object>> list = ThesisService.getInstance().listMySupervisions(lecturer);
                writeSuccess(resp, list, "Tải danh sách hướng dẫn Khóa luận Tốt nghiệp thành công.");
                return;
            }

            // API-101: GET /api/v1/theses/registrations
            if (segs.size() == 1 && "registrations".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                        "THESIS_MANAGE", "THESIS_GV_GRADE", "GRAD_EVAL_RUN",
                        "SV_PROFILE_SELF_VIEW", "ACAD_EVAL_TPDT_APPROVE", "ACAD_EVAL_BGH_DECIDE", "DASHBOARD_BI_VIEW");
                Integer maKL = parseOptionalInt(req.getParameter("maKhoaLuan"));
                List<Map<String, Object>> list = ThesisService.getInstance().listRegistrations(
                        principal, maKL, req.getParameter("maKhoa"), req.getParameter("maSV")
                );
                writeSuccess(resp, list, "Tải danh sách đăng ký Khóa luận Tốt nghiệp thành công.");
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
            // API-100: POST /api/v1/theses/batches
            if (segs.size() == 1 && "batches".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "THESIS_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> created = ThesisService.getInstance().createBatch(
                        actor,
                        nullableIntVal(body, "namToChuc"),
                        nullableIntVal(body, "dotSo"),
                        str(body, "ngayMoMacDinh"),
                        str(body, "dotMoKhoaLuan", "tenDot"),
                        str(body, "ngayMoDKDeTai", "ngayMoDK"),
                        str(body, "hanNopLV", "hanNopLuanVan", "hanNop"),
                        str(body, "ngayBaoVeDuKien", "ngayBaoVe"),
                        str(body, "trangThaiDot", "trangThai")
                );
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created,
                        "Khởi tạo Đợt Khóa luận Tốt nghiệp độc lập học kỳ thành công.");
                return;
            }

            // API-101: POST /api/v1/theses/registrations
            if (segs.size() == 1 && "registrations".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "THESIS_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> created = ThesisService.getInstance().assignThesisTopic(
                        actor,
                        nullableIntVal(body, "maKhoaLuan"),
                        str(body, "maSV"),
                        str(body, "tenDeTai"),
                        str(body, "maGVHuongDan", "gvhd"),
                        str(body, "maGVPhanBien", "gvpb"),
                        str(body, "thongTinHoiDong", "hoiDong"),
                        nullableLongVal(body, "maDK_KQHT")
                );
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created,
                        "Phân công đề tài, GVHD, GVPB và Hội đồng Khóa luận thành công.");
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
        try {
            // API-100: PUT /api/v1/theses/batches/{maKhoaLuan}
            if (segs.size() == 2 && "batches".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "THESIS_MANAGE");
                int maKL = parseIntId(segs.get(1), "maKhoaLuan");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> updated = ThesisService.getInstance().updateBatch(
                        actor, maKL,
                        str(body, "dotMoKhoaLuan", "tenDot"),
                        str(body, "ngayMoDKDeTai", "ngayMoDK"),
                        str(body, "hanNopLV", "hanNopLuanVan", "hanNop"),
                        str(body, "ngayBaoVeDuKien", "ngayBaoVe"),
                        str(body, "trangThaiDot", "trangThai")
                );
                writeSuccess(resp, updated, "Cập nhật Đợt Khóa luận Tốt nghiệp thành công.");
                return;
            }

            // API-103: PUT /api/v1/theses/registrations/{id}/grades
            if (segs.size() == 3 && "registrations".equalsIgnoreCase(segs.get(0)) && "grades".equalsIgnoreCase(segs.get(2))) {
                AuthPrincipal actor = AuthAndRbacFilter.requireAnyPermission(req, "THESIS_GV_GRADE", "THESIS_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                boolean lockNow = boolVal(body, false, "lockNow", "khoaSo", "lockDefense");
                Map<String, Object> updated = ThesisService.getInstance().gradeAndOptionalLockThesis(
                        actor, segs.get(1),
                        nullableIntVal(body, "maKhoaLuan"),
                        str(body, "maSV"),
                        decimalVal(body, "diemGVHuongDan", "diemGVHD"),
                        decimalVal(body, "diemGVPhanBien", "diemGVPB"),
                        decimalVal(body, "diemHoiDongBV", "diemHoiDong", "diemHD"),
                        nullableIntVal(body, "tyTrongGVHD", "wGVHD"),
                        nullableIntVal(body, "tyTrongGVPB", "wGVPB"),
                        nullableIntVal(body, "tyTrongHoiDong", "wHD"),
                        lockNow
                );
                writeSuccess(resp, updated, lockNow
                        ? "Đã chấm 3 đầu điểm, khóa sổ bảo vệ Khóa luận và tính lại TinChiTichLuy / CPA toàn khóa thành công."
                        : "Đã lưu 3 đầu điểm Khóa luận thành công.");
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
        List<String> segs = getPathSegments(req);
        try {
            // API-100: PATCH /api/v1/theses/batches/{maKhoaLuan}
            if (segs.size() == 2 && "batches".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "THESIS_MANAGE");
                int maKL = parseIntId(segs.get(1), "maKhoaLuan");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> updated = ThesisService.getInstance().updateBatch(
                        actor, maKL,
                        str(body, "dotMoKhoaLuan", "tenDot"),
                        str(body, "ngayMoDKDeTai", "ngayMoDK"),
                        str(body, "hanNopLV", "hanNopLuanVan", "hanNop"),
                        str(body, "ngayBaoVeDuKien", "ngayBaoVe"),
                        str(body, "trangThaiDot", "trangThai")
                );
                writeSuccess(resp, updated, "Cập nhật trạng thái Đợt Khóa luận thành công.");
                return;
            }

            // API-102: PATCH /api/v1/theses/registrations/{id}/defense-eligibility
            if (segs.size() == 3 && "registrations".equalsIgnoreCase(segs.get(0))
                    && "defense-eligibility".equalsIgnoreCase(segs.get(2))) {
                AuthPrincipal lecturer = AuthAndRbacFilter.requirePermission(req, "THESIS_GV_GRADE");
                Map<String, Object> body = readJsonMap(req);
                Boolean allow = null;
                if (body.containsKey("coChoPhepBaoVe")) {
                    allow = boolVal(body, false, "coChoPhepBaoVe");
                }
                Map<String, Object> updated = ThesisService.getInstance().decideDefenseEligibility(
                        lecturer, segs.get(1),
                        nullableIntVal(body, "maKhoaLuan"),
                        str(body, "maSV"),
                        allow,
                        str(body, "nhanXetTienDo", "nhanXet")
                );
                writeSuccess(resp, updated, Boolean.TRUE.equals(allow)
                        ? "GVHD đã xác nhận sinh viên Đủ điều kiện bảo vệ Khóa luận."
                        : "GVHD đánh dấu Không được bảo vệ (tự động gán 0.0 / F – SV đăng ký lại đợt tiếp theo).");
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

    private static Integer parseOptionalInt(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tham số số nguyên không hợp lệ: " + raw);
        }
    }
}
