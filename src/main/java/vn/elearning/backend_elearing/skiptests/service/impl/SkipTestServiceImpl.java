package vn.elearning.backend_elearing.skiptests.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.entity.LessonProgress;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotQuestion;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.mapper.SubmissionMapper;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.service.SubmissionAnswerValidator;
import vn.elearning.backend_elearing.exercises.service.SubmissionGrader;
import vn.elearning.backend_elearing.skiptests.dto.response.SkipTestResponse;
import vn.elearning.backend_elearing.skiptests.dto.response.SkipTestStatusResponse;
import vn.elearning.backend_elearing.skiptests.dto.response.SkipTestStatusResponse.LastResult;
import vn.elearning.backend_elearing.skiptests.entity.SkipTest;
import vn.elearning.backend_elearing.skiptests.enums.SkipTestStatus;
import vn.elearning.backend_elearing.skiptests.repository.SkipTestRepository;
import vn.elearning.backend_elearing.skiptests.service.SkipTestFinder;
import vn.elearning.backend_elearing.skiptests.service.SkipTestRules;
import vn.elearning.backend_elearing.skiptests.service.SkipTestRules.Availability;
import vn.elearning.backend_elearing.skiptests.service.SkipTestService;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SkipTestServiceImpl implements SkipTestService {

    static final String TITLE_PREFIX = "Kiểm tra vượt: ";

    private final SkipTestRepository skipTestRepository;
    private final SkipTestFinder skipTestFinder;
    private final QuestionRepository questionRepository;
    private final LessonRepository lessonRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository;
    private final SubmissionMapper submissionMapper;
    private final SubmissionAnswerValidator answerValidator;
    private final SubmissionGrader grader;
    private final Clock clock;

    // Không phải bean; test thay bằng Random có seed
    Random random = new Random();

    @Override
    @Transactional(readOnly = true)
    public SkipTestStatusResponse getStatus(Long userId, Long lessonId) {
        Lesson lesson = requireEnrolledLesson(userId, lessonId);
        Availability availability = availabilityOf(userId, lessonId);
        long questionCount = questionRepository
                .countChoiceQuestionsByLessons(List.of(lessonId), ExerciseStatus.PUBLISHED, SkipTestFinder.CHOICE_TYPES)
                .stream().mapToLong(QuestionRepository.LessonQuestionCount::getQuestionCount).sum();

        Optional<SkipTest> inProgress = skipTestRepository.findFirstByUser_IdAndLesson_IdAndStatusOrderByStartedAtDesc(
                userId, lessonId, SkipTestStatus.IN_PROGRESS);
        LastResult last = latestSubmitted(userId, lessonId)
                .map(t -> new LastResult(String.valueOf(t.getId()), t.getStatus(), t.getCorrectCount(),
                        t.getTotalQuestions(), t.getSubmittedAt()))
                .orElse(null);

        return new SkipTestStatusResponse(lesson.getId(), lesson.getLessonName(), availability.available(),
                availability.reason(), questionCount, SkipTestRules.MAX_QUESTIONS, SkipTestRules.PASS_PERCENT,
                availability.retryAt(), inProgress.map(t -> String.valueOf(t.getId())).orElse(null), last);
    }

    @Override
    @Transactional
    public SkipTestResponse start(Long userId, Long lessonId) {
        Lesson lesson = requireEnrolledLesson(userId, lessonId);
        Optional<SkipTest> existing = skipTestRepository.findFirstByUser_IdAndLesson_IdAndStatusOrderByStartedAtDesc(
                userId, lessonId, SkipTestStatus.IN_PROGRESS);
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        Availability availability = availabilityOf(userId, lessonId);
        switch (availability.reason()) {
            case LESSON_DONE, ALREADY_PROVEN -> throw new AppException(ErrorCode.SKIP_TEST_LESSON_DONE);
            case NOT_ENOUGH_QUESTIONS -> throw new AppException(ErrorCode.SKIP_TEST_NOT_ENOUGH_QUESTIONS);
            case COOLDOWN -> throw new AppException(ErrorCode.SKIP_TEST_COOLDOWN);
            case AVAILABLE -> {
                // tiếp tục
            }
        }

        List<Question> picked = SkipTestRules.pick(questionRepository.findChoiceQuestionsOfLesson(
                lessonId, ExerciseStatus.PUBLISHED, SkipTestFinder.CHOICE_TYPES), random);
        List<SnapshotQuestion> questions = new ArrayList<>();
        for (int i = 0; i < picked.size(); i++) {
            questions.add(submissionMapper.toSnapshotQuestion(picked.get(i), i + 1));
        }
        BigDecimal maxScore = questions.stream().map(SnapshotQuestion::score).reduce(BigDecimal.ZERO, BigDecimal::add);
        SubmissionSnapshot snapshot = SubmissionSnapshot.builder()
                .title(TITLE_PREFIX + lesson.getLessonName())
                .exerciseType(ExerciseType.MULTIPLE_CHOICE)
                .maxScore(maxScore)
                .questions(questions)
                .build();

        SkipTest test = skipTestRepository.save(SkipTest.builder()
                .user(userRepository.getReferenceById(userId))
                .lesson(lesson)
                .status(SkipTestStatus.IN_PROGRESS)
                .snapshot(snapshot)
                .totalQuestions(questions.size())
                .startedAt(clock.instant())
                .build());
        return toResponse(test);
    }

    @Override
    @Transactional
    public SkipTestResponse submit(Long userId, Long testId, List<UserAnswer> answers) {
        SkipTest test = requireOwned(userId, testId);
        if (test.getStatus() != SkipTestStatus.IN_PROGRESS) {
            throw new AppException(ErrorCode.SKIP_TEST_ALREADY_SUBMITTED);
        }
        SubmissionSnapshot snapshot = test.getSnapshot();
        Map<Long, UserAnswer> validated = answerValidator.validate(snapshot, answers);
        List<SnapshotQuestion> graded = grader.gradeChoices(snapshot, validated);
        int correct = (int) graded.stream()
                .filter(q -> q.result() != null && Boolean.TRUE.equals(q.result().correct()))
                .count();

        test.setSnapshot(snapshot.toBuilder().questions(graded).build());
        test.setCorrectCount(correct);
        test.setStatus(SkipTestRules.passed(correct, test.getTotalQuestions())
                ? SkipTestStatus.PASSED : SkipTestStatus.FAILED);
        test.setSubmittedAt(clock.instant());
        skipTestRepository.save(test);
        return toResponse(test);
    }

    @Override
    @Transactional(readOnly = true)
    public SkipTestResponse get(Long userId, Long testId) {
        return toResponse(requireOwned(userId, testId));
    }

    private Availability availabilityOf(Long userId, Long lessonId) {
        boolean done = lessonProgressRepository.findByUserIdAndLessonId(userId, lessonId)
                .map(p -> Boolean.TRUE.equals(p.getIsCompleted()))
                .orElse(false);
        return skipTestFinder.availability(userId, List.of(lessonId), done ? Set.of(lessonId) : Set.of())
                .get(lessonId);
    }

    private Optional<SkipTest> latestSubmitted(Long userId, Long lessonId) {
        Optional<SkipTest> passed = skipTestRepository.findFirstByUser_IdAndLesson_IdAndStatusOrderByStartedAtDesc(
                userId, lessonId, SkipTestStatus.PASSED);
        Optional<SkipTest> failed = skipTestRepository.findFirstByUser_IdAndLesson_IdAndStatusOrderByStartedAtDesc(
                userId, lessonId, SkipTestStatus.FAILED);
        if (passed.isEmpty()) {
            return failed;
        }
        if (failed.isEmpty()) {
            return passed;
        }
        return passed.get().getStartedAt().isAfter(failed.get().getStartedAt()) ? passed : failed;
    }

    private Lesson requireEnrolledLesson(Long userId, Long lessonId) {
        Lesson lesson = lessonRepository.findWithCourseById(lessonId)
                .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
        Long courseId = lesson.getChapter().getCourse().getId();
        if (!enrollmentRepository.existsByUserIdAndCourseId(userId, courseId)) {
            throw new AppException(ErrorCode.PERSONALIZATION_NOT_ENROLLED);
        }
        return lesson;
    }

    private SkipTest requireOwned(Long userId, Long testId) {
        return skipTestRepository.findOwned(testId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.SKIP_TEST_NOT_FOUND));
    }

    private SkipTestResponse toResponse(SkipTest t) {
        boolean done = t.getStatus() != SkipTestStatus.IN_PROGRESS;
        List<SnapshotQuestion> questions = t.getSnapshot().questions();
        Instant retryAt = t.getStatus() == SkipTestStatus.FAILED && t.getSubmittedAt() != null
                ? t.getSubmittedAt().plus(SkipTestRules.RETRY_AFTER) : null;
        Lesson lesson = t.getLesson();
        return new SkipTestResponse(String.valueOf(t.getId()), lesson.getChapter().getCourse().getId(),
                lesson.getId(), lesson.getLessonName(), t.getStatus(), t.getTotalQuestions(), t.getCorrectCount(),
                SkipTestRules.PASS_PERCENT, t.getStartedAt(), t.getSubmittedAt(), retryAt,
                done ? null : questions.stream().map(submissionMapper::toStartQuestion).toList(),
                done ? questions.stream().map(submissionMapper::toQuestionResult).toList() : null);
    }
}
