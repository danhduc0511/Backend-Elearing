package vn.elearning.backend_elearing.exercises.mapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseDetailResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSummaryResponse;
import vn.elearning.backend_elearing.exercises.entity.Exercise;

// Chuyển đổi đề (entity) sang response
@Component
@RequiredArgsConstructor
public class ExerciseMapper {

    private final QuestionMapper questionMapper;

    // Chi tiết đề kèm câu hỏi và đáp án cho giảng viên
    public ExerciseDetailResponse toDetailResponse(Exercise exercise) {
        return ExerciseDetailResponse.builder()
                .id(String.valueOf(exercise.getId()))
                .lessonId(String.valueOf(exercise.getLesson().getId()))
                .title(exercise.getTitle())
                .description(exercise.getDescription())
                .exerciseType(exercise.getExerciseType())
                .difficulty(exercise.getDifficulty())
                .timeLimit(exercise.getTimeLimit())
                .maxScore(exercise.getMaxScore())
                .status(exercise.getStatus())
                .createdAt(exercise.getCreatedAt())
                .updatedAt(exercise.getUpdatedAt())
                .questions(exercise.getExerciseQuestions().stream().map(questionMapper::toQuestionDetail).toList())
                .build();
    }

    // Một dòng trong danh sách đề
    public ExerciseSummaryResponse toSummaryResponse(Exercise exercise, int questionCount) {
        Lesson lesson = exercise.getLesson();
        Course course = lesson.getChapter().getCourse();
        return ExerciseSummaryResponse.builder()
                .id(String.valueOf(exercise.getId()))
                .title(exercise.getTitle())
                .lessonId(String.valueOf(lesson.getId()))
                .lessonName(lesson.getLessonName())
                .courseId(String.valueOf(course.getId()))
                .courseTitle(course.getTitle())
                .exerciseType(exercise.getExerciseType())
                .difficulty(exercise.getDifficulty())
                .timeLimit(exercise.getTimeLimit())
                .status(exercise.getStatus())
                .questionCount(questionCount)
                .maxScore(exercise.getMaxScore())
                .updatedAt(exercise.getUpdatedAt())
                .build();
    }
}
