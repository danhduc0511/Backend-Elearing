package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;

import java.util.List;
import java.util.Map;

// Phần riêng của câu CODE; luật chéo (starterCode ⊂ languages, SQL cần sqlSetup, đủ test mẫu/ẩn) do QuestionRules kiểm tra
public record CodeQuestionRequest(
        @NotEmpty(message = "Cần chọn ít nhất một ngôn ngữ")
        @Size(max = 6, message = "Tối đa 6 ngôn ngữ")
        List<@NotNull(message = "Ngôn ngữ không được để trống") CodeLanguage> languages,

        // Không bắt buộc; khóa phải nằm trong languages
        Map<CodeLanguage, @Size(max = 20000, message = "Code khởi đầu tối đa 20000 ký tự") String> starterCode,

        // Đi cùng solutionCode: có cả hai hoặc không có cả hai
        CodeLanguage solutionLanguage,

        @Size(max = 65536, message = "Lời giải mẫu tối đa 65536 ký tự")
        String solutionCode,

        // Bắt buộc khi có SQL: tạo bảng và dữ liệu, chạy trước câu truy vấn
        @Size(max = 20000, message = "SQL khởi tạo tối đa 20000 ký tự")
        String sqlSetup,

        // null → 2000
        @Min(value = 500, message = "Giới hạn thời gian từ 500 đến 10000 ms")
        @Max(value = 10000, message = "Giới hạn thời gian từ 500 đến 10000 ms")
        Integer timeLimitMs,

        @NotEmpty(message = "Cần ít nhất một test")
        @Size(max = 20, message = "Tối đa 20 test")
        List<@NotNull(message = "Test không được để trống") @Valid TestCaseRequest> testCases
) {
}
