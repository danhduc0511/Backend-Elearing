package vn.elearning.backend_elearing.course.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.CourseType;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

@Builder
public record CreateCourseResponse(Long id, String title, String slug, String description,
                                    List<String> prerequisites, List<String> whatYouWillLearn, BigDecimal price,
                                    String durationHours, CourseLevel courseLevel, CourseType courseType,
                                    String thumbnailUrl, CourseStaus courseStaus, Long teacherId,
                                    Long categoryId) implements Serializable {
}
