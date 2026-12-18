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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateExerciseStatusRequest;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseDetailResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSummaryResponse;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.service.QuestionRules;
import vn.elearning.backend_elearing.exercises.mapper.QuestionMapper;
import vn.elearning.backend_elearing.exercises.mapper.ExerciseMapper;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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

    @Test
    void studentListsPublishedExercisesInEnrolledCourses() {
        User student = User.builder().id(20L).role(UserRole.STUDENT).build();
        when(userRepository.findById(20L)).thenReturn(Optional.of(student));

        Course course = Course.builder().id(183L).title("Lập trình hướng đối tượng với Java").build();
        Chapter chapter = Chapter.builder().id(10L).course(course).build();
        Lesson lesson = Lesson.builder().id(152L).lessonName("Interface").chapter(chapter).build();
        Exercise published = Exercise.builder()
                .id(77L)
                .lesson(lesson)
                .title("Thực hành Interface")
                .exerciseType(ExerciseType.MULTIPLE_CHOICE)
                .difficulty(Difficulty.MEDIUM)
                .timeLimit(15)
                .status(ExerciseStatus.PUBLISHED)
                .maxScore(new BigDecimal("10"))
                .build();

        when(exerciseRepository.searchForStudent(
                eq(20L),
                eq(Set.of(EnrollmentStatus.ACTIVE, EnrollmentStatus.COMPLETED)),
                eq(183L),
                isNull(),
                isNull(),
                isNull(),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(published)));

        ExerciseRepository.QuestionCount count = mock(ExerciseRepository.QuestionCount.class);
        when(count.getExerciseId()).thenReturn(77L);
        when(count.getQuestionCount()).thenReturn(5L);
        when(exerciseRepository.countQuestionsByExerciseIds(List.of(77L))).thenReturn(List.of(count));

        PageResponse<ExerciseSummaryResponse> response = service.getExercises(
                20L, 183L, null, ExerciseStatus.PUBLISHED, null, null, 1, 50, "createdAt", "desc");

        assertEquals(1, response.content().size());
        ExerciseSummaryResponse summary = response.content().get(0);
        assertEquals("77", summary.id());
        assertEquals("Thực hành Interface", summary.title());
        assertEquals("152", summary.lessonId());
        assertEquals("Interface", summary.lessonName());
        assertEquals("183", summary.courseId());
        assertEquals("Lập trình hướng đối tượng với Java", summary.courseTitle());
        assertEquals(5, summary.questionCount());
        assertEquals(ExerciseStatus.PUBLISHED, summary.status());
        verify(exerciseRepository, never()).search(any(), any(), any(), any(), any(), any(), any());
    }

    @ParameterizedTest
    @CsvSource({"DRAFT", "ARCHIVED"})
    void studentFilteringNonPublishedStatusGetsEmptyPage(ExerciseStatus status) {
        User student = User.builder().id(20L).role(UserRole.STUDENT).build();
        when(userRepository.findById(20L)).thenReturn(Optional.of(student));

        PageResponse<ExerciseSummaryResponse> response = service.getExercises(
                20L, 183L, null, status, null, null, 1, 50, "createdAt", "desc");

        assertTrue(response.content().isEmpty());
        assertEquals(0L, response.totalElements());
        verify(exerciseRepository, never()).searchForStudent(any(), any(), any(), any(), any(), any(), any());
        verify(exerciseRepository, never()).search(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void teacherListsOwnExercises() {
        User teacher = User.builder().id(5L).role(UserRole.TEACHER).build();
        when(userRepository.findById(5L)).thenReturn(Optional.of(teacher));

        Course course = Course.builder().id(183L).title("Java OOP").build();
        Chapter chapter = Chapter.builder().id(10L).course(course).build();
        Lesson lesson = Lesson.builder().id(152L).lessonName("Interface").chapter(chapter).build();
        Exercise draft = Exercise.builder()
                .id(88L)
                .lesson(lesson)
                .title("Đề nháp")
                .exerciseType(ExerciseType.ESSAY)
                .difficulty(Difficulty.HARD)
                .timeLimit(20)
                .status(ExerciseStatus.DRAFT)
                .maxScore(new BigDecimal("10"))
                .build();

        when(exerciseRepository.search(
                eq(5L), eq(183L), isNull(), eq(ExerciseStatus.DRAFT), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(draft)));
        when(exerciseRepository.countQuestionsByExerciseIds(List.of(88L))).thenReturn(List.of());

        PageResponse<ExerciseSummaryResponse> response = service.getExercises(
                5L, 183L, null, ExerciseStatus.DRAFT, null, null, 1, 10, "createdAt", "desc");

        assertEquals(1, response.content().size());
        assertEquals("88", response.content().get(0).id());
        verify(exerciseRepository, never()).searchForStudent(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void adminIsForbiddenFromListingExercises() {
        User admin = User.builder().id(99L).role(UserRole.ADMIN).build();
        when(userRepository.findById(99L)).thenReturn(Optional.of(admin));

        AppException exception = assertThrows(AppException.class, () -> service.getExercises(
                99L, 183L, null, ExerciseStatus.PUBLISHED, null, null, 1, 50, "createdAt", "desc"));

        assertEquals(ErrorCode.FORBIDDEN, exception.getErrorCode());
        verify(exerciseRepository, never()).searchForStudent(any(), any(), any(), any(), any(), any(), any());
        verify(exerciseRepository, never()).search(any(), any(), any(), any(), any(), any(), any());
    }
}
