package vn.elearning.backend_elearing.analytics.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.LessonType;

import java.math.BigDecimal;
import java.util.List;

public record CourseLessonStatsResponse(String courseId, long students, List<LessonRow> lessons) {

    @Builder
    public record LessonRow(
            String lessonId,
            String lessonName,
            String chapterId,
            String chapterName,
            LessonType lessonType,
            long completedStudents,
            BigDecimal completionRate
    ) {
    }
}
