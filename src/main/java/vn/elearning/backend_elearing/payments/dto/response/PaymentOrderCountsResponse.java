package vn.elearning.backend_elearing.payments.dto.response;

/** Số đơn của học viên theo từng bộ lọc lịch sử thanh toán. */
public record PaymentOrderCountsResponse(long all, long paid, long pending, long failed) {
}
