package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.MigrationService;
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
 * 6-Step Go-live Migration Servlet (UC-07 | API-020 through API-022):
 * - GET  /api/v1/migration/status               (Migration progress & lock flag)
 * - POST /api/v1/migration/step/{1..6}/import   (API-020: Partial Commit .xlsx, step-order lock)
 * - POST /api/v1/migration/recalculate-cpa      (API-021: BR-14 CPA & earned credits recalculation)
 * - POST /api/v1/migration/approve              (TP.ĐT sign-off before permanent lock)
 * - POST /api/v1/migration/lock                 (API-022: IT permanent lock -> ERR-MIG-001 afterwards)
 */
@WebServlet(name = "MigrationServlet", urlPatterns = {"/api/v1/migration/*"})
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 22L * 1024 * 1024,
        maxRequestSize = 25L * 1024 * 1024
)
public class MigrationServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        if (segs.size() == 1 && "status".equalsIgnoreCase(segs.get(0))) {
            try {
                AuthAndRbacFilter.requireAnyPermission(req, "MIG_IMPORT", "MIG_APPROVE", "MIG_LOCK", "AUDIT_VIEW");
                Map<String, Object> status = MigrationService.getInstance().getMigrationStatus();
                writeSuccess(resp, status, "Tải trạng thái chuyển đổi dữ liệu 6 bước Go-live thành công.");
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
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        List<String> segs = getPathSegments(req);
        try {
            // API-020: POST /api/v1/migration/step/{1..6}/import
            if (segs.size() == 3 && "step".equalsIgnoreCase(segs.get(0)) && "import".equalsIgnoreCase(segs.get(2))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MIG_IMPORT");
                int stepNumber;
                try {
                    stepNumber = Integer.parseInt(segs.get(1));
                } catch (NumberFormatException ex) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Số bước Migration phải là số nguyên từ 1 đến 6.");
                }

                Map<String, Object> result;
                if (isMultipart(req)) {
                    String nienKhoa = readPartText(req, "nienKhoa");
                    Part filePart = findFilePart(req, "excelFile", "file", "xlsxFile");
                    if (filePart == null) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001,
                                "Vui lòng đính kèm tệp Excel (.xlsx) cho Migration Bước " + stepNumber + ".");
                    }
                    byte[] bytes;
                    try (InputStream is = filePart.getInputStream()) {
                        bytes = is.readAllBytes();
                    }
                    result = MigrationService.getInstance().importStepExcel(
                            actor, stepNumber, nienKhoa, filePart.getSubmittedFileName(), bytes
                    );
                } else {
                    Map<String, Object> body = readJsonMap(req);
                    String nienKhoa = str(body, "nienKhoa");
                    String fileName = str(body, "fileName");
                    int rowCount = body.get("rowCount") instanceof Number ? ((Number) body.get("rowCount")).intValue() : 0;
                    result = MigrationService.getInstance().recordStepImportMetadata(
                            actor, stepNumber, nienKhoa, fileName, rowCount
                    );
                }
                writeSuccess(resp, result, "Hoàn tất nạp dữ liệu Migration Bước " + stepNumber + ".");
                return;
            }

            // API-021: POST /api/v1/migration/recalculate-cpa
            if (segs.size() == 1 && "recalculate-cpa".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal actor = AuthAndRbacFilter.requireAnyPermission(req, "MIG_IMPORT", "MIG_APPROVE");
                Map<String, Object> summary = MigrationService.getInstance().recalculateCpa(actor);
                writeSuccess(resp, summary, "Đã tính lại CPA toàn khóa và Tín chỉ tích lũy theo BR-14 thành công.");
                return;
            }

            // POST /api/v1/migration/approve (TP.ĐT sign-off)
            if (segs.size() == 1 && "approve".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MIG_APPROVE");
                Map<String, Object> body = readJsonMap(req);
                String soBienBan = str(body, "soBienBanNghiemThu", "soBienBan");
                Map<String, Object> res = MigrationService.getInstance().approveMigration(actor, soBienBan);
                writeSuccess(resp, res, "Trưởng Phòng Đào tạo đã xác nhận nghiệm thu chuyển đổi dữ liệu.");
                return;
            }

            // API-022: POST /api/v1/migration/lock
            if (segs.size() == 1 && "lock".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "MIG_LOCK");
                Map<String, Object> body = readJsonMap(req);
                String soBienBan = str(body, "soBienBanNghiemThu", "soBienBan");
                Map<String, Object> res = MigrationService.getInstance().lockMigrationPermanently(actor, soBienBan);
                writeSuccess(resp, res, "Đã khóa vĩnh viễn công cụ chuyển đổi dữ liệu Go-live (BR-25).");
                return;
            }
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }
}
