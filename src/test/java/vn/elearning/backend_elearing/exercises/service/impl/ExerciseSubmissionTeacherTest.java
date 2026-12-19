package vn.elearning.backend_elearing.exercises.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import vn.elearning.backend_elearing.ai.service.EssayGradingService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.TeacherSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.mapper.SubmissionMapper;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import vn.elearning.backend_elearing.exercises.service.SubmissionAnswerValidator;
import vn.elearning.backend_elearing.exercises.service.SubmissionGrader;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExerciseSubmissionTeacherTest {
    private static final long TEACHER_ID = 7L;

    @Mock
    private ExerciseSubmissionRepository submissionRepository;
    @Mock
    private ExerciseRepository exerciseRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository = mock(UserRepository.class);
    private final CourseRepository courseRepository = mock(CourseRepository.class);
    @Spy
    private ExerciseAccess exerciseAccess = new ExerciseAccess(userRepository, courseRepository);
    @Spy
    private SubmissionAnswerValidator answerValidator = new SubmissionAnswerValidator();
    @Spy
    private SubmissionGrader grader = new SubmissionGrader(mock(EssayGradingService.class), null);
    @Spy
    private SubmissionMapper submissionMapper = new SubmissionMapper();
    @InjectMocks
    private ExerciseSubmissionServiceImpl service;

    private User teacher;
    private Course course;

    @BeforeEach
    void setUp() {
        teacher = User.builder().id(TEACHER_ID).role(UserRole.TEACHER).build();
        course = Course.builder().id(99L).title("Java OOP").teacher(teacher).build();
        when(userRepository.findById(TEACHER_ID)).thenReturn(Optional.of(teacher));
        when(courseRepository.findById(99L)).thenReturn(Optional.of(course));
    }

    @Test
    void listsSubmissionsWithStudentAndEscapedKeyword() {
        when(submissionRepository.searchForTeacher(eq(TEACHER_ID), eq(99L), eq(null), eq(null), any(), any()))
                .thenReturn(new PageImpl<>(List.of(submission(SubmissionStatus.COMPLETED)), PageRequest.of(0, 10), 1));

        PageResponse<TeacherSubmissionSummaryResponse> page =
                service.getTeacherSubmissions(TEACHER_ID, 99L, null, null, " An_1 ", 1, 10);

        TeacherSubmissionSummaryResponse row = page.content().get(0);
        assertEquals("101", row.submissionId());
        assertEquals("5", row.studentId());
        assertEquals("Nguyễn An", row.studentName());
        assertEquals("an@example.com", row.studentEmail());
        assertEquals("99", row.courseId());
        assertEquals("Java OOP", row.courseTitle());
        assertEquals("Đề", row.exerciseTitle());

        verify(submissionRepository).searchForTeacher(eq(TEACHER_ID), eq(99L), eq(null), eq(null),
                eq("%an!_1%"), eq(PageRequest.of(0, 10, Sort.by("startedAt").descending())));
    }

    @Test
    void listRejectsStudentCourseOfOtherTeacherAndLargePage() {
        when(userRepository.findById(8L)).thenReturn(Optional.of(User.builder().id(8L).role(UserRole.STUDENT).build()));
        assertEquals(ErrorCode.FORBIDDEN, assertThrows(AppException.class,
                () -> service.getTeacherSubmissions(8L, null, null, null, null, 1, 10)).getErrorCode());

        when(userRepository.findById(9L)).thenReturn(Optional.of(User.builder().id(9L).role(UserRole.TEACHER).build()));
        assertEquals(ErrorCode.COURSE_NOT_FOUND, assertThrows(AppException.class,
                () -> service.getTeacherSubmissions(9L, 99L, null, null, null, 1, 10)).getErrorCode());

        assertEquals(ErrorCode.INVALID_REQUEST, assertThrows(AppException.class,
                () -> service.getTeacherSubmissions(TEACHER_ID, null, null, null, null, 1, 51)).getErrorCode());
        verify(submissionRepository, never()).searchForTeacher(any(), any(), any(), any(), any(), any(Pageable.class));
    }

    @Test
    void returnsSubmissionDetailOfOwnCourse() {
        when(submissionRepository.findByIdAndExercise_Lesson_Chapter_Course_Teacher_Id(101L, TEACHER_ID))
                .thenReturn(Optional.of(submission(SubmissionStatus.COMPLETED)));

        ExerciseSubmissionResponse response = service.getTeacherSubmission(101L, TEACHER_ID);

        assertEquals("101", response.submissionId());
        assertEquals(new BigDecimal("8"), response.totalScore());
    }

    @Test
    void detailRejectsOtherCourseAndInProgress() {
        when(submissionRepository.findByIdAndExercise_Lesson_Chapter_Course_Teacher_Id(101L, TEACHER_ID))
                .thenReturn(Optional.empty());
        assertEquals(ErrorCode.SUBMISSION_NOT_FOUND, assertThrows(AppException.class,
                () -> service.getTeacherSubmission(101L, TEACHER_ID)).getErrorCode());

        when(submissionRepository.findByIdAndExercise_Lesson_Chapter_Course_Teacher_Id(102L, TEACHER_ID))
                .thenReturn(Optional.of(submission(SubmissionStatus.IN_PROGRESS)));
        assertEquals(ErrorCode.SUBMISSION_NOT_SUBMITTED, assertThrows(AppException.class,
                () -> service.getTeacherSubmission(102L, TEACHER_ID)).getErrorCode());
    }

    private ExerciseSubmission submission(SubmissionStatus status) {
        User student = User.builder().id(5L).fullName("Nguyễn An").email("an@example.com").role(UserRole.STUDENT).build();
        Lesson lesson = Lesson.builder().id(11L).chapter(Chapter.builder().id(100L).course(course).build()).build();
        SubmissionSnapshot snapshot = SubmissionSnapshot.builder()
                .title("Đề").exerciseType(ExerciseType.MULTIPLE_CHOICE).maxScore(BigDecimal.TEN)
                .questions(List.of()).build();
        Instant startedAt = Instant.parse("2026-12-18T08:00:00Z");
        return ExerciseSubmission.builder()
                .id(101L).user(student).exercise(Exercise.builder().id(10L).lesson(lesson).build())
                .status(status).gradingStatus(status == SubmissionStatus.COMPLETED ? GradingStatus.GRADED : null)
                .startedAt(startedAt).expiresAt(startedAt.plusSeconds(1800))
                .submittedAt(status == SubmissionStatus.COMPLETED ? startedAt.plusSeconds(600) : null)
                .score(new BigDecimal("8")).maxScore(BigDecimal.TEN).totalQuestions(0).snapshot(snapshot)
                .build();
    }
}
