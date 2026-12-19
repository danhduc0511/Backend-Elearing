package vn.elearning.backend_elearing.analytics.dto.response;

import java.time.LocalDate;
import java.util.List;

public record TeachingTrendResponse(int days, String courseId, List<Point> points) {

    public record Point(LocalDate date, long newEnrollments, long completedLessons) {
    }
}
