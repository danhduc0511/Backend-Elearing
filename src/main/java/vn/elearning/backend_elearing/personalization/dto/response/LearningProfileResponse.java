package vn.elearning.backend_elearing.personalization.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.CourseLevel;

import java.util.List;

// isDefault = true: người học chưa lưu hồ sơ, đang dùng giá trị mặc định
@Builder
public record LearningProfileResponse(
        CourseLevel targetLevel,
        Integer weeklyLessonGoal,
        List<CourseItem> courses,
        boolean isDefault
) {

    public record CourseItem(Long id, String title) {
    }
}
