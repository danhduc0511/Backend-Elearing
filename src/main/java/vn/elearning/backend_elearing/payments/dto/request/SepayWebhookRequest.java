package vn.elearning.backend_elearing.payments.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/**
 * Dữ liệu SePay gửi tới webhook khi tài khoản có giao dịch. Số tiền đọc thẳng vào BigDecimal.
 * transactionDate dạng "yyyy-MM-dd HH:mm:ss", giờ Việt Nam.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SepayWebhookRequest(
        Long id,
        String gateway,
        String transactionDate,
        String accountNumber,
        String code,
        String content,
        String transferType,
        BigDecimal transferAmount,
        BigDecimal accumulated,
        String subAccount,
        String referenceCode,
        String description
) {
}
