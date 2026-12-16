package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;

// API 121, 122: chạy thử code với test mẫu, hoặc với input tự nhập
public record RunCodeRequest(
        @NotBlank(message = "Mã câu hỏi không được để trống")
        @Pattern(regexp = "[0-9]{1,18}", message = "Mã câu hỏi không hợp lệ")
        String questionId,

        @NotNull(message = "Ngôn ngữ không được để trống")
        CodeLanguage language,

        @NotBlank(message = "Code không được để trống")
        @Size(max = 65536, message = "Code tối đa 65536 ký tự")
        String sourceCode,

        // null → chạy các test mẫu
        @Size(max = 65536, message = "Input tối đa 65536 ký tự")
        String customInput
) {
}
