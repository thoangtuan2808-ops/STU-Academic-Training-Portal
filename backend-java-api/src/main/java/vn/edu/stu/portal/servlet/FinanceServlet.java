package vn.edu.stu.portal.servlet;

import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.security.AuthAndRbacFilter;
import vn.edu.stu.portal.security.AuthPrincipal;
import vn.edu.stu.portal.service.FinanceService;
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
import java.util.List;
import java.util.Map;

/**
 * Module 5 Servlet: Fee Config, BHYT/Policy Exemptions, Student Debts & Optional BHTN,
 * VietQR EMVCo 24h Working-Hours Queue & Reconciliation, Electronic Receipt PDF BM-FIN-01,
 * Refunds & Lecturer Payroll Export (UC-25..UC-30 | API-060..069, API-071..072):
 * - GET/PUT      /api/v1/finance/semesters/{maHK}/fee-config    (API-060)
 * - POST         /api/v1/health-insurance/me                    (API-061)
 * - POST         /api/v1/health-insurance/{maPhieu}/decide      (API-062)
 * - POST         /api/v1/finance/policy-exemptions              (API-063)
 * - GET          /api/v1/finance/me/debts                       (API-064)
 * - PATCH / PUT  /api/v1/finance/me/debts/{maCongNo}/bhtn       (API-064)
 * - POST         /api/v1/vietqr-transactions/generate           (API-065)
 * - POST         /api/v1/vietqr-transactions/{id}/receipt       (API-066)
 * - GET          /api/v1/finance/debts/{maCongNo}/receipt-pdf   (API-067)
 * - GET          /api/v1/vietqr-transactions/pending            (API-068)
 * - POST         /api/v1/vietqr-transactions/{id}/reconcile     (API-069)
 * - GET          /api/v1/finance/refunds                        (API-071)
 * - POST         /api/v1/finance/refunds/{id}/process           (API-071)
 * - GET          /api/v1/finance/payroll[/export]               (API-072)
 * - GET          /api/v1/finance/overview                       (Portal 2 overview)
 */
@WebServlet(
        name = "FinanceServlet",
        urlPatterns = {
                "/api/v1/finance",
                "/api/v1/finance/*",
                "/api/v1/vietqr-transactions",
                "/api/v1/vietqr-transactions/*",
                "/api/v1/health-insurance",
                "/api/v1/health-insurance/*"
        }
)
@MultipartConfig(
        fileSizeThreshold = 512 * 1024,
        maxFileSize = 6L * 1024 * 1024,
        maxRequestSize = 10L * 1024 * 1024
)
public class FinanceServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            if ("/api/v1/finance".equals(sp)) {
                // Portal 2 overview: GET /api/v1/finance/overview
                if (segs.size() == 1 && "overview".equalsIgnoreCase(segs.get(0))) {
                    AuthAndRbacFilter.requireAnyPermission(req,
                            "FIN_FEE_CONFIG", "FIN_VIETQR_RECONCILE", "FIN_REFUND_PROCESS",
                            "FIN_PAYROLL_SETTLE", "DASHBOARD_BI_VIEW", "AUDIT_VIEW");
                    Map<String, Object> vm = FinanceService.getInstance()
                            .getFinanceOverview(req.getParameter("maHocKy"), req.getParameter("maKhoa"));
                    writeSuccess(resp, vm, "Tải tổng quan tài chính – đối soát VietQR thành công.");
                    return;
                }

                // API-060: GET /api/v1/finance/semesters/{maHK}/fee-config
                if (segs.size() == 3 && "semesters".equalsIgnoreCase(segs.get(0)) && "fee-config".equalsIgnoreCase(segs.get(2))) {
                    AuthAndRbacFilter.requireAnyPermission(req,
                            "FIN_FEE_CONFIG", "FIN_VIETQR_RECONCILE", "FIN_PAYROLL_SETTLE", "MASTER_VIEW", "DASHBOARD_BI_VIEW");
                    Map<String, Object> cfg = FinanceService.getInstance().getFeeConfig(segs.get(1));
                    writeSuccess(resp, cfg, "Tải cấu hình biểu phí & định mức thù lao học kỳ thành công.");
                    return;
                }

