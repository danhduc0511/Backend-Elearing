package vn.elearning.backend_elearing.payments.enums;

public enum PaymentOrderStatus {
    PENDING,   // Chờ tiền về
    PAID,      // Đã nhận tiền, đã ghi danh
    EXPIRED,   // Quá hạn chưa thấy tiền (tiền về muộn vẫn được cấp quyền)
    CANCELLED  // Học viên hủy
}
