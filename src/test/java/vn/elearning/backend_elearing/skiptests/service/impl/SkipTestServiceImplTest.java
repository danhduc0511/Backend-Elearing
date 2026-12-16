package vn.elearning.backend_elearing.skiptests.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.ai.service.EssayGradingService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.entity.LessonProgress;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.entity.Option;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.mapper.SubmissionMapper;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository.LessonQuestionCount;
import vn.elearning.backend_elearing.exercises.service.SubmissionAnswerValidator;
import vn.elearning.backend_elearing.exercises.service.SubmissionGrader;
import vn.elearning.backend_elearing.skiptests.dto.response.SkipTestResponse;
import vn.elearning.backend_elearing.skiptests.dto.response.SkipTestStatusResponse;
import vn.elearning.backend_elearing.skiptests.entity.SkipTest;
import vn.elearning.backend_elearing.skiptests.enums.SkipTestStatus;
import vn.elearning.backend_elearing.skiptests.repository.SkipTestRepository;
import vn.elearning.backend_elearing.skiptests.repository.SkipTestRepository.LastSubmitted;
import vn.elearning.backend_elearing.skiptests.service.SkipTestFinder;
import vn.elearning.backend_elearing.skiptests.service.SkipTestRules.Reason;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SkipTestServiceImplTest {

    private static final Long USER_ID = 42L;
    private static final Long LESSON_ID = 11L;
    private static final Instant NOW = Instant.parse("2026-12-10T03:00:00Z");

    private SkipTestRepository skipTestRepository;
    private QuestionRepository questionRepository;
    private LessonProgressRepository progressRepository;
    private EnrollmentRepository enrollmentRepository;
    private SkipTestServiceImpl service;
    private Lesson lesson;
    private List<Question> bank;

    @BeforeEach
    void setUp() {
        skipTestRepository = mock(SkipTestRepository.class);
        questionRepository = mock(QuestionRepository.class);
        progressRepository = mock(LessonProgressRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        LessonRepository lessonRepository = mock(LessonRepository.class);
        UserRepository userRepository = mock(UserRepository.class);

        Course course = new Course();
        course.setId(1L);
        lesson = Lesson.builder().id(LESSON_ID).lessonName("Truy vấn cơ bản")
                .chapter(Chapter.builder().id(100L).course(course).build()).build();
        when(lessonRepository.findWithCourseById(LESSON_ID)).thenReturn(Optional.of(lesson));
        when(enrollmentRepository.existsByUserIdAndCourseId(USER_ID, 1L)).thenReturn(true);
        when(userRepository.getReferenceById(USER_ID)).thenReturn(new User());
        when(progressRepository.findByUserIdAndLessonId(USER_ID, LESSON_ID)).thenReturn(Optional.empty());
        when(skipTestRepository.findFirstByUser_IdAndLesson_IdAndStatusOrderByStartedAtDesc(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(skipTestRepository.save(any(SkipTest.class))).thenAnswer(inv -> {
            SkipTest t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(5L);
            }
            return t;
        });

        bank = LongStream.rangeClosed(1, 12).mapToObj(SkipTestServiceImplTest::question).toList();
        givenBank(bank);

        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        SkipTestFinder finder = new SkipTestFinder(skipTestRepository, questionRepository, clock);
        service = new SkipTestServiceImpl(skipTestRepository, finder, questionRepository, lessonRepository,
                progressRepository, enrollmentRepository, userRepository, new SubmissionMapper(),
                new SubmissionAnswerValidator(), new SubmissionGrader(mock(EssayGradingService.class), null), clock);
        service.random = new Random(1);
    }

    @Test
    void startPicksTenQuestionsWithoutAnswers() {
        SkipTestResponse response = service.start(USER_ID, LESSON_ID);

        assertThat(response.status()).isEqualTo(SkipTestStatus.IN_PROGRESS);
        assertThat(response.totalQuestions()).isEqualTo(10);
        assertThat(response.questions()).hasSize(10);
        assertThat(response.results()).isNull();
        assertThat(response.passPercent()).isEqualTo(80);
    }

    @Test
    void startReturnsInProgressTest() {
        SkipTest existing = test(SkipTestStatus.IN_PROGRESS, 3);
        when(skipTestRepository.findFirstByUser_IdAndLesson_IdAndStatusOrderByStartedAtDesc(
                USER_ID, LESSON_ID, SkipTestStatus.IN_PROGRESS)).thenReturn(Optional.of(existing));

        assertThat(service.start(USER_ID, LESSON_ID).testId()).isEqualTo("9");
        verify(skipTestRepository, never()).save(any());
    }

    @Test
    void startRejectsWhenNotAllowed() {
        when(enrollmentRepository.existsByUserIdAndCourseId(USER_ID, 1L)).thenReturn(false);
        assertCode(() -> service.start(USER_ID, LESSON_ID), ErrorCode.PERSONALIZATION_NOT_ENROLLED);
        when(enrollmentRepository.existsByUserIdAndCourseId(USER_ID, 1L)).thenReturn(true);

        givenBank(bank.subList(0, 2));
        assertCode(() -> service.start(USER_ID, LESSON_ID), ErrorCode.SKIP_TEST_NOT_ENOUGH_QUESTIONS);
        givenBank(bank);

        when(progressRepository.findByUserIdAndLessonId(USER_ID, LESSON_ID))
                .thenReturn(Optional.of(LessonProgress.builder().isCompleted(true).build()));
        assertCode(() -> service.start(USER_ID, LESSON_ID), ErrorCode.SKIP_TEST_LESSON_DONE);
        when(progressRepository.findByUserIdAndLessonId(USER_ID, LESSON_ID)).thenReturn(Optional.empty());

        when(skipTestRepository.findLastSubmittedByLessons(eq(USER_ID), anyCollection(), eq(SkipTestStatus.FAILED)))
                .thenReturn(List.of(lastSubmitted(NOW.minusSeconds(3600))));
        assertCode(() -> service.start(USER_ID, LESSON_ID), ErrorCode.SKIP_TEST_COOLDOWN);
    }

    @Test
    void submitPassesAtEightyPercent() {
        SkipTestResponse started = service.start(USER_ID, LESSON_ID);
        SkipTest saved = savedTest();
        when(skipTestRepository.findOwned(5L, USER_ID)).thenReturn(Optional.of(saved));

        // Đúng 8/10: chọn đáp án đúng (id*10+1) cho 8 câu đầu, sai cho 2 câu cuối
        List<UserAnswer> answers = new ArrayList<>();
        for (int i = 0; i < started.questions().size(); i++) {
            long qid = Long.parseLong(started.questions().get(i).id());
            answers.add(new UserAnswer(String.valueOf(qid), List.of(String.valueOf(qid * 10 + (i < 8 ? 1 : 2))),
                    null));
        }
        SkipTestResponse result = service.submit(USER_ID, 5L, answers);

        assertThat(result.status()).isEqualTo(SkipTestStatus.PASSED);
        assertThat(result.correctCount()).isEqualTo(8);
        assertThat(result.retryAt()).isNull();
        assertThat(result.results()).hasSize(10);
    }

    @Test
    void submitFailsBelowThresholdAndGivesRetryTime() {
        service.start(USER_ID, LESSON_ID);
        SkipTest saved = savedTest();
        when(skipTestRepository.findOwned(5L, USER_ID)).thenReturn(Optional.of(saved));

        SkipTestResponse result = service.submit(USER_ID, 5L, List.of());

        assertThat(result.status()).isEqualTo(SkipTestStatus.FAILED);
        assertThat(result.correctCount()).isZero();
        assertThat(result.retryAt()).isEqualTo(NOW.plusSeconds(24 * 3600));
    }

    @Test
    void submitRejectsOthersAndResubmit() {
        when(skipTestRepository.findOwned(5L, USER_ID)).thenReturn(Optional.empty());
        assertCode(() -> service.submit(USER_ID, 5L, List.of()), ErrorCode.SKIP_TEST_NOT_FOUND);

        when(skipTestRepository.findOwned(9L, USER_ID)).thenReturn(Optional.of(test(SkipTestStatus.PASSED, 3)));
        assertCode(() -> service.submit(USER_ID, 9L, List.of()), ErrorCode.SKIP_TEST_ALREADY_SUBMITTED);
    }

    @Test
    void statusShowsProvenAndLastResult() {
        when(skipTestRepository.findLessonIdsByStatus(eq(USER_ID), anyCollection(), eq(SkipTestStatus.PASSED)))
                .thenReturn(List.of(LESSON_ID));
        SkipTest passed = test(SkipTestStatus.PASSED, 3);
        passed.setCorrectCount(3);
        passed.setSubmittedAt(NOW);
        when(skipTestRepository.findFirstByUser_IdAndLesson_IdAndStatusOrderByStartedAtDesc(
                USER_ID, LESSON_ID, SkipTestStatus.PASSED)).thenReturn(Optional.of(passed));

        SkipTestStatusResponse status = service.getStatus(USER_ID, LESSON_ID);

        assertThat(status.available()).isFalse();
        assertThat(status.reason()).isEqualTo(Reason.ALREADY_PROVEN);
        assertThat(status.questionCount()).isEqualTo(12);
        assertThat(status.lastResult().status()).isEqualTo(SkipTestStatus.PASSED);
        assertThat(status.inProgressTestId()).isNull();
    }

    private SkipTest savedTest() {
        var captor = org.mockito.ArgumentCaptor.forClass(SkipTest.class);
        verify(skipTestRepository).save(captor.capture());
        return captor.getValue();
    }

    private SkipTest test(SkipTestStatus status, int total) {
        SkipTest t = SkipTest.builder().id(9L).lesson(lesson).status(status).totalQuestions(total)
                .startedAt(NOW).build();
        service.random = new Random(1);
        // Snapshot thật để toResponse chạy được
        t.setSnapshot(vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.builder()
                .title("x").questions(bank.subList(0, total).stream()
                        .map(q -> new SubmissionMapper().toSnapshotQuestion(q, 1)).toList())
                .maxScore(BigDecimal.valueOf(total)).build());
        return t;
    }

    private void givenBank(List<Question> questions) {
        when(questionRepository.findChoiceQuestionsOfLesson(eq(LESSON_ID), eq(ExerciseStatus.PUBLISHED), any()))
                .thenReturn(questions);
        when(questionRepository.countChoiceQuestionsByLessons(anyCollection(), eq(ExerciseStatus.PUBLISHED), any()))
                .thenReturn(List.of(count(questions.size())));
    }

    private static void assertCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOf(AppException.class).extracting("errorCode").isEqualTo(code);
    }

    private static LessonQuestionCount count(long n) {
        return new LessonQuestionCount() {
            public Long getLessonId() {
                return LESSON_ID;
            }

            public Long getQuestionCount() {
                return n;
            }
        };
    }

    private static LastSubmitted lastSubmitted(Instant at) {
        return new LastSubmitted() {
            public Long getLessonId() {
                return LESSON_ID;
            }

            public Instant getSubmittedAt() {
                return at;
            }
        };
    }

    private static Question question(long id) {
        Question q = Question.builder().id(id).questionType(QuestionType.SINGLE_CHOICE).content("Câu " + id)
                .score(BigDecimal.ONE).build();
        q.getOptions().add(Option.builder().id(id * 10 + 1).orderIndex(1).content("Đúng").isCorrect(true).question(q).build());
        q.getOptions().add(Option.builder().id(id * 10 + 2).orderIndex(2).content("Sai").isCorrect(false).question(q).build());
        return q;
    }
}
