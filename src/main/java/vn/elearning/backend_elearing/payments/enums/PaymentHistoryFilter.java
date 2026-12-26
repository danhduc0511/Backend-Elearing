package vn.elearning.backend_elearing.payments.enums;

// Bộ lọc lịch sử thanh toán. Đơn PENDING quá hạn tính là FAILED dù DB chưa đổi trạng thái
public enum PaymentHistoryFilter {
    ALL,
    PAID,
    PENDING, // Chờ tiền về, còn hạn
    FAILED   // Hết hạn hoặc đã hủy
}
