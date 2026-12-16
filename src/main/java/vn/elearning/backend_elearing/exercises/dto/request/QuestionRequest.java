package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.util.List;

// Luật theo loại câu (số lựa chọn, số đáp án đúng, rubric) do service kiểm tra
public record QuestionRequest(
        @NotBlank(message = "Nội dung câu hỏi không được để trống")
        @Size(max = 5000, message = "Nội dung câu hỏi tối đa 5000 ký tự")
        String content,

        @NotNull(message = "Loại câu hỏi không được để trống")
        QuestionType questionType,

        @NotNull(message = "Điểm của câu hỏi không được để trống")
        @DecimalMin(value = "0", inclusive = false, message = "Điểm của câu hỏi phải lớn hơn 0")
        @Digits(integer = 4, fraction = 2, message = "Điểm tối đa 4 chữ số phần nguyên và 2 chữ số thập phân")
        BigDecimal score,

        // Giải thích đáp án, chỉ dùng cho câu trắc nghiệm
        @Size(max = 2000, message = "Giải thích tối đa 2000 ký tự")
        String explanation,

        // Hướng dẫn chấm, bắt buộc với câu tự luận
        @Size(max = 5000, message = "Hướng dẫn chấm tối đa 5000 ký tự")
        String rubric,

        // Câu trắc nghiệm cần >= 2 lựa chọn; câu tự luận, CODE để trống
        List<@NotNull(message = "Lựa chọn không được để trống") @Valid OptionRequest> options,

        // Bắt buộc với câu CODE, câu khác phải null
        @Valid
        CodeQuestionRequest code
) {

    // Câu trắc nghiệm, tự luận: không có phần code
    public QuestionRequest(String content, QuestionType questionType, BigDecimal score, String explanation,
                           String rubric, List<OptionRequest> options) {
        this(content, questionType, score, explanation, rubric, options, null);
    }
}
