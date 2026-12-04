package vn.elearning.backend_elearing.exercises.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

// Một câu lấy từ ngân hàng đưa vào đề; score bỏ trống thì dùng điểm mặc định của câu
public record ExerciseBankQuestionRequest(
        @NotNull(message = "Id câu hỏi không được để trống")
        Long questionId,

        @DecimalMin(value = "0", inclusive = false, message = "Điểm của câu hỏi phải lớn hơn 0")
        @Digits(integer = 4, fraction = 2, message = "Điểm tối đa 4 chữ số phần nguyên và 2 chữ số thập phân")
        BigDecimal score
) {
}
