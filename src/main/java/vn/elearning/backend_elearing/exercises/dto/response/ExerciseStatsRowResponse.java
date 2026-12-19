package vn.elearning.backend_elearing.exercises.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;

import java.math.BigDecimal;

// Một dòng thống kê đề; điểm thang 10, null khi đề chưa có lượt nào
@Builder
public record ExerciseStatsRowResponse(
        String exerciseId,
        String title,
        String lessonId,
        String lessonName,
        ExerciseStatus status,
        ExerciseType exerciseType,
        int questionCount,
        long attempts,
        long students,
        BigDecimal avgScore,
        BigDecimal highestScore,
        BigDecimal lowestScore,
        BigDecimal passRate
) {
}
