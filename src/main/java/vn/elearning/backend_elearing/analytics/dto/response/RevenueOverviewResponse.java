package vn.elearning.backend_elearing.analytics.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Doanh thu và số đơn đã thanh toán của kỳ; totalRevenue, totalOrders tính từ trước đến nay.
 */
public record RevenueOverviewResponse(
        int days,
        LocalDate from,
        LocalDate to,
        MoneyMetric revenue,
        PeriodMetric orders,
        BigDecimal totalRevenue,
        long totalOrders
) {
}
