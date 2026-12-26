package vn.elearning.backend_elearing.payments.dto.response;

import vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus;

import java.math.BigDecimal;
import java.time.Instant;

/** Một dòng lịch sử thanh toán. canRetry: đơn hết hạn mà học viên còn có thể mua lại khóa này. */
public record PaymentHistoryItemResponse(
        String code,
        Long courseId,
        String courseTitle,
        BigDecimal amount,
        PaymentOrderStatus status,
        boolean canRetry,
        Instant expiresAt,
        Instant paidAt,
        Instant createdAt
) {
}
