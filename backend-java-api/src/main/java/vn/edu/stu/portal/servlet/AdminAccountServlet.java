package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.common.ValidationUtil;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.AdminAccountService;
import vn.edu.stu.portal.service.RbacService;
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
 * Staff & Account Provisioning Servlet (UC-03 | API-007..010, plus API-013 account-role delegation & Portal 2 overview):
 * - GET/POST/PUT /api/v1/admin/staff (and PUT /api/v1/admin/staff/{maCBNV})   (API-007)
 * - POST         /api/v1/admin/staff/import                                    (API-008)
 * - POST         /api/v1/admin/accounts/provision-requests                     (API-009a)
 * - POST         /api/v1/admin/accounts/bulk-provision                         (API-009b)
 * - PATCH        /api/v1/admin/accounts/{maTK}/status                          (API-010)
 * - PUT          /api/v1/admin/accounts/{maTK}/roles                           (API-013 -> delegates to RbacService)
 * - GET          /api/v1/admin/overview                                        (Portal 2 SystemAdmin overview)
 */
@WebServlet(
        name = "AdminAccountServlet",
        urlPatterns = {
                "/api/v1/admin/staff",
                "/api/v1/admin/staff/*",
                "/api/v1/admin/accounts/*",
                "/api/v1/admin/overview"
        }
)
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 10L * 1024 * 1024,
        maxRequestSize = 15L * 1024 * 1024
)
public class AdminAccountServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String servletPath = req.getServletPath();
        try {
            if ("/api/v1/admin/overview".equals(servletPath)) {
                AuthAndRbacFilter.requireAnyPermission(req,
                        "USER_CBNV_MANAGE", "USER_BULK_CREATE", "RBAC_ROLE_MANAGE",
                        "AUDIT_VIEW", "BACKUP_MANAGE", "MIG_IMPORT", "MIG_APPROVE", "MIG_LOCK");
                Map<String, Object> vm = AdminAccountService.getInstance()
                        .getSystemAdminOverview(req.getParameter("keyword"), req.getParameter("action"));
                writeSuccess(resp, vm, "Tải dữ liệu quản trị hệ thống thành công.");
                return;
            }

            if ("/api/v1/admin/staff".equals(servletPath)) {
                AuthAndRbacFilter.requirePermission(req, "USER_CBNV_MANAGE");
                ValidationUtil.PageRequest pageReq = ValidationUtil.parsePagination(
                        req.getParameter("page"), req.getParameter("pageSize"),
                        req.getParameter("keyword"), req.getParameter("sortDir")
                );
                Map<String, Object> data = AdminAccountService.getInstance()
                        .listStaff(pageReq, req.getParameter("trangThaiCongTac"));
                writeSuccess(resp, data, "Tải danh sách cán bộ nhân viên thành công.");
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
        String servletPath = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            // API-007: POST /api/v1/admin/staff
            if ("/api/v1/admin/staff".equals(servletPath) && segs.isEmpty()) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "USER_CBNV_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> created = AdminAccountService.getInstance().createStaff(
                        actor,
                        str(body, "maCBNV", "maTaiKhoan"),
                        str(body, "hoTen"),
                        str(body, "emailTruong", "email"),
                        str(body, "phongBan"),
                        str(body, "chucDanh"),
                        str(body, "maRole", "role"),
                        str(body, "maKhoa")
                );
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Tạo tài khoản cán bộ nhân viên thành công.");
                return;
            }

            // API-008: POST /api/v1/admin/staff/import
            if ("/api/v1/admin/staff".equals(servletPath) && segs.size() == 1 && "import".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "USER_CBNV_MANAGE");
                Map<String, Object> result;
                if (isMultipart(req)) {
                    Part filePart = findFilePart(req, "excelFile", "file", "xlsxFile");
                    if (filePart == null) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001, "Vui lòng đính kèm tệp Excel (.xlsx) danh sách CBNV.");
                    }
                    byte[] bytes;
                    try (InputStream is = filePart.getInputStream()) {
                        bytes = is.readAllBytes();
                    }
                    result = AdminAccountService.getInstance().importStaffExcel(actor, filePart.getSubmittedFileName(), bytes);
                } else {
                    Map<String, Object> body = readJsonMap(req);
                    String fileName = str(body, "fileName");
                    List<Map<String, Object>> rows = (List<Map<String, Object>>) body.get("rows");
                    result = AdminAccountService.getInstance().importStaffRowsPartialCommit(actor, fileName, rows);
                }
                writeSuccess(resp, result, String.valueOf(result.getOrDefault("summaryMessage", "Import Excel danh sách CBNV hoàn tất (Partial Commit).")));
                
                return;
            }

            // API-009a: POST /api/v1/admin/accounts/provision-requests
            if ("/api/v1/admin/accounts".equals(servletPath) && segs.size() == 1
                    && "provision-requests".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal actor = AuthAndRbacFilter.requireAnyPermission(req,
                        "SV_PROFILE_MANAGE", "GV_PROFILE_MANAGE", "USER_BULK_CREATE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> res = AdminAccountService.getInstance().createProvisionRequest(
                        actor, str(body, "doiTuong"), str(body, "ghiChu", "lyDo")
                );
                writeSuccess(resp, HttpServletResponse.SC_CREATED, res,
                        "Đã gửi yêu cầu cấp tài khoản (YEU_CAU_CAP_TK) sang Trung tâm CNTT.");
                return;
            }

            // API-009b: POST /api/v1/admin/accounts/bulk-provision
            if ("/api/v1/admin/accounts".equals(servletPath) && segs.size() == 1
                    && "bulk-provision".equalsIgnoreCase(segs.get(0))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "USER_BULK_CREATE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> res = AdminAccountService.getInstance().bulkProvisionAccounts(
                        actor, str(body, "doiTuongFilter", "doiTuong"), stringList(body, "maTaiKhoanList", "accounts")
                );
                writeSuccess(resp, res, "Đã kích hoạt hàng loạt tài khoản thành công.");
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
        String servletPath = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            // API-007: PUT /api/v1/admin/staff or PUT /api/v1/admin/staff/{maCBNV}
            if ("/api/v1/admin/staff".equals(servletPath) && segs.size() <= 1) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "USER_CBNV_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                String maCBNV = segs.size() == 1 ? segs.get(0) : str(body, "maCBNV", "maTaiKhoan");
                Map<String, Object> updated = AdminAccountService.getInstance().updateStaff(
                        actor, maCBNV, str(body, "hoTen"), str(body, "emailTruong", "email"),
                        str(body, "phongBan"), str(body, "chucDanh"), str(body, "maKhoa"), str(body, "lyDo")
                );
                writeSuccess(resp, updated, "Cập nhật thông tin cán bộ nhân viên thành công.");
                return;
            }

            // API-013: PUT /api/v1/admin/accounts/{maTK}/roles (delegated cleanly to RbacService)
            if ("/api/v1/admin/accounts".equals(servletPath) && segs.size() == 2
                    && "roles".equalsIgnoreCase(segs.get(1))) {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "RBAC_ROLE_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                List<String> roles = stringList(body, "maRoleList", "roles");
                Map<String, Object> updated = RbacService.getInstance().updateAccountRoles(actor, segs.get(0), roles);
                writeSuccess(resp, updated, "Cập nhật đa vai trò kiêm nhiệm cho tài khoản thành công.");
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
        String servletPath = req.getServletPath();
        List<String> segs = getPathSegments(req);

        // API-010: PATCH /api/v1/admin/accounts/{maTK}/status
        if ("/api/v1/admin/accounts".equals(servletPath) && segs.size() == 2
                && "status".equalsIgnoreCase(segs.get(1))) {
            try {
                AuthPrincipal actor = AuthAndRbacFilter.requireAnyPermission(req, "USER_CBNV_MANAGE", "USER_BULK_CREATE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> updated = AdminAccountService.getInstance().toggleOrSetAccountStatus(
                        actor, segs.get(0), str(body, "trangThaiTK", "status"), str(body, "lyDo")
                );
                writeSuccess(resp, updated, "Cập nhật trạng thái tài khoản thành công.");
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
        // BR-22: Strictly forbid hard deletion of staff or accounts
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }
}
