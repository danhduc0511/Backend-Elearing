package vn.elearning.backend_elearing.payments.enums;

public enum PaymentTransactionResult {
    MATCHED,   // Khớp đơn, đã cấp quyền học
    UNMATCHED, // Tiền vào nhưng không cấp quyền được, xem reason
    IGNORED    // Giao dịch tiền ra, bỏ qua
}
