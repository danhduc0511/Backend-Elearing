package vn.elearning.backend_elearing.audit.anomaly;

// Loại dấu hiệu bất thường tìm được trong nhật ký
public enum AnomalyType {
    // Nhiều lần đăng nhập sai vào một email
    BRUTE_FORCE,
    // Một IP đăng nhập sai vào nhiều email
    CREDENTIAL_STUFFING,
    // Một người xóa, khóa hàng loạt
    MASS_ADMIN_ACTION
}
