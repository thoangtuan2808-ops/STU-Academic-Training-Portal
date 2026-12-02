package vn.edu.stu.portal.common;

/**
 * All 39 standardized error codes (ERR-*) mapped 1-to-1 with FRS v1.2 Final Table 1.4.
 */
public enum ErrorCodes {

    // ---- AUTH (7) ----
    ERR_AUTH_001("ERR-AUTH-001", 401, "Tên đăng nhập hoặc mật khẩu không chính xác."),
    ERR_AUTH_002("ERR-AUTH-002", 403, "Tài khoản đã bị vô hiệu hóa. Vui lòng liên hệ Phòng IT."),
    ERR_AUTH_003("ERR-AUTH-003", 429, "Bạn đã thử đăng nhập quá nhiều lần. Vui lòng thử lại sau 60 giây."),
    ERR_AUTH_004("ERR-AUTH-004", 400, "Mã OTP không hợp lệ hoặc đã hết hạn. Vui lòng yêu cầu cấp mã mới."),
    ERR_AUTH_005("ERR-AUTH-005", 429, "Vượt giới hạn gửi mã OTP. Vui lòng chờ hết thời gian quy định rồi thử lại."),
    ERR_AUTH_006("ERR-AUTH-006", 403, "Tài khoản đang bị khóa cổng do quá hạn học phí. Vui lòng hoàn tất công nợ tại mục Tài chính."),
    ERR_AUTH_007("ERR-AUTH-007", 401, "Phiên làm việc đã hết hạn. Vui lòng đăng nhập lại."),

    // ---- RBAC (3) ----
    ERR_RBAC_001("ERR-RBAC-001", 403, "Bạn không có quyền thực hiện chức năng này."),
    ERR_RBAC_002("ERR-RBAC-002", 403, "Người lập tờ trình không được phép tự phê duyệt tờ trình của chính mình."),
    ERR_RBAC_003("ERR-RBAC-003", 403, "Bạn không có quyền truy cập hoặc tác động lên dữ liệu ngoài phạm vi được phân công."),

    // ---- VAL (2) ----
    ERR_VAL_001("ERR-VAL-001", 400, "Dữ liệu đầu vào không hợp lệ. Vui lòng kiểm tra các trường được đánh dấu lỗi."),
    ERR_VAL_002("ERR-VAL-002", 422, "Mã sinh viên không khớp quy ước Bậc/Hệ, Khoa và Niên khóa của lớp hành chính."),

    // ---- FILE (2) ----
    ERR_FILE_001("ERR-FILE-001", 400, "Định dạng tệp không hợp lệ hoặc tệp bị giả mạo phần mở rộng."),
    ERR_FILE_002("ERR-FILE-002", 400, "Tệp tải lên vượt quá dung lượng hoặc số dòng tối đa cho phép."),

    // ---- NOTFOUND (1) ----
    ERR_NOTFOUND_001("ERR-NOTFOUND-001", 404, "Không tìm thấy dữ liệu yêu cầu hoặc bản ghi đã ngừng áp dụng."),

    // ---- DATA (2) ----
    ERR_DATA_001("ERR-DATA-001", 409, "Mã định danh hoặc thông tin duy nhất đã tồn tại trong hệ thống."),
    ERR_DATA_002("ERR-DATA-002", 403, "Hệ thống không cho phép xóa cứng dữ liệu nghiệp vụ. Vui lòng sử dụng thao tác Ẩn/Ngừng áp dụng."),

