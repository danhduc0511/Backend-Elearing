package vn.elearning.backend_elearing.mistakes.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.entity.Option;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.mapper.SubmissionMapper;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.service.SubmissionAnswerValidator;
import vn.elearning.backend_elearing.exercises.service.SubmissionGrader;
import vn.elearning.backend_elearing.ai.service.EssayGradingService;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeResponse;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeSummaryResponse;
import vn.elearning.backend_elearing.mistakes.dto.response.PracticeResponse;
import vn.elearning.backend_elearing.mistakes.entity.PracticeSession;
import vn.elearning.backend_elearing.mistakes.enums.MistakeStatus;
import vn.elearning.backend_elearing.mistakes.enums.PracticeStatus;
import vn.elearning.backend_elearing.mistakes.repository.PracticeSessionRepository;
import vn.elearning.backend_elearing.mistakes.service.MistakeCollector.Mistake;
import vn.elearning.backend_elearing.mistakes.service.MistakeFinder;
import vn.elearning.backend_elearing.mistakes.service.MistakeFinder.Analysis;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static vn.elearning.backend_elearing.mistakes.MistakeFixtures.choice;

class MistakeServiceImplTest {

    private static final Long USER_ID = 42L;
    private static final Long COURSE_ID = 1L;
    private static final Instant NOW = Instant.parse("2026-12-10T03:00:00Z");

    private MistakeFinder finder;
    private PracticeSessionRepository sessionRepository;
    private QuestionRepository questionRepository;
    private EnrollmentRepository enrollmentRepository;
    private MistakeServiceImpl service;
    private Course course;

