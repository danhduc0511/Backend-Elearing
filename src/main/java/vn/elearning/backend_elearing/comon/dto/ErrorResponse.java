package vn.elearning.backend_elearing.comon.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.Instant;

@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {
    private int code;
    private String message;
    private String error;
    private Instant timestamp;
    private String path;
    // Chi tiết lỗi tùy chọn (ví dụ lỗi theo dòng khi import); không có thì không xuất hiện trong JSON
    private Object errors;
}
