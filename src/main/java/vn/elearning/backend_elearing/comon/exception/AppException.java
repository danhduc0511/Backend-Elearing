package vn.elearning.backend_elearing.comon.exception;

import lombok.Getter;

@Getter
public class AppException extends RuntimeException {
    private final ErrorCode errorCode;

    // Chi tiết lỗi trả kèm trong ErrorResponse.errors (ví dụ danh sách lỗi theo dòng khi import); null nếu không có
    private final Object details;

    public AppException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    public AppException(ErrorCode errorCode, Object details) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
        this.details = details;
    }
}
