package vn.elearning.backend_elearing.course.dto.response;

import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.CourseType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ChapterDetailResponse(
        String id,
        String slug,
        String title,
        String description,
        BigDecimal price ,
        Integer  duration,
        String thumbnailUrl,
        CourseLevel courseLevel,
        CourseType courseType,
        List<ChapterDetailResponse> chapters,
        Instant createdAt,
        Instant updatedAt,
        Boolean enrolled

) {
}
