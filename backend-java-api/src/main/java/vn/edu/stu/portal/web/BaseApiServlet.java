package vn.edu.stu.portal.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.microsoft.sqlserver.jdbc.SQLServerException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.stu.portal.common.ApiResponse;
import vn.edu.stu.portal.common.AppException;
import vn.edu.stu.portal.common.ErrorCodes;
import vn.edu.stu.portal.config.JsonUtil;
import vn.edu.stu.portal.security.RateLimitFilter;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Base class for all Java Servlet 4.0 REST API endpoints:
 * - Adds HTTP PATCH dispatch (missing from standard javax.servlet.http.HttpServlet).
 * - Parses JSON bodies, path segments, multipart parts, and writes standardized JSON Envelopes.
 * - Catches every exception and translates SQL Server errors without ever leaking stack traces.
 */
public abstract class BaseApiServlet extends HttpServlet {

    private static final Logger LOG = LoggerFactory.getLogger(BaseApiServlet.class);

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            if ("PATCH".equalsIgnoreCase(req.getMethod())) {
                doPatch(req, resp);
            } else {
                super.service(req, resp);
            }
        } catch (AppException ex) {
            writeError(resp, ex.getHttpStatus(), ex.getCode(), ex.getMessage(), ex.getErrors());
        } catch (JsonProcessingException ex) {
            writeError(resp, 400, ErrorCodes.ERR_VAL_001.getCode(),
                    "Dữ liệu JSON gửi lên không đúng cú pháp.", null);
        } catch (IllegalStateException ex) {
            // Tomcat throws IllegalStateException when multipart upload exceeds @MultipartConfig limits
            String msg = ex.getMessage() == null ? "" : ex.getMessage().toLowerCase();
            if (msg.contains("size") || msg.contains("multipart") || msg.contains("limit")) {
                writeError(resp, 400, ErrorCodes.ERR_FILE_002.getCode(),
                        ErrorCodes.ERR_FILE_002.getDefaultMessage(), null);
            } else {
                LOG.error("Unhandled IllegalStateException on {} {}", req.getMethod(), req.getRequestURI(), ex);
                writeError(resp, 500, "ERR-SYS-500", "Đã xảy ra lỗi hệ thống nội bộ. Vui lòng thử lại sau.", null);
            }
        } catch (Throwable ex) {
            AppException appEx = findCause(ex, AppException.class);
            if (appEx != null) {
                writeError(resp, appEx.getHttpStatus(), appEx.getCode(), appEx.getMessage(), appEx.getErrors());
                return;
            }
            SQLException sqlEx = findCause(ex, SQLException.class);
            if (sqlEx != null) {
                handleSqlException(req, resp, sqlEx);
                return;
            }
            LOG.error("Unhandled error on {} {}", req.getMethod(), req.getRequestURI(), ex);
            writeError(resp, 500, "ERR-SYS-500", "Đã xảy ra lỗi hệ thống nội bộ. Vui lòng thử lại sau.", null);
        }
    }

    private static <T extends Throwable> T findCause(Throwable ex, Class<T> type) {
        Throwable cur = ex;
        int depth = 0;
        while (cur != null && depth < 10) {
            if (type.isInstance(cur)) {
                return type.cast(cur);
            }
            cur = cur.getCause();
            depth++;
        }
        return null;
    }

    protected void doPatch(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        writeError(resp, 405, ErrorCodes.ERR_VAL_001.getCode(),
                "Phương thức PATCH không được hỗ trợ cho đường dẫn này.", null);
    }

    private void handleSqlException(HttpServletRequest req, HttpServletResponse resp, SQLException ex) throws IOException {
        int errNum = ex.getErrorCode();
        String msg = ex.getMessage() == null ? "" : ex.getMessage();
        LOG.warn("SQL error [{}] on {} {}: {}", errNum, req.getMethod(), req.getRequestURI(), msg);

        if (errNum == 2627 || errNum == 2601) {
            writeError(resp, ErrorCodes.ERR_DATA_001.getHttpStatus(), ErrorCodes.ERR_DATA_001.getCode(),
                    ErrorCodes.ERR_DATA_001.getDefaultMessage(), null);
        } else if (errNum == 50017) {
            writeError(resp, ErrorCodes.ERR_VAL_002.getHttpStatus(), ErrorCodes.ERR_VAL_002.getCode(),
                    cleanTriggerPrefix(msg, ErrorCodes.ERR_VAL_002.getDefaultMessage()), null);
        } else if (errNum == 50022 || errNum == 229) {
            writeError(resp, ErrorCodes.ERR_DATA_002.getHttpStatus(), ErrorCodes.ERR_DATA_002.getCode(),
                    ErrorCodes.ERR_DATA_002.getDefaultMessage(), null);
        } else if (errNum == 547) {
            writeError(resp, ErrorCodes.ERR_VAL_001.getHttpStatus(), ErrorCodes.ERR_VAL_001.getCode(),
                    "Dữ liệu vi phạm ràng buộc khóa ngoại hoặc miền giá trị CSDL.", null);
        } else if (ex instanceof SQLServerException && msg.contains("[ERR-VAL-002]")) {
            writeError(resp, ErrorCodes.ERR_VAL_002.getHttpStatus(), ErrorCodes.ERR_VAL_002.getCode(),
                    cleanTriggerPrefix(msg, ErrorCodes.ERR_VAL_002.getDefaultMessage()), null);
        } else {
            LOG.error("Unexpected SQLException on {} {}", req.getMethod(), req.getRequestURI(), ex);
            writeError(resp, 500, "ERR-SYS-500", "Lỗi thao tác cơ sở dữ liệu. Vui lòng thử lại sau.", null);
        }
    }

    private static String cleanTriggerPrefix(String raw, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        return raw.replaceFirst("^\\[ERR-[A-Z]+-[0-9]+\\]\\s*", "").trim();
    }

    // ==================== Request Parsing Helpers ====================
    protected <T> T readJsonBody(HttpServletRequest req, Class<T> clazz) throws IOException {
        try (InputStream is = req.getInputStream()) {
            byte[] bytes = is.readAllBytes();
            if (bytes.length == 0) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Nội dung JSON yêu cầu không được để trống.");
            }
            return JsonUtil.mapper().readValue(bytes, clazz);
        }
    }

    protected Map<String, Object> readJsonMap(HttpServletRequest req) throws IOException {
        try (InputStream is = req.getInputStream()) {
            return JsonUtil.fromJsonToMap(is);
        }
    }

    protected boolean isMultipart(HttpServletRequest req) {
        String ct = req.getContentType();
        return ct != null && ct.toLowerCase().startsWith("multipart/form-data");
    }

    protected Part findFilePart(HttpServletRequest req, String... preferredNames) throws IOException, ServletException {
        for (String name : preferredNames) {
            Part part = req.getPart(name);
            if (part != null && part.getSize() > 0 && part.getSubmittedFileName() != null && !part.getSubmittedFileName().isBlank()) {
                return part;
            }
        }
        Collection<Part> parts = req.getParts();
        for (Part part : parts) {
            if (part.getSubmittedFileName() != null && !part.getSubmittedFileName().isBlank() && part.getSize() > 0) {
                return part;
            }
        }
        return null;
    }

    protected String readPartText(HttpServletRequest req, String name) throws IOException, ServletException {
        String param = req.getParameter(name);
        if (param != null) {
            return param;
        }
        Part part = req.getPart(name);
        if (part == null) {
            return null;
        }
        try (InputStream is = part.getInputStream()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8).trim();
        }
    }

    protected List<String> getPathSegments(HttpServletRequest req) {
        String pathInfo = req.getPathInfo();
        if (pathInfo == null || pathInfo.isBlank() || "/".equals(pathInfo)) {
            return List.of();
        }
        String trimmed = pathInfo.startsWith("/") ? pathInfo.substring(1) : pathInfo;
        if (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(Arrays.asList(trimmed.split("/")));
    }

    protected String getClientIp(HttpServletRequest req) {
        return RateLimitFilter.extractClientIp(req);
    }

    protected static String str(Map<String, Object> map, String... keys) {
        if (map == null) {
            return null;
        }
        for (String k : keys) {
            Object v = map.get(k);
            if (v != null) {
                String s = String.valueOf(v).trim();
                if (!s.isEmpty()) {
                    return s;
                }
            }
        }
        return null;
    }

    protected static boolean boolVal(Map<String, Object> map, boolean defaultVal, String... keys) {
        if (map == null) {
            return defaultVal;
        }
        for (String k : keys) {
            Object v = map.get(k);
            if (v instanceof Boolean) {
                return (Boolean) v;
            }
            if (v != null) {
                String s = String.valueOf(v).trim();
                if ("true".equalsIgnoreCase(s) || "1".equals(s)) {
                    return true;
                }
                if ("false".equalsIgnoreCase(s) || "0".equals(s)) {
                    return false;
                }
            }
        }
        return defaultVal;
    }

    @SuppressWarnings("unchecked")
    protected static List<String> stringList(Map<String, Object> map, String... keys) {
        if (map == null) {
            return null;
        }
        for (String k : keys) {
            Object v = map.get(k);
            if (v instanceof Collection<?>) {
                List<String> out = new ArrayList<>();
                for (Object item : (Collection<?>) v) {
                    if (item != null) {
                        String s = String.valueOf(item).trim();
                        if (!s.isEmpty()) {
                            out.add(s);
                        }
                    }
                }
                return out;
            }
        }
        return null;
    }

    protected static Integer nullableIntVal(Map<String, Object> map, String... keys) {
        if (map == null) {
            return null;
        }
        for (String k : keys) {
            Object v = map.get(k);
            if (v == null) {
                continue;
            }
            if (v instanceof Number) {
                return ((Number) v).intValue();
            }
            String s = String.valueOf(v).trim();
            if (s.isEmpty()) {
                continue;
            }
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException ex) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Trường [" + k + "] phải là số nguyên hợp lệ.");
            }
        }
        return null;
    }

    protected static int intVal(Map<String, Object> map, int defaultVal, String... keys) {
        Integer v = nullableIntVal(map, keys);
        return v != null ? v : defaultVal;
    }

    protected static Long nullableLongVal(Map<String, Object> map, String... keys) {
        if (map == null) {
            return null;
        }
        for (String k : keys) {
            Object v = map.get(k);
            if (v == null) {
                continue;
            }
            if (v instanceof Number) {
                return ((Number) v).longValue();
            }
            String s = String.valueOf(v).trim();
            if (s.isEmpty()) {
                continue;
            }
            try {
                return Long.parseLong(s);
            } catch (NumberFormatException ex) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Trường [" + k + "] phải là số nguyên hợp lệ.");
            }
        }
        return null;
    }

    protected static BigDecimal decimalVal(Map<String, Object> map, String... keys) {
        if (map == null) {
            return null;
        }
        for (String k : keys) {
            Object v = map.get(k);
            if (v == null) {
                continue;
            }
            if (v instanceof BigDecimal) {
                return (BigDecimal) v;
            }
            if (v instanceof Number) {
                return new BigDecimal(String.valueOf(v));
            }
            String s = String.valueOf(v).trim();
            if (s.isEmpty()) {
                continue;
            }
            try {
                return new BigDecimal(s.replace(',', '.'));
            } catch (NumberFormatException ex) {
                throw AppException.of(ErrorCodes.ERR_VAL_001, "Trường [" + k + "] phải là số thập phân hợp lệ.");
            }
        }
        return null;
    }

    protected static byte[] decodeBase64File(String base64Raw, String fieldLabel) {
        if (base64Raw == null || base64Raw.isBlank()) {
            return null;
        }
        String clean = base64Raw.trim();
        int commaIdx = clean.indexOf(',');
        if (clean.startsWith("data:") && commaIdx >= 0) {
            clean = clean.substring(commaIdx + 1);
        }
        try {
            return Base64.getDecoder().decode(clean);
        } catch (IllegalArgumentException ex) {
            throw AppException.of(ErrorCodes.ERR_FILE_001, "Dữ liệu Base64 của tệp [" + fieldLabel + "] không hợp lệ.");
        }
    }

    // ==================== Response Writing Helpers ====================
    protected <T> void writeSuccess(HttpServletResponse resp, int httpStatus, T data, String message) throws IOException {
        resp.setStatus(httpStatus);
        resp.setContentType("application/json; charset=UTF-8");
        ApiResponse<T> envelope = ApiResponse.ok(data, message);
        resp.getOutputStream().write(JsonUtil.toJson(envelope).getBytes(StandardCharsets.UTF_8));
    }

    protected <T> void writeSuccess(HttpServletResponse resp, T data, String message) throws IOException {
        writeSuccess(resp, HttpServletResponse.SC_OK, data, message);
    }

    protected void writeError(HttpServletResponse resp, int httpStatus, String code, String message, Object errors)
            throws IOException {
        if (resp.isCommitted()) {
            return;
        }
        if (ErrorCodes.ERR_AUTH_003.getCode().equals(code) && resp.getHeader("Retry-After") == null) {
            resp.setHeader("Retry-After", "60");
        }
        resp.setStatus(httpStatus);
        resp.setContentType("application/json; charset=UTF-8");
        ApiResponse<Object> envelope = ApiResponse.fail(code, message, errors);
        resp.getOutputStream().write(JsonUtil.toJson(envelope).getBytes(StandardCharsets.UTF_8));
    }
}