                // API-064: GET /api/v1/finance/me/debts
                if (segs.size() == 2 && "me".equalsIgnoreCase(segs.get(0)) && "debts".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "FIN_DEBT_SELF_VIEW");
                    Map<String, Object> data = FinanceService.getInstance().getMyDebts(principal);
                    writeSuccess(resp, data, "Tải bảng kê công nợ và lịch sử giao dịch VietQR thành công.");
                    return;
                }

                // API-067: GET /api/v1/finance/debts/{maCongNo}/receipt-pdf
                if (segs.size() == 3 && "debts".equalsIgnoreCase(segs.get(0)) && "receipt-pdf".equalsIgnoreCase(segs.get(2))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                            "FIN_DEBT_SELF_VIEW", "FIN_VIETQR_RECONCILE", "FIN_REFUND_PROCESS", "AUDIT_VIEW");
                    long maCongNo = parseLongId(segs.get(1), "maCongNo");
                    FinanceService.ReceiptPdfDownload pdf = FinanceService.getInstance().getReceiptPdf(principal, maCongNo);
                    resp.setStatus(HttpServletResponse.SC_OK);
                    resp.setContentType("application/pdf");
                    resp.setContentLength(pdf.bytes.length);
                    resp.setHeader("Content-Disposition", "inline; filename=\"" + pdf.fileName + "\"");
                    resp.setHeader("X-Content-Type-Options", "nosniff");
                    resp.getOutputStream().write(pdf.bytes);
                    resp.getOutputStream().flush();
                    return;
                }

                // API-071: GET /api/v1/finance/refunds
                if (segs.size() == 1 && "refunds".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                            "FIN_REFUND_PROCESS", "FIN_DEBT_SELF_VIEW", "DASHBOARD_BI_VIEW", "AUDIT_VIEW");
                    List<Map<String, Object>> list = FinanceService.getInstance()
                            .listRefunds(principal, req.getParameter("maHocKy"), req.getParameter("trangThai"));
                    writeSuccess(resp, list, "Tải danh sách phiếu hoàn phí thành công.");
                    return;
                }

                // API-072: GET /api/v1/finance/payroll (JSON) & /api/v1/finance/payroll/export (.xlsx)
                if (segs.size() == 1 && "payroll".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                            "FIN_PAYROLL_SETTLE", "GV_PROFILE_SELF_VIEW", "DASHBOARD_BI_VIEW", "AUDIT_VIEW");
                    List<Map<String, Object>> rows = FinanceService.getInstance()
                            .getPayrollRows(principal, req.getParameter("maHocKy"), req.getParameter("maKhoa"));
                    writeSuccess(resp, rows, "Tổng hợp bảng quyết toán thù lao giảng viên thành công.");
                    return;
                }
                if (segs.size() == 2 && "payroll".equalsIgnoreCase(segs.get(0)) && "export".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requireAnyPermission(req,
                            "FIN_PAYROLL_SETTLE", "GV_PROFILE_SELF_VIEW", "DASHBOARD_BI_VIEW");
                    if ("json".equalsIgnoreCase(req.getParameter("format"))) {
                        List<Map<String, Object>> rows = FinanceService.getInstance()
                                .getPayrollRows(principal, req.getParameter("maHocKy"), req.getParameter("maKhoa"));
                        writeSuccess(resp, rows, "Tổng hợp bảng quyết toán thù lao giảng viên thành công.");
                        return;
                    }
                    String hk = req.getParameter("maHocKy");
                    byte[] xlsx = FinanceService.getInstance().exportPayrollXlsx(principal, hk, req.getParameter("maKhoa"));
                    String tag = (hk == null || hk.isBlank()) ? "HienHanh" : hk.trim().replaceAll("[^A-Za-z0-9_]", "");
                    resp.setStatus(HttpServletResponse.SC_OK);
                    resp.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                    resp.setContentLength(xlsx.length);
                    resp.setHeader("Content-Disposition", "attachment; filename=\"BangQuyetToanThuLao_" + tag + ".xlsx\"");
                    resp.setHeader("X-Content-Type-Options", "nosniff");
                    resp.getOutputStream().write(xlsx);
                    resp.getOutputStream().flush();
                    return;
                }
            }

            if ("/api/v1/vietqr-transactions".equals(sp)) {
                // API-068: GET /api/v1/vietqr-transactions/pending
                if (segs.size() == 1 && "pending".equalsIgnoreCase(segs.get(0))) {
                    AuthAndRbacFilter.requireAnyPermission(req, "FIN_VIETQR_RECONCILE", "DASHBOARD_BI_VIEW", "AUDIT_VIEW");
                    List<Map<String, Object>> queue = FinanceService.getInstance()
                            .listPendingVietQrQueue(req.getParameter("maHocKy"), req.getParameter("trangThai"));
                    writeSuccess(resp, queue, "Tải hàng đợi đối soát VietQR 24h làm việc hành chính thành công.");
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
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            if ("/api/v1/health-insurance".equals(sp)) {
                // API-061: POST /api/v1/health-insurance/me
                if (segs.size() == 1 && "me".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "BHYT_SUBMIT_SELF");
                    String maHocKy;
                    String maSoBHXH;
                    String fileName = null;
                    byte[] imageBytes = null;

                    if (isMultipart(req)) {
                        maHocKy = readPartText(req, "maHocKy");
                        maSoBHXH = readPartText(req, "maSoBHXH");
                        Part p = findFilePart(req, "anhTheBHYT", "file", "image");
                        if (p != null && p.getSize() > 0) {
                            fileName = p.getSubmittedFileName();
                            try (InputStream is = p.getInputStream()) {
                                imageBytes = is.readAllBytes();
                            }
                        }
                    } else {
                        Map<String, Object> body = readJsonMap(req);
                        maHocKy = str(body, "maHocKy");
                        maSoBHXH = str(body, "maSoBHXH");
                        fileName = str(body, "fileName", "anhTheBHYTFileName", "anhTheBHYT");
                        imageBytes = decodeBase64File(str(body, "anhTheBHYTBase64", "fileBase64", "imageBase64"), "anhTheBHYT");
                    }

                    Map<String, Object> rec = FinanceService.getInstance()
                            .submitBhytCard(principal, maHocKy, maSoBHXH, fileName, imageBytes);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, rec,
                            "Đã nộp mã BHXH và ảnh thẻ BHYT địa phương thành công (Chờ Phòng CTSV duyệt).");
                    return;
                }

                // API-062: POST /api/v1/health-insurance/{maPhieu}/decide
                if (segs.size() == 2 && "decide".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "BHYT_EXEMPT_APPROVE");
                    long maPhieu = parseLongId(segs.get(0), "maPhieu");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> res = FinanceService.getInstance().decideBhytExemption(
                            actor, maPhieu, str(body, "decision", "action"), str(body, "lyDoTuChoi", "lyDo")
                    );
                    writeSuccess(resp, res, "Xử lý duyệt hồ sơ miễn thu BHYT thành công.");
                    return;
                }
            }

            if ("/api/v1/finance".equals(sp)) {
                // API-063: POST /api/v1/finance/policy-exemptions
                if (segs.size() == 1 && "policy-exemptions".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "BHYT_EXEMPT_APPROVE");
                    Map<String, Object> body = readJsonMap(req);
                    Object res = FinanceService.getInstance().applyPolicyExemptions(actor, body);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, res,
                            "Áp dụng miễn giảm học phí diện chính sách và tính lại công nợ thành công.");
                    return;
                }

                // API-071: POST /api/v1/finance/refunds/{id}/process
                if (segs.size() == 3 && "refunds".equalsIgnoreCase(segs.get(0)) && "process".equalsIgnoreCase(segs.get(2))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "FIN_REFUND_PROCESS");
                    int id = (int) parseLongId(segs.get(1), "maPhieuHoan");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> res = FinanceService.getInstance().processRefund(
                            actor, id,
                            str(body, "hinhThucXuLy", "hinhThuc"),
                            str(body, "ghiChuChungTu", "ghiChu")
                    );
                    writeSuccess(resp, res, "Xử lý phiếu hoàn phí thành công.");
                    return;
                }
            }

            if ("/api/v1/vietqr-transactions".equals(sp)) {
                // API-065: POST /api/v1/vietqr-transactions/generate
                if (segs.size() == 1 && "generate".equalsIgnoreCase(segs.get(0))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "FIN_VIETQR_SUBMIT");
                    Map<String, Object> body = readJsonMap(req);
                    Long maCongNo = nullableLongVal(body, "maCongNo");
                    if (maCongNo == null) {
                        throw AppException.of(ErrorCodes.ERR_VAL_001, "Thiếu mã công nợ (maCongNo) để sinh mã VietQR.");
                    }
                    BigDecimal soTien = decimalVal(body, "soTienChuyen", "soTien");
                    Map<String, Object> tx = FinanceService.getInstance().generateVietQr(principal, maCongNo, soTien);
                    writeSuccess(resp, HttpServletResponse.SC_CREATED, tx,
                            "Đã khởi tạo mã động VietQR EMVCo Napas247 (Method 12) thành công.");
                    return;
                }

                // API-066: POST /api/v1/vietqr-transactions/{id}/receipt
                if (segs.size() == 2 && "receipt".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "FIN_VIETQR_SUBMIT");
                    long txId = parseLongId(segs.get(0), "maGiaoDichQR");
                    BigDecimal soTien = null;
                    String ngayChuyenKhoan = null;
                    String fileName = null;
                    byte[] imageBytes = null;

                    if (isMultipart(req)) {
                        String amtStr = readPartText(req, "soTienChuyen");
                        if (amtStr == null || amtStr.isBlank()) amtStr = readPartText(req, "soTien");
                        if (amtStr != null && !amtStr.isBlank()) {
                            soTien = new BigDecimal(amtStr.trim());
                        }
                        ngayChuyenKhoan = readPartText(req, "ngayChuyenKhoan");
                        Part p = findFilePart(req, "anhBienLai", "receipt", "file");
                        if (p != null && p.getSize() > 0) {
                            fileName = p.getSubmittedFileName();
                            try (InputStream is = p.getInputStream()) {
                                imageBytes = is.readAllBytes();
                            }
                        }
                    } else {
                        Map<String, Object> body = readJsonMap(req);
                        soTien = decimalVal(body, "soTienChuyen", "soTien");
                        ngayChuyenKhoan = str(body, "ngayChuyenKhoan");
                        fileName = str(body, "fileName", "anhBienLaiFileName", "anhBienLai");
                        imageBytes = decodeBase64File(str(body, "anhBienLaiBase64", "fileBase64", "imageBase64"), "anhBienLai");
                    }

                    Map<String, Object> updated = FinanceService.getInstance()
                            .uploadVietQrReceipt(principal, txId, soTien, ngayChuyenKhoan, fileName, imageBytes);
                    writeSuccess(resp, updated,
                            "Đã gửi ảnh biên lai vào hàng đợi Chờ đối soát (Phòng Kế toán xử lý trong 24 giờ làm việc hành chính).");
                    return;
                }

                // API-069: POST /api/v1/vietqr-transactions/{id}/reconcile
                if (segs.size() == 2 && "reconcile".equalsIgnoreCase(segs.get(1))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "FIN_VIETQR_RECONCILE");
                    long txId = parseLongId(segs.get(0), "maGiaoDichQR");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> res = FinanceService.getInstance().reconcileVietQr(
                            actor, txId,
                            str(body, "action"),
                            str(body, "maGDNganHang"),
                            decimalVal(body, "soTienThucNhan"),
                            str(body, "lyDoTuChoi", "lyDo")
                    );
                    String action = str(body, "action");
                    String msg = "REJECT".equalsIgnoreCase(action)
                            ? "Đã từ chối đối soát giao dịch VietQR."
                            : "Đã xác nhận gạch nợ thành công và cập nhật công nợ sinh viên.";
                    writeSuccess(resp, res, msg);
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
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        try {
            if ("/api/v1/finance".equals(sp)) {
                // API-060: PUT /api/v1/finance/semesters/{maHK}/fee-config
                if (segs.size() == 3 && "semesters".equalsIgnoreCase(segs.get(0)) && "fee-config".equalsIgnoreCase(segs.get(2))) {
                    AuthPrincipal actor = AuthAndRbacFilter.requirePermission(req, "FIN_FEE_CONFIG");
                    Map<String, Object> body = readJsonMap(req);
                    Map<String, Object> updated = FinanceService.getInstance().updateFeeConfig(actor, segs.get(1), body);
                    writeSuccess(resp, updated, "Lưu cấu hình biểu phí và định mức thù lao thành công.");
                    return;
                }

                // Portal 1 compatibility alias for API-064: PUT /api/v1/finance/me/debts/{maCongNo}/bhtn
                if (segs.size() == 4 && "me".equalsIgnoreCase(segs.get(0))
                        && "debts".equalsIgnoreCase(segs.get(1)) && "bhtn".equalsIgnoreCase(segs.get(3))) {
                    handleToggleBhtn(req, resp, segs.get(2));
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
    protected void doPatch(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String sp = req.getServletPath();
        List<String> segs = getPathSegments(req);

        // API-064: PATCH /api/v1/finance/me/debts/{maCongNo}/bhtn
        if ("/api/v1/finance".equals(sp) && segs.size() == 4
                && "me".equalsIgnoreCase(segs.get(0))
                && "debts".equalsIgnoreCase(segs.get(1))
                && "bhtn".equalsIgnoreCase(segs.get(3))) {
            try {
                handleToggleBhtn(req, resp, segs.get(2));
                return;
            } catch (AppException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

        throw AppException.of(ErrorCodes.ERR_NOTFOUND_001);
    }

    private void handleToggleBhtn(HttpServletRequest req, HttpServletResponse resp, String maCongNoRaw) throws Exception {
        AuthPrincipal principal = AuthAndRbacFilter.requirePermission(req, "FIN_DEBT_SELF_VIEW");
        long maCongNo = parseLongId(maCongNoRaw, "maCongNo");
        Map<String, Object> body = readJsonMap(req);
        boolean coDangKyBHTN = boolVal(body, false, "coDangKyBHTN", "bhtn");
        Map<String, Object> updated = FinanceService.getInstance().toggleMyBhtn(principal, maCongNo, coDangKyBHTN);
        writeSuccess(resp, updated, coDangKyBHTN
                ? "Đã đăng ký Bảo hiểm tai nạn tự nguyện và tính lại công nợ."
                : "Đã hủy đăng ký Bảo hiểm tai nạn tự nguyện và tính lại công nợ.");
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) {
        // BR-22: Strictly forbid physical deletion of financial receipts/debts/fee configs
        throw AppException.of(ErrorCodes.ERR_DATA_002);
    }

    private static long parseLongId(String raw, String label) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException ex) {
            throw AppException.of(ErrorCodes.ERR_VAL_001, "Tham số [" + label + "] không phải số nguyên hợp lệ.");
        }
    }
}
