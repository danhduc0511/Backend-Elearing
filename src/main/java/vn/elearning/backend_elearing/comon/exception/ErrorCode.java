package vn.elearning.backend_elearing.comon.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum ErrorCode {
    //Danh sách các lỗi trong suốt dự án
    UNCATEGORIZED_EXCEPTION(9999, "Lỗi máy chủ không xác định", HttpStatus.INTERNAL_SERVER_ERROR),
    USER_NOT_FOUND(1000, "Không tìm thấy người dùng", HttpStatus.NOT_FOUND),
    USER_EXSITED(1001, "Người dùng đã tồn tại", HttpStatus.CONFLICT),
    INVALID_REQUEST(1002, "Dữ liệu yêu cầu không hợp lệ", HttpStatus.BAD_REQUEST),
    UNAUTHENTICATED(1003, "Yêu cầu xác thực người dùng", HttpStatus.UNAUTHORIZED),
    FORBIDDEN(1004, "Không có quyền thực hiện thao tác này", HttpStatus.FORBIDDEN),
    CATEGORY_NOT_FOUND(2000, "Không tìm thấy danh mục", HttpStatus.NOT_FOUND),
    COURSE_SLUG_CONFLICT(2001, "Đường dẫn khóa học đã tồn tại, vui lòng thử lại", HttpStatus.CONFLICT)
    ;
    private final int code;
    private final String message;
    private final HttpStatus status;

}
