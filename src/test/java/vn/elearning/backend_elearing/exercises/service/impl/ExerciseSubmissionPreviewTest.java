package vn.elearning.backend_elearing.exercises.service.impl;

import vn.elearning.backend_elearing.exercises.mapper.SubmissionMapper;
import vn.elearning.backend_elearing.exercises.service.SubmissionGrader;
import vn.elearning.backend_elearing.exercises.service.SubmissionAnswerValidator;
import org.mockito.Spy;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import vn.elearning.backend_elearing.ai.dto.response.EssayGrade;
import vn.elearning.backend_elearing.ai.service.EssayGradingService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.exercises.dto.request.PreviewExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseQuestion;
import vn.elearning.backend_elearing.exercises.entity.Option;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExerciseSubmissionPreviewTest {
    private static final Long TEACHER_ID = 4L;

    @Mock
    private ExerciseSubmissionRepository submissionRepository;
    @Mock
    private ExerciseRepository exerciseRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository = mock(UserRepository.class);
    private final CourseRepository courseRepository = mock(CourseRepository.class);
    private final EssayGradingService essayGradingService = mock(EssayGradingService.class);
    @Spy
    private ExerciseAccess exerciseAccess = new ExerciseAccess(userRepository, courseRepository);
    @Spy
    private SubmissionAnswerValidator answerValidator = new SubmissionAnswerValidator();
    @Spy
    private SubmissionGrader grader = new SubmissionGrader(essayGradingService, null);
    @Spy
    private SubmissionMapper submissionMapper = new SubmissionMapper();
    @InjectMocks
    private ExerciseSubmissionServiceImpl service;

    // Đề DRAFT trắc nghiệm: câu 12 chọn một (đáp án 30), câu 13 chọn nhiều (đáp án 33, 35)
    private Exercise choiceExercise() {
        Exercise exercise = exercise(ExerciseType.MULTIPLE_CHOICE, new BigDecimal("4"));
        link(exercise, choiceQuestion(12L, QuestionType.SINGLE_CHOICE,
                new long[]{30L, 31L}, new boolean[]{true, false}), 1);
        link(exercise, choiceQuestion(13L, QuestionType.MULTIPLE_CHOICE,
                new long[]{33L, 34L, 35L}, new boolean[]{true, false, true}), 2);
        return exercise;
    }

    // Đề DRAFT tự luận: câu 20, tối đa 10 điểm
    private Exercise essayExercise() {
        Exercise exercise = exercise(ExerciseType.ESSAY, new BigDecimal("10"));
        link(exercise, Question.builder()
                .id(20L).content("Trình bày ACID")
                .questionType(QuestionType.ESSAY).score(new BigDecimal("10")).rubric("Đủ 4 tính chất").build(), 1);
        return exercise;
    }

    @Test
    void gradesDraftChoiceExerciseWithoutSaving() {
        givenExercise(choiceExercise());

        ExerciseSubmissionResponse response = service.previewExercise(10L, request(
                new UserAnswer("12", List.of("30"), null),
                new UserAnswer("13", List.of("33"), null)), TEACHER_ID);

        // Câu 12 đúng, câu 13 chọn thiếu nên sai
        assertEquals(GradingStatus.GRADED, response.gradingStatus());
        assertEquals(0, new BigDecimal("2").compareTo(response.totalScore()));
        assertEquals(1, response.correctCount());
        assertEquals(2, response.totalQuestions());
        assertEquals("10", response.exerciseId());
        assertFalse(response.results().get(1).isCorrect());
        // Làm thử không có lượt làm bài
        assertNull(response.submissionId());
        assertNull(response.submissionStatus());
        assertNull(response.submittedAt());
        verify(submissionRepository, never()).save(any());
    }

    @Test
    void gradesEssayWithAi() {
        givenExercise(essayExercise());
        when(essayGradingService.grade("Trình bày ACID", "Đủ 4 tính chất", new BigDecimal("10"), "Atomicity ..."))
                .thenReturn(new EssayGrade(new BigDecimal("7.5"), "Đủ ý", "Thiếu ví dụ", "Thêm ví dụ"));

        ExerciseSubmissionResponse response = service.previewExercise(10L, request(
                new UserAnswer("20", null, "Atomicity ...")), TEACHER_ID);

        assertEquals(GradingStatus.GRADED, response.gradingStatus());
        assertEquals(0, new BigDecimal("7.5").compareTo(response.totalScore()));
        assertEquals("Đủ ý", response.results().getFirst().feedback().strengths());
        verify(submissionRepository, never()).save(any());
    }

    @Test
    void marksFailedWhenAiErrors() {
        givenExercise(essayExercise());
        when(essayGradingService.grade(anyString(), anyString(), any(), anyString()))
                .thenThrow(new IllegalStateException("AI hết hạn mức"));

        ExerciseSubmissionResponse response = service.previewExercise(10L, request(
                new UserAnswer("20", null, "Atomicity ...")), TEACHER_ID);

        assertEquals(GradingStatus.FAILED, response.gradingStatus());
        assertNotNull(response.failureMessage());
        assertNull(response.totalScore());
        verify(submissionRepository, never()).save(any());
    }

    @Test
    void rejectsExerciseOutsideTeacherCourses() {
        when(exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(10L, 7L)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class,
                () -> service.previewExercise(10L, request(), 7L));

        assertEquals(ErrorCode.EXERCISE_NOT_FOUND, exception.getErrorCode());
    }

    @Test
    void rejectsInvalidAnswer() {
        givenExercise(choiceExercise());

        AppException exception = assertThrows(AppException.class, () -> service.previewExercise(10L, request(
                new UserAnswer("12", List.of("30", "31"), null)), TEACHER_ID));

        assertEquals(ErrorCode.SUBMISSION_INVALID_ANSWER, exception.getErrorCode());
    }

    private void givenExercise(Exercise exercise) {
        when(exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(10L, TEACHER_ID))
                .thenReturn(Optional.of(exercise));
    }

    private Exercise exercise(ExerciseType type, BigDecimal maxScore) {
        return Exercise.builder()
                .id(10L).title("Đề nháp").description("Mô tả").exerciseType(type).difficulty(Difficulty.EASY)
                .timeLimit(30).status(ExerciseStatus.DRAFT).maxScore(maxScore)
                .build();
    }

    // Nối câu vào đề với điểm bằng điểm mặc định của câu
    private void link(Exercise exercise, Question question, int orderIndex) {
        exercise.getExerciseQuestions().add(ExerciseQuestion.builder()
                .exercise(exercise).question(question).orderIndex(orderIndex).score(question.getScore()).build());
    }

    private Question choiceQuestion(Long id, QuestionType type, long[] optionIds, boolean[] correct) {
        Question question = Question.builder()
                .id(id).content("Câu " + id)
                .questionType(type).score(new BigDecimal("2")).explanation("Giải thích").build();
        for (int i = 0; i < optionIds.length; i++) {
            question.getOptions().add(Option.builder().id(optionIds[i]).question(question)
                    .orderIndex(i + 1).content("Lựa chọn " + optionIds[i]).isCorrect(correct[i]).build());
        }
        return question;
    }

    private PreviewExerciseRequest request(UserAnswer... answers) {
        return new PreviewExerciseRequest(List.of(answers));
    }
}
