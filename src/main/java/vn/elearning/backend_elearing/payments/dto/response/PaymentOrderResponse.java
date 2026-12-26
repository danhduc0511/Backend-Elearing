package vn.elearning.backend_elearing.payments.dto.response;

import vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Đơn thanh toán. enrolled: học viên đã có quyền học khóa này, kể cả khi tiền về qua một đơn khác.
 * bank, transferContent, qrUrl chỉ có khi đơn còn PENDING.
 * bankReference: mã giao dịch ngân hàng, chỉ có khi xem một đơn PAID và ngân hàng có gửi mã.
 */
public record PaymentOrderResponse(
        String code,
        Long courseId,
        String courseTitle,
        String courseSlug,
        BigDecimal amount,
        PaymentOrderStatus status,
        boolean enrolled,
        Bank bank,
        String transferContent,
        String qrUrl,
        Instant expiresAt,
        Instant paidAt,
        String bankReference,
        Instant createdAt
) {
    public record Bank(String code, String accountNumber, String accountName) {
    }
}
