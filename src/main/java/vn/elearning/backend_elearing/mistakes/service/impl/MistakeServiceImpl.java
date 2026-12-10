package vn.elearning.backend_elearing.mistakes.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotQuestion;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.mapper.SubmissionMapper;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.service.SubmissionAnswerValidator;
import vn.elearning.backend_elearing.exercises.service.SubmissionGrader;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeResponse;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeSummaryResponse;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeSummaryResponse.TopicItem;
import vn.elearning.backend_elearing.mistakes.dto.response.PracticeResponse;
import vn.elearning.backend_elearing.mistakes.entity.PracticeSession;
import vn.elearning.backend_elearing.mistakes.enums.MistakeStatus;
import vn.elearning.backend_elearing.mistakes.enums.PracticeStatus;
import vn.elearning.backend_elearing.mistakes.repository.PracticeSessionRepository;
import vn.elearning.backend_elearing.mistakes.service.MistakeCollector.Mistake;
import vn.elearning.backend_elearing.mistakes.service.MistakeFinder;
import vn.elearning.backend_elearing.mistakes.service.MistakeService;
import vn.elearning.backend_elearing.mistakes.service.PracticeSetBuilder;
import vn.elearning.backend_elearing.mistakes.service.PracticeSetBuilder.Candidate;
import vn.elearning.backend_elearing.mistakes.service.PracticeSetBuilder.Target;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MistakeServiceImpl implements MistakeService {

    static final int MAX_PAGE_SIZE = 50;
    static final String PRACTICE_TITLE = "Ôn tập lỗi sai";
    private static final Set<QuestionType> CHOICE_TYPES = Set.of(QuestionType.SINGLE_CHOICE, QuestionType.MULTIPLE_CHOICE);

    private final MistakeFinder mistakeFinder;
    private final PracticeSessionRepository practiceSessionRepository;
    private final QuestionRepository questionRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository;
    private final SubmissionMapper submissionMapper;
    private final SubmissionAnswerValidator answerValidator;
    private final SubmissionGrader grader;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MistakeResponse> getMistakes(Long userId, Long courseId, String tag, MistakeStatus status,
                                                     int page, int size) {
        if (page <= 0 || size <= 0 || size > MAX_PAGE_SIZE) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        if (courseId != null) {
            requireEnrolledCourse(userId, courseId);
        }
        String tagFilter = tag == null || tag.isBlank() ? null : MasteryCalculator.normalizeTag(tag);
        List<Mistake> filtered = mistakeFinder.find(userId, courseId).stream()
                .filter(m -> status == null || m.status() == status)
                .filter(m -> tagFilter == null || tagFilter.equals(m.tag()))
                .toList();

        int from = Math.min((page - 1) * size, filtered.size());
        int to = Math.min(from + size, filtered.size());
        List<MistakeResponse> content = filtered.subList(from, to).stream().map(this::toResponse).toList();
        int totalPages = (int) Math.ceil(filtered.size() / (double) size);
        return new PageResponse<>(content, page, size, filtered.size(), totalPages);
    }

    @Override
    @Transactional(readOnly = true)
    public MistakeSummaryResponse getSummary(Long userId, Long courseId) {
        if (courseId != null) {
            requireEnrolledCourse(userId, courseId);
        }
        List<Mistake> mistakes = mistakeFinder.find(userId, courseId);
        Map<String, List<Mistake>> byTopic = mistakes.stream()
                .collect(Collectors.groupingBy(m -> m.courseId() + "|" + m.tag(), LinkedHashMap::new,
                        Collectors.toList()));
        List<TopicItem> topics = byTopic.values().stream()
                .map(group -> {
                    Mistake first = group.get(0);
                    int open = countOpen(group);
                    return new TopicItem(first.courseId(), first.courseTitle(), first.tag(), group.size(), open,
                            group.size() - open);
                })
                .sorted(Comparator.comparingInt(TopicItem::open).reversed()
                        .thenComparing(Comparator.comparingInt(TopicItem::total).reversed())
                        .thenComparing(TopicItem::tag))
                .toList();
        int open = countOpen(mistakes);
        return new MistakeSummaryResponse(mistakes.size(), open, mistakes.size() - open, topics);
    }

    @Override
    @Transactional
    public PracticeResponse createPractice(Long userId, Long courseId, String tag) {
        Course course = requireEnrolledCourse(userId, courseId);
        var existing = practiceSessionRepository.findFirstByUser_IdAndCourse_IdAndStatusOrderByStartedAtDesc(
                userId, courseId, PracticeStatus.IN_PROGRESS);
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        MistakeFinder.Analysis analysis = mistakeFinder.analyze(userId, courseId);
        List<Mistake> open = analysis.mistakes().stream()
                .filter(m -> m.status() == MistakeStatus.OPEN)
                .toList();
        Map<Long, Question> openQuestions = questionRepository.findAllById(
                        open.stream().map(Mistake::questionId).toList()).stream()
                .collect(Collectors.toMap(Question::getId, Function.identity()));
        List<Target> targets = open.stream()
                .map(m -> new Target(m.questionId(), m.tag(),
                        openQuestions.containsKey(m.questionId()) ? openQuestions.get(m.questionId()).getDifficulty() : null))
                .toList();

        Map<Long, Question> bank = questionRepository
                .findByCourse_IdAndDeletedAtIsNullAndQuestionTypeIn(courseId, CHOICE_TYPES).stream()
                .collect(Collectors.toMap(Question::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        List<Candidate> candidates = bank.values().stream()
                .map(q -> new Candidate(q.getId(), q.getTag(), q.getDifficulty()))
                .toList();

        List<Long> picked = PracticeSetBuilder.build(targets, candidates, analysis.attemptedQuestionIds(), tag);
        if (picked.isEmpty()) {
            throw new AppException(ErrorCode.PRACTICE_NOTHING_TO_PRACTICE);
        }

        List<SnapshotQuestion> questions = new ArrayList<>();
        for (int i = 0; i < picked.size(); i++) {
            questions.add(submissionMapper.toSnapshotQuestion(bank.get(picked.get(i)), i + 1));
        }
        BigDecimal maxScore = questions.stream().map(SnapshotQuestion::score).reduce(BigDecimal.ZERO, BigDecimal::add);
        SubmissionSnapshot snapshot = SubmissionSnapshot.builder()
                .title(PRACTICE_TITLE)
                .exerciseType(ExerciseType.MULTIPLE_CHOICE)
                .maxScore(maxScore)
                .questions(questions)
                .build();

        PracticeSession session = practiceSessionRepository.save(PracticeSession.builder()
                .user(userRepository.getReferenceById(userId))
                .course(course)
                .status(PracticeStatus.IN_PROGRESS)
                .snapshot(snapshot)
                .totalQuestions(questions.size())
                .startedAt(clock.instant())
                .build());
        return toResponse(session);
    }

    @Override
    @Transactional
    public PracticeResponse submitPractice(Long userId, Long sessionId, List<UserAnswer> answers) {
        PracticeSession session = requireOwnedSession(userId, sessionId);
        if (session.getStatus() == PracticeStatus.COMPLETED) {
            throw new AppException(ErrorCode.PRACTICE_ALREADY_SUBMITTED);
        }
        SubmissionSnapshot snapshot = session.getSnapshot();
        Map<Long, UserAnswer> validated = answerValidator.validate(snapshot, answers);

        // Câu đang sai trước lượt này, để đếm số câu sửa được
        Set<Long> openBefore = mistakeFinder.find(userId, session.getCourse().getId()).stream()
                .filter(m -> m.status() == MistakeStatus.OPEN)
                .map(Mistake::questionId)
                .collect(Collectors.toSet());

        List<SnapshotQuestion> graded = grader.gradeChoices(snapshot, validated);
        List<SnapshotQuestion> correct = graded.stream()
                .filter(q -> q.result() != null && Boolean.TRUE.equals(q.result().correct()))
                .toList();
        BigDecimal score = graded.stream()
                .map(q -> q.result() == null ? BigDecimal.ZERO : q.result().earnedScore())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        session.setSnapshot(snapshot.toBuilder().questions(graded).build());
        session.setCorrectCount(correct.size());
        session.setFixedCount((int) correct.stream().filter(q -> openBefore.contains(q.questionId())).count());
        session.setStatus(PracticeStatus.COMPLETED);
        session.setSubmittedAt(clock.instant());
        practiceSessionRepository.save(session);
        return toResponse(session);
    }

    @Override
    @Transactional(readOnly = true)
    public PracticeResponse getPractice(Long userId, Long sessionId) {
        return toResponse(requireOwnedSession(userId, sessionId));
    }

    private PracticeSession requireOwnedSession(Long userId, Long sessionId) {
        return practiceSessionRepository.findOwned(sessionId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.PRACTICE_NOT_FOUND));
    }

    private Course requireEnrolledCourse(Long userId, Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
        if (!enrollmentRepository.existsByUserIdAndCourseId(userId, courseId)) {
            throw new AppException(ErrorCode.PERSONALIZATION_NOT_ENROLLED);
        }
        return course;
    }

    private MistakeResponse toResponse(Mistake m) {
        SnapshotQuestion q = m.lastWrong();
        return new MistakeResponse(String.valueOf(m.questionId()), m.courseId(), m.courseTitle(), m.lessonId(),
                m.lessonName(), m.tag(), q.questionType(), m.status(), m.wrongCount(), m.attemptCount(),
                m.lastWrongAt(), submissionMapper.toQuestionResult(q));
    }

    private PracticeResponse toResponse(PracticeSession s) {
        boolean done = s.getStatus() == PracticeStatus.COMPLETED;
        List<SnapshotQuestion> questions = s.getSnapshot().questions();
        return new PracticeResponse(String.valueOf(s.getId()), s.getCourse().getId(), s.getCourse().getTitle(),
                s.getStatus(), s.getTotalQuestions(), s.getCorrectCount(), s.getFixedCount(), s.getStartedAt(),
                s.getSubmittedAt(),
                done ? null : questions.stream().map(submissionMapper::toStartQuestion).toList(),
                done ? questions.stream().map(submissionMapper::toQuestionResult).toList() : null);
    }

    private static int countOpen(List<Mistake> mistakes) {
        return (int) mistakes.stream().filter(m -> m.status() == MistakeStatus.OPEN).count();
    }
}
