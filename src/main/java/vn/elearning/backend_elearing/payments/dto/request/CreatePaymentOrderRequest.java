package vn.elearning.backend_elearing.payments.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreatePaymentOrderRequest(
        @NotNull(message = "ID khóa học không được để trống")
        @Positive(message = "ID khóa học không hợp lệ")
        Long courseId
) {
}
