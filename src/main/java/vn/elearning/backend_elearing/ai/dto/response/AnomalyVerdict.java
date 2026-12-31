package vn.elearning.backend_elearing.ai.dto.response;

import vn.elearning.backend_elearing.audit.anomaly.AnomalySeverity;

// Nhận định của AI cho một nhóm. candidateId là chuỗi vì Groq từ chối "format": "int64" của kiểu Long
public record AnomalyVerdict(
        String candidateId,
        AnomalySeverity severity,
        String reason,
        String recommendation) {
}
