package vn.elearning.backend_elearing.course.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.CourseType;

import java.io.Serializable;
import java.math.BigDecimal;

@Builder
public record CreateCourseResponse(Long id, String title, String slug, String description, BigDecimal price,
                                    String durationHours, CourseLevel courseLevel, CourseType courseType,
                                    String thumbnailUrl, CourseStaus courseStaus, Long teacherId,
                                    Long categoryId) implements Serializable {
}
