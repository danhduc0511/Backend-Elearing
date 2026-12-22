package vn.elearning.backend_elearing.analytics.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record RevenueTrendResponse(int days, String courseId, List<Point> points) {

    public record Point(LocalDate date, BigDecimal revenue, long orders) {
    }
}
