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
    AUTHENTICATION_FAILED(1003, "Thông tin đăng nhập không hợp lệ", HttpStatus.UNAUTHORIZED),
    FORBIDDEN(1004, "Không có quyền thực hiện thao tác này", HttpStatus.FORBIDDEN),
    UNAUTHENTICATED(1005, "Yêu cầu xác thực người dùng", HttpStatus.UNAUTHORIZED),
    REFRESH_TOKEN_NOT_FOUND(1008, "Không tìm thấy refresh token", HttpStatus.NOT_FOUND),
    PASSWORD_NOT_MATCH(1009, "Mật khẩu cũ không chính xác", HttpStatus.BAD_REQUEST),
    SAME_OLD_PASSWORD(1010, "Mật khẩu mới không được trùng với mật khẩu cũ", HttpStatus.BAD_REQUEST),
    TOKEN_GENERATION_FAILED(1011, "Không thể tạo token xác thực", HttpStatus.INTERNAL_SERVER_ERROR),

    CATEGORY_NOT_FOUND(2000, "Không tìm thấy danh mục", HttpStatus.NOT_FOUND),
    COURSE_SLUG_CONFLICT(2001, "Đường dẫn khóa học đã tồn tại, vui lòng thử lại", HttpStatus.CONFLICT),
    COURSE_NOT_FOUND(2002, "Không tìm thấy khóa học", HttpStatus.NOT_FOUND),
    CHAPTER_NOT_FOUND(2003, "Không tìm thấy chương học", HttpStatus.NOT_FOUND),
    LESSON_NOT_FOUND(2004, "Không tìm thấy bài học", HttpStatus.NOT_FOUND),
    COURSE_NOT_PUBLISHED(2005, "Khóa học chưa được xuất bản", HttpStatus.BAD_REQUEST),
    ALREADY_ENROLLED(2006, "Bạn đã đăng ký khóa học này", HttpStatus.CONFLICT),

    HASHTAG_ALREADY_EXISTS(3000, "Hashtag đã tồn tại", HttpStatus.CONFLICT),
    POST_NOT_FOUND(3001, "Không tìm thấy bài viết", HttpStatus.NOT_FOUND),
    COMMENT_NOT_FOUND(3002, "Không tìm thấy bình luận ", HttpStatus.NOT_FOUND),

    FILE_EMPTY(4001, "Tệp tin tải lên không được để trống", HttpStatus.BAD_REQUEST),
    FILE_TOO_LARGE(4002, "Kích thước tệp vượt quá dung lượng cho phép (tối đa 5MB)", HttpStatus.BAD_REQUEST),
    INVALID_FILE_FORMAT(4003, "Định dạng file không hợp lệ (chỉ hỗ trợ JPG, JPEG, PNG, WEBP,MP4, QUICKTIME)", HttpStatus.BAD_REQUEST),
    UPLOAD_FAILED(4004, "Tải tệp tin lên Cloudinary thất bại", HttpStatus.INTERNAL_SERVER_ERROR),
    FILE_UPLOAD_ERROR(4005, "Lỗi khi tải tệp lên Cloudinary", HttpStatus.INTERNAL_SERVER_ERROR),
    ;
    private final int code;
    private final String message;
    private final HttpStatus status;

}
