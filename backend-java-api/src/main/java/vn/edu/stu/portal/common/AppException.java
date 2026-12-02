package vn.edu.stu.portal.common;

/**
 * Domain/API exception carrying standardized HTTP status, ERR-* code, Vietnamese message, and optional field errors.
 */
public class AppException extends RuntimeException {

    private final int httpStatus;
    private final String code;
    private final Object errors;

    public AppException(int httpStatus, String code, String message, Object errors) {
        super(message);
        this.httpStatus = httpStatus;
        this.code = code;
        this.errors = errors;
    }

    public AppException(int httpStatus, String code, String message) {
        this(httpStatus, code, message, null);
    }

    public static AppException of(ErrorCodes errorCode) {
        return new AppException(errorCode.getHttpStatus(), errorCode.getCode(), errorCode.getDefaultMessage(), null);
    }

    public static AppException of(ErrorCodes errorCode, String customMessage) {
        String msg = (customMessage == null || customMessage.isBlank()) ? errorCode.getDefaultMessage() : customMessage;
        return new AppException(errorCode.getHttpStatus(), errorCode.getCode(), msg, null);
    }

    public static AppException of(ErrorCodes errorCode, String customMessage, Object errors) {
        String msg = (customMessage == null || customMessage.isBlank()) ? errorCode.getDefaultMessage() : customMessage;
        return new AppException(errorCode.getHttpStatus(), errorCode.getCode(), msg, errors);
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public String getCode() {
        return code;
    }

    public Object getErrors() {
        return errors;
    }
}
