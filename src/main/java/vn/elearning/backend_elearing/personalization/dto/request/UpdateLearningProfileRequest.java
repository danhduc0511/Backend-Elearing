package vn.elearning.backend_elearing.personalization.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import vn.elearning.backend_elearing.course.enums.CourseLevel;

import java.util.Set;

public record UpdateLearningProfileRequest(
        @NotNull(message = "Trình độ mục tiêu không được để trống")
        CourseLevel targetLevel,

        @NotNull(message = "Số bài mỗi tuần không được để trống")
        @Min(value = 1, message = "Số bài mỗi tuần tối thiểu là 1")
        @Max(value = 50, message = "Số bài mỗi tuần tối đa là 50")
        Integer weeklyLessonGoal,

        // Khóa đang học muốn tập trung; gửi mảng rỗng để theo mọi khóa
        @NotNull(message = "Danh sách khóa tập trung không được để trống")
        @Size(max = 20, message = "Chọn tối đa 20 khóa tập trung")
        Set<@NotNull @Positive Long> courseIds
) {
}
