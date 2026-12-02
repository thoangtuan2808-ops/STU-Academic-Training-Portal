package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.AuditAndBackupService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Audit Log (Read-only Append-only) & SQL Server Backup Servlet (UC-06 | API-018, API-019):
 * - GET  /api/v1/admin/audit-logs              (API-018, requires AUDIT_VIEW)
 * - GET  /api/v1/admin/backups                 (API-019, requires BACKUP_MANAGE)
 * - POST /api/v1/admin/backups                 (API-019, requires BACKUP_MANAGE)
 * - POST /api/v1/admin/backups/{id}/restore    (DR restore verification, requires BACKUP_MANAGE)
 */
@WebServlet(
        name = "AuditAndBackupServlet",
        urlPatterns = {
                "/api/v1/admin/audit-logs",
                "/api/v1/admin/audit-logs/*",
                "/api/v1/admin/backups",
                "/api/v1/admin/backups/*"
        }
)
public class AuditAndBackupServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String servletPath = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            // API-018: GET /api/v1/admin/audit-logs
            if ("/api/v1/admin/audit-logs".equals(servletPath) && segs.isEmpty()) {
                AuthAndRbacFilter.requirePermission(req, "AUDIT_VIEW");
                ValidationUtil.PageRequest pageReq = ValidationUtil.parsePagination(
                        req.getParameter("page"), req.getParameter("pageSize"),
                        req.getParameter("keyword"), req.getParameter("sortDir")
                );
                Map<String, Object> result = AuditAndBackupService.getInstance().searchAuditLogs(
                        req.getParameter("fromDate"),
                        req.getParameter("toDate"),
                        req.getParameter("loaiNghiepVu"),
                        req.getParameter("tenBang"),
                        req.getParameter("nguoiThucHien"),
                        req.getParameter("maBanGhi"),
                        pageReq
                );
                writeSuccess(resp, result, "Tra cứu nhật ký kiểm toán (AUDIT_LOG) thành công.");
                return;
            }

            // API-019: GET /api/v1/admin/backups
            if ("/api/v1/admin/backups".equals(servletPath) && segs.isEmpty()) {
                AuthAndRbacFilter.requirePermission(req, "BACKUP_MANAGE");
                List<Map<String, Object>> backups = AuditAndBackupService.getInstance().listBackups();
                writeSuccess(resp, backups, "Tải danh sách bản sao lưu CSDL thành công.");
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
        String servletPath = req.getServletPath();
        List<String> segs = getPathSegments(req);

        if ("/api/v1/admin/audit-logs".equals(servletPath)) {
            throw AppException.of(ErrorCodes.ERR_DATA_002,
                    "AUDIT_LOG là nhật ký kiểm toán chỉ đọc từ API; không cho phép thêm/sửa/xóa thủ công.");
        }

        try {
            // API-019: POST /api/v1/admin/backups
            if ("/api/v1/admin/backups".equals(servletPath) && segs.isEmpty()) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "BACKUP_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                String backupType = str(body, "backupType", "loaiSaoLuu");
                Map<String, Object> created = AuditAndBackupService.getInstance().createBackup(actor, backupType);
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Tạo bản sao lưu cơ sở dữ liệu thành công.");
                return;
            }

            // POST /api/v1/admin/backups/{id}/restore
            if ("/api/v1/admin/backups".equals(servletPath) && segs.size() == 2
                    && "restore".equalsIgnoreCase(segs.get(1))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "BACKUP_MANAGE");
                long id;
                try {
                    id = Long.parseLong(segs.get(0));
                } catch (NumberFormatException ex) {
                    throw AppException.of(ErrorCodes.ERR_VAL_001, "Mã bản sao lưu không hợp lệ.");
                }
                Map<String, Object> res = AuditAndBackupService.getInstance().verifyAndLogRestore(actor, id);
                writeSuccess(resp, res, "Đã kiểm tra toàn vẹn & ghi nhận yêu cầu phục hồi bản sao lưu.");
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
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) {
        throw AppException.of(ErrorCodes.ERR_DATA_002,
                "Không được phép chỉnh sửa nhật ký kiểm toán AUDIT_LOG hoặc bản sao lưu bất biến.");
    }

    @Override
    protected void doPatch(HttpServletRequest req, HttpServletResponse resp) {
        throw AppException.of(ErrorCodes.ERR_DATA_002,
                "Không được phép chỉnh sửa nhật ký kiểm toán AUDIT_LOG hoặc bản sao lưu bất biến.");
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) {
        throw AppException.of(ErrorCodes.ERR_DATA_002,
                "Nghiêm cấm xóa nhật ký kiểm toán AUDIT_LOG hoặc bản sao lưu (NFR-06, BR-22).");
    }
}