    // ---- PLAN (5) ----
    ERR_PLAN_001("ERR-PLAN-001", 422, "Phòng học hoặc giảng viên bị trùng lịch với lớp/ca thi khác."),
    ERR_PLAN_002("ERR-PLAN-002", 422, "Sĩ số tối đa của lớp không được vượt quá sức chứa phòng học."),
    ERR_PLAN_003("ERR-PLAN-003", 409, "Không được sửa phiên bản Chương trình khung đang áp dụng. Vui lòng tạo phiên bản mới cho khóa kế tiếp."),
    ERR_PLAN_004("ERR-PLAN-004", 422, "Tổng tỷ trọng các thành phần điểm bắt buộc phải bằng đúng 100%."),
    ERR_PLAN_005("ERR-PLAN-005", 422, "Ngày hạn chót đóng học phí không thỏa khoảng cách tối thiểu sau ngày chốt sổ đăng ký."),

    // ---- REG (5) ----
    ERR_REG_001("ERR-REG-001", 422, "Hiện không trong thời gian mở cổng đăng ký học phần hoặc trạng thái học vụ không đủ điều kiện."),
    ERR_REG_002("ERR-REG-002", 409, "Lớp học phần vừa đầy chỗ, vui lòng chọn nhóm lớp khác."),
    ERR_REG_003("ERR-REG-003", 422, "Lớp học phần bị trùng thời khóa biểu hoặc trùng môn học đã đăng ký trong kỳ."),
    ERR_REG_004("ERR-REG-004", 422, "Tổng số tín chỉ đăng ký vượt quá giới hạn cho phép."),
    ERR_REG_005("ERR-REG-005", 422, "Môn học đã đạt từ điểm B trở lên, không thuộc diện đăng ký học cải thiện."),

    // ---- FIN (3) ----
    ERR_FIN_001("ERR-FIN-001", 409, "Bạn đang có một giao dịch chờ Phòng Kế toán đối soát. Không thể gửi thêm giao dịch mới."),
    ERR_FIN_002("ERR-FIN-002", 409, "Mã giao dịch ngân hàng này đã được sử dụng để gạch nợ trước đó."),
    ERR_FIN_003("ERR-FIN-003", 409, "Biểu phí của học kỳ đã chốt sổ công nợ bị khóa và không thể chỉnh sửa."),

    // ---- EXAM (4) ----
    ERR_EXAM_001("ERR-EXAM-001", 422, "Vui lòng nhập đầy đủ điểm (hoặc đánh dấu Vắng thi) cho 100% bài thi trong túi trước khi khóa."),
    ERR_EXAM_002("ERR-EXAM-002", 409, "Bảng điểm đã khóa sổ. Mọi điều chỉnh bắt buộc phải lập Tờ trình xin mở khóa sửa điểm."),
    ERR_EXAM_003("ERR-EXAM-003", 422, "Đã quá thời hạn 07 ngày nộp đơn phúc khảo cho học phần này."),
    ERR_EXAM_004("ERR-EXAM-004", 409, "Bạn đã gửi đơn phúc khảo cho học phần này trước đó."),

    // ---- CTSV (1) ----
    ERR_CTSV_001("ERR-CTSV-001", 409, "Phiếu điểm rèn luyện chưa hoàn tất bước duyệt của cấp trước đó."),

    // ---- GRAD (2) ----
    ERR_GRAD_001("ERR-GRAD-001", 422, "Sinh viên chưa đạt điều kiện Tiền tốt nghiệp hoặc chưa được GVHD xác nhận cho phép bảo vệ."),
    ERR_GRAD_002("ERR-GRAD-002", 409, "Hồ sơ sinh viên đã tốt nghiệp và được đóng băng vĩnh viễn, không thể chỉnh sửa."),

    // ---- MIG (1) ----
    ERR_MIG_001("ERR-MIG-001", 403, "Công cụ chuyển đổi dữ liệu lịch sử đã bị khóa sau khi nghiệm thu Go-live."),

    // ---- SYS (1) ----
    ERR_SYS_001("ERR-SYS-001", 503, "Hệ thống gửi email tạm thời gián đoạn. Vui lòng thử lại sau ít phút.");

    private final String code;
    private final int httpStatus;
    private final String defaultMessage;

    ErrorCodes(String code, int httpStatus, String defaultMessage) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

    public String getCode() {
        return code;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }
}
