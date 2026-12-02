package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.RbacService;
import vn.edu.stu.portal.web.BaseApiServlet;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Dynamic RBAC Roles & Permissions Servlet (UC-04 | API-011, API-012):
 * - GET   /api/v1/admin/roles                       (API-011)
 * - POST  /api/v1/admin/roles                       (API-011)
 * - PUT   /api/v1/admin/roles[/{maRole}]            (API-011)
 * - PATCH /api/v1/admin/roles/{maRole}/status       (API-011 soft toggle)
 * - PUT   /api/v1/admin/roles/{maRole}/permissions  (API-012)
 * (Note: API-013 PUT /api/v1/admin/accounts/{maTK}/roles is routed via AdminAccountServlet -> RbacService)
 */
@WebServlet(name = "RbacServlet", urlPatterns = {"/api/v1/admin/roles", "/api/v1/admin/roles/*"})
public class RbacServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        if (segs.isEmpty()) {
            try {
                AuthAndRbacFilter.requirePermission(req, "RBAC_ROLE_MANAGE");
                Map<String, Object> data = RbacService.getInstance().listRolesAndPermissions();
                writeSuccess(resp, data, "Tải danh sách vai trò và ma trận 68 quyền hạn thành công.");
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
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        if (segs.isEmpty()) {
            try {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "RBAC_ROLE_MANAGE");
                Map<String, Object> body = readJsonMap(req);
                Map<String, Object> created = RbacService.getInstance().createRole(
                        actor,
                        str(body, "maRole"),
                        str(body, "tenVaiTro"),
                        str(body, "moTa"),
                        stringList(body, "maQuyenList", "permissions")
                );
                writeSuccess(resp, HttpServletResponse.SC_CREATED, created, "Tạo vai trò RBAC mới thành công.");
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
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        List<String> segs = getPathSegments(req);
        try {
            AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "RBAC_ROLE_MANAGE");
            Map<String, Object> body = readJsonMap(req);

            // API-012: PUT /api/v1/admin/roles/{maRole}/permissions
            if (segs.size() == 2 && "permissions".equalsIgnoreCase(segs.get(1))) {
                List<String> perms = stringList(body, "maQuyenList", "permissions");
                Map<String, Object> updated = RbacService.getInstance().updateRolePermissions(actor, segs.get(0), perms);
                writeSuccess(resp, updated, "Cập nhật danh sách quyền hạn cho vai trò thành công.");
                return;
            }

            // API-011: PUT /api/v1/admin/roles or PUT /api/v1/admin/roles/{maRole}
            if (segs.size() <= 1) {
                String maRole = segs.size() == 1 ? segs.get(0) : str(body, "maRole");
                Map<String, Object> updated = RbacService.getInstance().updateRole(
                        actor, maRole, str(body, "tenVaiTro"), str(body, "moTa"), str(body, "trangThai")
                );
                writeSuccess(resp, updated, "Cập nhật vai trò RBAC thành công.");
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
        if (segs.size() == 2 && "status".equalsIgnoreCase(segs.get(1))) {
            try {
                AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "RBAC_ROLE_MANAGE");
                Map<String, Object> updated = RbacService.getInstance().toggleRoleStatus(actor, segs.get(0));
                writeSuccess(resp, updated, "Cập nhật trạng thái vai trò thành công.");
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
        // BR-22: Hard delete of roles is forbidden
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }
}
