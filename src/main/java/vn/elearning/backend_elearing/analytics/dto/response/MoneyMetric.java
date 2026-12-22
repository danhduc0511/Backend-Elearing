package vn.elearning.backend_elearing.analytics.dto.response;

import java.math.BigDecimal;

// Số tiền VND của kỳ này và kỳ trước liền kề
public record MoneyMetric(BigDecimal current, BigDecimal previous) {
}
