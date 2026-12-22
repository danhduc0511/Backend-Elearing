package vn.elearning.backend_elearing.analytics.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

// Một đơn đã thanh toán
public record PaidOrderResponse(
        String code,
        String courseId,
        String courseTitle,
        String studentName,
        String studentEmail,
        BigDecimal amount,
        Instant paidAt
) {
}