    @BeforeEach
    void setUp() {
        finder = mock(MistakeFinder.class);
        sessionRepository = mock(PracticeSessionRepository.class);
        questionRepository = mock(QuestionRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        CourseRepository courseRepository = mock(CourseRepository.class);
        UserRepository userRepository = mock(UserRepository.class);

        course = new Course();
        course.setId(COURSE_ID);
        course.setTitle("Khóa SQL");
        when(courseRepository.findById(COURSE_ID)).thenReturn(Optional.of(course));
        when(enrollmentRepository.existsByUserIdAndCourseId(USER_ID, COURSE_ID)).thenReturn(true);
        when(userRepository.getReferenceById(USER_ID)).thenReturn(new User());
        when(sessionRepository.save(any(PracticeSession.class))).thenAnswer(inv -> {
            PracticeSession s = inv.getArgument(0);
            if (s.getId() == null) {
                s.setId(7L);
            }
            return s;
        });

        service = new MistakeServiceImpl(finder, sessionRepository, questionRepository, courseRepository,
                enrollmentRepository, userRepository, new SubmissionMapper(), new SubmissionAnswerValidator(),
                new SubmissionGrader(mock(EssayGradingService.class), null), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    // ---- Sổ lỗi sai ----

    @Test
    void listRejectsCourseNotEnrolled() {
        when(enrollmentRepository.existsByUserIdAndCourseId(USER_ID, COURSE_ID)).thenReturn(false);

        assertThatThrownBy(() -> service.getMistakes(USER_ID, COURSE_ID, null, null, 1, 10))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PERSONALIZATION_NOT_ENROLLED);
        verifyNoInteractions(finder);
    }

    @Test
    void listRejectsBadPaging() {
        assertThatThrownBy(() -> service.getMistakes(USER_ID, null, null, null, 0, 10))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_REQUEST);
        assertThatThrownBy(() -> service.getMistakes(USER_ID, null, null, null, 1, 51))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    void listFiltersByStatusAndTagThenPages() {
        when(finder.find(USER_ID, null)).thenReturn(List.of(
                mistake(1, "JOIN", MistakeStatus.OPEN),
                mistake(2, "JOIN", MistakeStatus.OPEN),
                mistake(3, "INDEX", MistakeStatus.OPEN),
                mistake(4, "JOIN", MistakeStatus.FIXED)));

        PageResponse<MistakeResponse> page2 = service.getMistakes(USER_ID, null, " JOIN ", MistakeStatus.OPEN, 2, 1);

        assertThat(page2.totalElements()).isEqualTo(2);
        assertThat(page2.totalPages()).isEqualTo(2);
        assertThat(page2.content()).singleElement().satisfies(m -> {
            assertThat(m.questionId()).isEqualTo("2");
            assertThat(m.lastWrongAttempt().userSelectedOptionIds()).containsExactly("22");
            assertThat(m.lastWrongAttempt().correctOptionIds()).containsExactly("21");
            assertThat(m.lastWrongAttempt().explanation()).isEqualTo("Giải thích 2");
        });
    }

    @Test
    void summaryCountsByTopicMostOpenFirst() {
        when(finder.find(USER_ID, null)).thenReturn(List.of(
                mistake(1, "INDEX", MistakeStatus.FIXED),
                mistake(2, "JOIN", MistakeStatus.OPEN),
                mistake(3, "JOIN", MistakeStatus.OPEN),
                mistake(4, "INDEX", MistakeStatus.OPEN)));

        MistakeSummaryResponse summary = service.getSummary(USER_ID, null);

        assertThat(summary.totalMistakes()).isEqualTo(4);
        assertThat(summary.openCount()).isEqualTo(3);
        assertThat(summary.fixedCount()).isEqualTo(1);
        assertThat(summary.topics()).extracting(MistakeSummaryResponse.TopicItem::tag).containsExactly("JOIN", "INDEX");
        assertThat(summary.topics().get(1)).satisfies(t -> {
            assertThat(t.total()).isEqualTo(2);
            assertThat(t.open()).isEqualTo(1);
            assertThat(t.fixed()).isEqualTo(1);
        });
    }

    // ---- Bộ ôn tập ----

    @Test
    void createReturnsExistingSessionInProgress() {
        PracticeSession existing = session(PracticeStatus.IN_PROGRESS, choice(1, null));
        when(sessionRepository.findFirstByUser_IdAndCourse_IdAndStatusOrderByStartedAtDesc(
                USER_ID, COURSE_ID, PracticeStatus.IN_PROGRESS)).thenReturn(Optional.of(existing));

        PracticeResponse response = service.createPractice(USER_ID, COURSE_ID, null);

        assertThat(response.sessionId()).isEqualTo("7");
        verify(sessionRepository, never()).save(any());
        verifyNoInteractions(finder);
    }

    @Test
    void createBuildsSessionWithoutRevealingAnswers() {
        when(finder.analyze(USER_ID, COURSE_ID)).thenReturn(new Analysis(
                List.of(mistake(1, "JOIN", MistakeStatus.OPEN), mistake(2, "JOIN", MistakeStatus.FIXED)),
                Set.of(1L, 2L)));
        Question q1 = question(1, "JOIN", Difficulty.MEDIUM);
        Question q3 = question(3, "JOIN", Difficulty.EASY);
        when(questionRepository.findAllById(any())).thenReturn(List.of(q1));
        when(questionRepository.findByCourse_IdAndDeletedAtIsNullAndQuestionTypeIn(eq(COURSE_ID), anyCollection()))
                .thenReturn(List.of(q1, question(2, "JOIN", Difficulty.EASY), q3));

        PracticeResponse response = service.createPractice(USER_ID, COURSE_ID, null);

        ArgumentCaptor<PracticeSession> saved = ArgumentCaptor.forClass(PracticeSession.class);
        verify(sessionRepository).save(saved.capture());
        SubmissionSnapshot snapshot = saved.getValue().getSnapshot();
        assertThat(snapshot.exerciseType()).isEqualTo(ExerciseType.MULTIPLE_CHOICE);
        assertThat(snapshot.questions()).extracting(SubmissionSnapshot.SnapshotQuestion::questionId)
                .containsExactly(1L, 3L);
        assertThat(saved.getValue().getStartedAt()).isEqualTo(NOW);

        assertThat(response.status()).isEqualTo(PracticeStatus.IN_PROGRESS);
        assertThat(response.totalQuestions()).isEqualTo(2);
        assertThat(response.results()).isNull();
        assertThat(response.questions()).hasSize(2);
        assertThat(response.questions().get(0).options()).allSatisfy(o -> assertThat(o.toString()).doesNotContain("correct"));
    }

    @Test
    void createFailsWhenNothingToPractice() {
        when(finder.analyze(USER_ID, COURSE_ID)).thenReturn(new Analysis(
                List.of(mistake(1, "JOIN", MistakeStatus.FIXED)), Set.of(1L)));
        when(questionRepository.findAllById(any())).thenReturn(List.of());
        when(questionRepository.findByCourse_IdAndDeletedAtIsNullAndQuestionTypeIn(eq(COURSE_ID), anyCollection()))
                .thenReturn(List.of(question(1, "JOIN", Difficulty.EASY)));

        assertThatThrownBy(() -> service.createPractice(USER_ID, COURSE_ID, null))
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_NOTHING_TO_PRACTICE);
    }

    @Test
    void submitOfOtherUsersSessionIsNotFound() {
        when(sessionRepository.findOwned(7L, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.submitPractice(USER_ID, 7L, List.of()))
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_NOT_FOUND);
    }

    @Test
    void submitTwiceIsRejected() {
        when(sessionRepository.findOwned(7L, USER_ID))
                .thenReturn(Optional.of(session(PracticeStatus.COMPLETED, choice(1, true))));

        assertThatThrownBy(() -> service.submitPractice(USER_ID, 7L, List.of()))
                .extracting("errorCode").isEqualTo(ErrorCode.PRACTICE_ALREADY_SUBMITTED);
    }

    @Test
    void submitRejectsAnswerForQuestionOutsideSession() {
        when(sessionRepository.findOwned(7L, USER_ID))
                .thenReturn(Optional.of(session(PracticeStatus.IN_PROGRESS, choice(1, null))));

        assertThatThrownBy(() -> service.submitPractice(USER_ID, 7L,
                List.of(new UserAnswer("99", List.of("991"), null))))
                .extracting("errorCode").isEqualTo(ErrorCode.SUBMISSION_INVALID_ANSWER);
    }

    @Test
    void submitGradesAndCountsFixedMistakes() {
        PracticeSession session = session(PracticeStatus.IN_PROGRESS, choice(1, null), choice(2, null), choice(3, null));
        when(sessionRepository.findOwned(7L, USER_ID)).thenReturn(Optional.of(session));
        // Câu 1, 2 đang sai; câu 3 là câu mới cùng chủ đề
        when(finder.find(USER_ID, COURSE_ID)).thenReturn(List.of(
                mistake(1, "JOIN", MistakeStatus.OPEN), mistake(2, "JOIN", MistakeStatus.OPEN)));

        PracticeResponse response = service.submitPractice(USER_ID, 7L, List.of(
                new UserAnswer("1", List.of("11"), null),   // đúng, sửa được
                new UserAnswer("2", List.of("22"), null),   // vẫn sai
                new UserAnswer("3", List.of("31"), null))); // đúng, không phải câu đang sai

        assertThat(response.status()).isEqualTo(PracticeStatus.COMPLETED);
        assertThat(response.correctCount()).isEqualTo(2);
        assertThat(response.fixedCount()).isEqualTo(1);
        assertThat(response.submittedAt()).isEqualTo(NOW);
        assertThat(response.questions()).isNull();
        assertThat(response.results()).extracting(r -> r.isCorrect()).containsExactly(true, false, true);
        verify(sessionRepository).save(session);
    }

    // ---- Dữ liệu dựng ----

    private static Mistake mistake(long id, String tag, MistakeStatus status) {
        return new Mistake(id, COURSE_ID, "Khóa SQL", 5L, "Bài JOIN", tag, choice(id, false),
                NOW.minusSeconds(id), 1, 1, status);
    }

    private PracticeSession session(PracticeStatus status, SubmissionSnapshot.SnapshotQuestion... questions) {
        return PracticeSession.builder()
                .id(7L)
                .course(course)
                .status(status)
                .snapshot(SubmissionSnapshot.builder()
                        .exerciseType(ExerciseType.MULTIPLE_CHOICE)
                        .questions(List.of(questions))
                        .build())
                .totalQuestions(questions.length)
                .startedAt(NOW)
                .build();
    }

    private static Question question(long id, String tag, Difficulty difficulty) {
        Question q = Question.builder()
                .id(id)
                .questionType(QuestionType.SINGLE_CHOICE)
                .content("Câu " + id)
                .score(BigDecimal.ONE)
                .difficulty(difficulty)
                .tag(tag)
                .build();
        q.getOptions().add(Option.builder().id(id * 10 + 1).orderIndex(1).content("Đúng").isCorrect(true).question(q).build());
        q.getOptions().add(Option.builder().id(id * 10 + 2).orderIndex(2).content("Sai").isCorrect(false).question(q).build());
        return q;
    }
}
