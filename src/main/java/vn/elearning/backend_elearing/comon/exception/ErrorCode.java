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
    INVALID_REFRESH_TOKEN(1012, "Refresh token không hợp lệ hoặc đã hết hạn", HttpStatus.UNAUTHORIZED),
    TOO_MANY_REQUESTS(1013, "Bạn gửi yêu cầu quá nhanh, vui lòng thử lại sau ít giây", HttpStatus.TOO_MANY_REQUESTS),

    CATEGORY_NOT_FOUND(2000, "Không tìm thấy danh mục", HttpStatus.NOT_FOUND),
    COURSE_SLUG_CONFLICT(2001, "Đường dẫn khóa học đã tồn tại, vui lòng thử lại", HttpStatus.CONFLICT),
    COURSE_NOT_FOUND(2002, "Không tìm thấy khóa học", HttpStatus.NOT_FOUND),
    CHAPTER_NOT_FOUND(2003, "Không tìm thấy chương học", HttpStatus.NOT_FOUND),
    LESSON_NOT_FOUND(2004, "Không tìm thấy bài học", HttpStatus.NOT_FOUND),
    COURSE_NOT_PUBLISHED(2005, "Khóa học chưa được xuất bản", HttpStatus.BAD_REQUEST),
    ALREADY_ENROLLED(2006, "Bạn đã đăng ký khóa học này", HttpStatus.CONFLICT),
    COURSE_REVIEW_INVALID_STATUS(2007, "Chỉ gửi duyệt được khóa học ở trạng thái nháp hoặc đã ẩn", HttpStatus.CONFLICT),
    COURSE_REVIEW_NO_LESSON(2008, "Khóa học cần có ít nhất một bài học trước khi gửi duyệt", HttpStatus.BAD_REQUEST),
    ANNOUNCEMENT_NO_RECIPIENTS(2009, "Khóa học chưa có học viên đang học", HttpStatus.CONFLICT),

    HASHTAG_ALREADY_EXISTS(3000, "Hashtag đã tồn tại", HttpStatus.CONFLICT),
    POST_NOT_FOUND(3001, "Không tìm thấy bài viết", HttpStatus.NOT_FOUND),
    COMMENT_NOT_FOUND(3002, "Không tìm thấy bình luận ", HttpStatus.NOT_FOUND),

    FILE_EMPTY(4001, "Tệp tin tải lên không được để trống", HttpStatus.BAD_REQUEST),
    FILE_TOO_LARGE(4002, "Kích thước tệp vượt quá dung lượng cho phép", HttpStatus.BAD_REQUEST),
    INVALID_FILE_FORMAT(4003, "Định dạng tệp không phù hợp với loại tải lên", HttpStatus.BAD_REQUEST),
    UPLOAD_FAILED(4004, "Tải tệp tin lên Cloudinary thất bại", HttpStatus.INTERNAL_SERVER_ERROR),
    FILE_UPLOAD_ERROR(4005, "Lỗi khi tải tệp lên Cloudinary", HttpStatus.INTERNAL_SERVER_ERROR),

    EXERCISE_NOT_FOUND(5000, "Không tìm thấy bài tập", HttpStatus.NOT_FOUND),
    EXERCISE_INVALID_QUESTION(5001, "Câu hỏi của bài tập không hợp lệ", HttpStatus.BAD_REQUEST),
    EXERCISE_NOT_AVAILABLE(5002, "Bài tập chưa mở để làm bài", HttpStatus.BAD_REQUEST),
    EXERCISE_NOT_ENROLLED(5003, "Bạn chưa đăng ký khóa học của bài tập này", HttpStatus.FORBIDDEN),
    SUBMISSION_INVALID_ANSWER(5005, "Câu trả lời không hợp lệ", HttpStatus.BAD_REQUEST),
    SUBMISSION_NOT_FOUND(5006, "Không tìm thấy lượt làm bài", HttpStatus.NOT_FOUND),
    SUBMISSION_NOT_IN_PROGRESS(5008, "Lượt làm bài đã nộp hoặc đã kết thúc", HttpStatus.CONFLICT),
    SUBMISSION_EXPIRED(5009, "Đã hết thời gian làm bài", HttpStatus.BAD_REQUEST),
    SUBMISSION_NOT_SUBMITTED(5010, "Lượt làm bài chưa nộp", HttpStatus.CONFLICT),
    EXERCISE_INVALID_STATUS_TRANSITION(5011, "Không thể chuyển bài tập sang trạng thái này", HttpStatus.CONFLICT),
    QUESTION_NOT_FOUND(5012, "Không tìm thấy câu hỏi", HttpStatus.NOT_FOUND),
    QUESTION_IN_USE(5013, "Câu hỏi đang nằm trong đề đã xuất bản, hoặc đang trong đề nên không đổi loại được", HttpStatus.CONFLICT),
    EXERCISE_NOT_EDITABLE(5014, "Chỉ thêm câu vào đề đang ở bản nháp", HttpStatus.CONFLICT),
    QUESTION_IMPORT_FILE_INVALID(5015, "File import phải là .xlsx đúng mẫu, tối đa 5 MB và có 1–500 câu", HttpStatus.BAD_REQUEST),
    QUESTION_IMPORT_INVALID(5016, "File import có dòng không hợp lệ, không câu nào được lưu", HttpStatus.BAD_REQUEST),
    CODE_RUNNER_UNAVAILABLE(5017, "Máy chấm code đang bận, vui lòng thử lại sau", HttpStatus.SERVICE_UNAVAILABLE),
    CODE_RUN_RATE_LIMITED(5018, "Bạn chạy thử quá nhanh, vui lòng thử lại sau ít giây", HttpStatus.TOO_MANY_REQUESTS),
    CODE_LANGUAGE_NOT_ALLOWED(5019, "Ngôn ngữ không được dùng cho câu hỏi này", HttpStatus.BAD_REQUEST),
    QUESTION_LESSON_NOT_IN_COURSE(5020, "Bài học không thuộc khóa của câu hỏi", HttpStatus.BAD_REQUEST),

    ARTICLE_NOT_FOUND(6000, "Không tìm thấy bài viết blog", HttpStatus.NOT_FOUND),
    ARTICLE_INVALID_STATUS_TRANSITION(6001, "Không thể chuyển bài viết sang trạng thái này", HttpStatus.CONFLICT),

    LESSON_DOCUMENT_NOT_FOUND(7000, "Không tìm thấy tài liệu", HttpStatus.NOT_FOUND),
    LESSON_DOCUMENT_ACCESS_DENIED(7001, "Bạn cần đăng ký khóa học để xem tài liệu này", HttpStatus.FORBIDDEN),

    PROFILE_CATEGORY_INVALID(8000, "Danh mục quan tâm không tồn tại hoặc không phải danh mục khóa học", HttpStatus.BAD_REQUEST),
    PERSONALIZATION_NOT_ENROLLED(8001, "Bạn chưa đăng ký khóa học này", HttpStatus.FORBIDDEN),
    ADVICE_AI_UNAVAILABLE(8002, "AI tạm thời không tạo được lời khuyên, vui lòng thử lại sau", HttpStatus.SERVICE_UNAVAILABLE),

    MISTAKE_NOT_FOUND(8100, "Bạn chưa từng làm sai câu hỏi này", HttpStatus.NOT_FOUND),
    MISTAKE_EXPLAIN_UNSUPPORTED(8101, "Câu tự luận đã có nhận xét AI khi chấm, không cần giải thích thêm", HttpStatus.BAD_REQUEST),
    MISTAKE_AI_UNAVAILABLE(8102, "AI tạm thời không giải thích được lỗi sai, vui lòng thử lại sau", HttpStatus.SERVICE_UNAVAILABLE),
    PRACTICE_NOTHING_TO_PRACTICE(8103, "Chưa có câu sai trắc nghiệm nào để ôn trong khóa này", HttpStatus.CONFLICT),
    PRACTICE_NOT_FOUND(8104, "Không tìm thấy lượt ôn tập", HttpStatus.NOT_FOUND),
    PRACTICE_ALREADY_SUBMITTED(8105, "Lượt ôn tập này đã nộp", HttpStatus.CONFLICT),

    SKIP_TEST_NOT_ENOUGH_QUESTIONS(8200, "Bài học này chưa đủ câu trắc nghiệm để kiểm tra vượt", HttpStatus.CONFLICT),
    SKIP_TEST_LESSON_DONE(8201, "Bạn đã học xong hoặc đã chứng minh bài này, không cần kiểm tra vượt", HttpStatus.CONFLICT),
    SKIP_TEST_COOLDOWN(8202, "Bạn vừa kiểm tra chưa đạt, vui lòng thử lại sau 24 giờ", HttpStatus.CONFLICT),
    SKIP_TEST_NOT_FOUND(8203, "Không tìm thấy lượt kiểm tra vượt", HttpStatus.NOT_FOUND),

    COURSE_ASSISTANT_AI_UNAVAILABLE(8300, "Trợ lý AI tạm thời không trả lời được, vui lòng thử lại sau", HttpStatus.SERVICE_UNAVAILABLE),
    SKIP_TEST_ALREADY_SUBMITTED(8204, "Lượt kiểm tra vượt này đã nộp", HttpStatus.CONFLICT),

    ADMIN_CANNOT_MODIFY_SELF(9000, "Không thể tự khóa hoặc tự đổi vai trò tài khoản của chính mình", HttpStatus.BAD_REQUEST),
    ADMIN_TEACHER_HAS_COURSES(9001, "Giảng viên đang phụ trách khóa học, không thể đổi sang vai trò khác", HttpStatus.CONFLICT),
    ADMIN_COURSE_NOT_PENDING(9002, "Khóa học không ở trạng thái chờ duyệt", HttpStatus.CONFLICT),
    ADMIN_CATEGORY_IN_USE(9003, "Danh mục đang có khóa học hoặc bài viết, không thể xóa", HttpStatus.CONFLICT),

    NOTIFICATION_NOT_FOUND(9500, "Không tìm thấy thông báo", HttpStatus.NOT_FOUND),
    ;
    private final int code;
    private final String message;
    private final HttpStatus status;

}
