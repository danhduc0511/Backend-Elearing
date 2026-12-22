package vn.elearning.backend_elearing.payments.dto.response;

/** Kết quả tạo đơn: created = false khi trả lại đơn PENDING còn hạn. */
public record CreatePaymentOrderResult(PaymentOrderResponse order, boolean created) {
}
