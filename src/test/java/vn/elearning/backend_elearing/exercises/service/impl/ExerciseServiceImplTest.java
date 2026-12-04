package vn.elearning.backend_elearing.exercises.service.impl;

import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateExerciseStatusRequest;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseDetailResponse;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.service.QuestionRules;
import vn.elearning.backend_elearing.exercises.mapper.QuestionMapper;
import vn.elearning.backend_elearing.exercises.mapper.ExerciseMapper;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExerciseServiceImplTest {
    @Mock
    private ExerciseRepository exerciseRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Spy
    private QuestionRules questionRules = new QuestionRules();
    @Spy
    private QuestionMapper questionMapper = new QuestionMapper();
    @Spy
    private ExerciseMapper exerciseMapper = new ExerciseMapper(new QuestionMapper());
    @Mock
    private LessonRepository lessonRepository;
    private final UserRepository userRepository = mock(UserRepository.class);
    private final CourseRepository courseRepository = mock(CourseRepository.class);
    @Spy
    private ExerciseAccess exerciseAccess = new ExerciseAccess(userRepository, courseRepository);
    @InjectMocks
    private ExerciseServiceImpl service;

    private Exercise exercise;

    @BeforeEach
    void setUp() {
        exercise = Exercise.builder()
                .id(10L).lesson(Lesson.builder().id(1L).build()).title("Java cơ bản")
                .exerciseType(ExerciseType.MULTIPLE_CHOICE).difficulty(Difficulty.EASY)
                .timeLimit(30).maxScore(new BigDecimal("10"))
                .build();
    }

    @ParameterizedTest
    @CsvSource({"DRAFT, PUBLISHED", "PUBLISHED, ARCHIVED", "ARCHIVED, PUBLISHED"})
    void updatesStatusForAllowedTransitions(ExerciseStatus from, ExerciseStatus to) {
        exercise.setStatus(from);
        when(exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(10L, 5L))
                .thenReturn(Optional.of(exercise));

        ExerciseDetailResponse response =
                service.updateExerciseStatus(10L, new UpdateExerciseStatusRequest(to), 5L);

        assertEquals(to, response.status());
        assertEquals(to, exercise.getStatus());
        verify(exerciseRepository).save(exercise);
    }

    @ParameterizedTest
    @CsvSource({"DRAFT, ARCHIVED", "PUBLISHED, DRAFT", "ARCHIVED, DRAFT"})
    void rejectsInvalidTransitions(ExerciseStatus from, ExerciseStatus to) {
        exercise.setStatus(from);
        when(exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(10L, 5L))
                .thenReturn(Optional.of(exercise));

        AppException exception = assertThrows(AppException.class,
                () -> service.updateExerciseStatus(10L, new UpdateExerciseStatusRequest(to), 5L));

        assertEquals(ErrorCode.EXERCISE_INVALID_STATUS_TRANSITION, exception.getErrorCode());
        assertEquals(from, exercise.getStatus());
        verify(exerciseRepository, never()).save(any());
    }

    @Test
    void returnsExerciseUnchangedWhenStatusIsSame() {
        exercise.setStatus(ExerciseStatus.PUBLISHED);
        when(exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(10L, 5L))
                .thenReturn(Optional.of(exercise));

        ExerciseDetailResponse response = service.updateExerciseStatus(
                10L, new UpdateExerciseStatusRequest(ExerciseStatus.PUBLISHED), 5L);

        assertEquals(ExerciseStatus.PUBLISHED, response.status());
        verify(exerciseRepository, never()).save(any());
    }

    @Test
    void returnsNotFoundWhenTeacherDoesNotOwnExercise() {
        when(exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(10L, 6L))
                .thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class, () -> service.updateExerciseStatus(
                10L, new UpdateExerciseStatusRequest(ExerciseStatus.PUBLISHED), 6L));

        assertEquals(ErrorCode.EXERCISE_NOT_FOUND, exception.getErrorCode());
    }
}
