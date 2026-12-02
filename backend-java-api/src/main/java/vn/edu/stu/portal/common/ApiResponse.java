package vn.edu.stu.portal.common;

import vn.edu.stu.portal.config.TimeUtil;

/**
 * Unified JSON Response Envelope required across 100% of Java Core API endpoints (SRS 4.2.2).
 */
public class ApiResponse<T> {

    private boolean success;
    private String code;
    private String message;
    private T data;
    private Object errors;
    private String timestamp;

    public ApiResponse() {
        this.timestamp = TimeUtil.nowIso();
    }

    public ApiResponse(boolean success, String code, String message, T data, Object errors) {
        this.success = success;
        this.code = code;
        this.message = message;
        this.data = data;
        this.errors = errors;
        this.timestamp = TimeUtil.nowIso();
    }

    public static <T> ApiResponse<T> ok(T data, String message) {
        return new ApiResponse<>(true, "OK", message, data, null);
    }

    public static <T> ApiResponse<T> ok(T data) {
        return ok(data, "Thao tác thành công.");
    }

    public static <T> ApiResponse<T> fail(String code, String message, Object errors) {
        return new ApiResponse<>(false, code, message, null, errors);
    }

    public static <T> ApiResponse<T> fail(ErrorCodes errorCode, String customMessage, Object errors) {
        String msg = (customMessage == null || customMessage.isBlank()) ? errorCode.getDefaultMessage() : customMessage;
        return new ApiResponse<>(false, errorCode.getCode(), msg, null, errors);
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public Object getErrors() {
        return errors;
    }

    public void setErrors(Object errors) {
        this.errors = errors;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }
}
