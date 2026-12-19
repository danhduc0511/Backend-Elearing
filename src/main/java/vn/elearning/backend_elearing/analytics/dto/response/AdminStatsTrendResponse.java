package vn.elearning.backend_elearing.analytics.dto.response;

import java.time.LocalDate;
import java.util.List;

public record AdminStatsTrendResponse(int days, List<Point> points) {

    public record Point(LocalDate date, long newUsers, long newEnrollments, long activeUsers) {
    }
}
