package vn.elearning.backend_elearing.course.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.LessonType;

/**
 * Thông tin tóm tắt của bài học (dùng cho danh sách).
 * Nội dung đầy đủ (markdownContent, videoKey) nằm ở LessonDetailResponse.
 */
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LessonResponse(
        String id,
        String name,
        String description,
        Integer orderIndex,
        LessonType lessonType,
        Integer durationSeconds,
        Boolean isFree
) {
}
