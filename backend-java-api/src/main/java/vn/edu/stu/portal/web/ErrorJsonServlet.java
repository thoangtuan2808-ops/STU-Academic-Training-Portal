package vn.edu.stu.portal.web;

import vn.edu.stu.portal.common.ApiResponse;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.config.JsonUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Translates container-level HTTP errors (404, 405, 500) into the standard JSON Envelope.
 */
@WebServlet(name = "ErrorJsonServlet", urlPatterns = {"/internal-error"})
public class ErrorJsonServlet extends HttpServlet {

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Integer statusCode = (Integer) req.getAttribute("javax.servlet.error.status_code");
        int status = statusCode != null ? statusCode : HttpServletResponse.SC_INTERNAL_SERVER_ERROR;

        String code;
        String message;
        if (status == HttpServletResponse.SC_NOT_FOUND) {
            code = ErrorCodes.ERR_NOTFOUND_001.getCode();
            message = "Không tìm thấy đường dẫn API yêu cầu.";
        } else if (status == HttpServletResponse.SC_METHOD_NOT_ALLOWED) {
            code = ErrorCodes.ERR_VAL_001.getCode();
            message = "Phương thức HTTP không được hỗ trợ cho tài nguyên này.";
        } else {
            code = "ERR-SYS-500";
            message = "Đã xảy ra lỗi hệ thống nội bộ. Vui lòng thử lại sau.";
        }

        resp.setStatus(status);
        resp.setContentType("application/json; charset=UTF-8");
        ApiResponse<Object> envelope = ApiResponse.fail(code, message, null);
        resp.getOutputStream().write(JsonUtil.toJson(envelope).getBytes(StandardCharsets.UTF_8));
    }
}
