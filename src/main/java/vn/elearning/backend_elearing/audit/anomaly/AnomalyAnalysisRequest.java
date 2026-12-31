package vn.elearning.backend_elearing.audit.anomaly;

import java.time.LocalDate;

// Khoảng ngày theo giờ Việt Nam, tính cả hai đầu
public record AnomalyAnalysisRequest(LocalDate from, LocalDate to) {
}
