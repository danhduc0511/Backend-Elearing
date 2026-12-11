package vn.elearning.backend_elearing.course.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

import java.util.List;

/**
 * Chương của khóa học. {@code lessons} chỉ có trong chi tiết khóa (GET /courses/slug/{slug}).
 */
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ChapterResponse(
        Long id,
        String chapterName,
        String description,
        int orderIndex,
        List<LessonResponse> lessons) {
}
