package vn.elearning.backend_elearing.exercises.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.exercises.dto.response.CourseExerciseStatsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseStatsDetailResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseStatsRowResponse;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository.ExerciseScoreAggregate;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository.ScoreAggregate;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.exercises.service.ExerciseAccess;
import vn.elearning.backend_elearing.exercises.service.ExerciseStatisticsService;
import vn.elearning.backend_elearing.exercises.service.PagingRules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExerciseStatisticsServiceImpl implements ExerciseStatisticsService {

    // Đạt khi điểm thang 10 từ 5 trở lên
    static final BigDecimal PASS_SCORE = BigDecimal.valueOf(5);
    static final int MAX_PAGE_SIZE = 50;
    static final int CONTENT_MAX_LENGTH = 200;
    private static final int BUCKETS = 10;
    private static final BigDecimal TEN = BigDecimal.TEN;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final Set<QuestionType> CHOICE_TYPES = Set.of(QuestionType.SINGLE_CHOICE, QuestionType.MULTIPLE_CHOICE);

    private final ExerciseAccess exerciseAccess;
    private final QuestionRepository questionRepository;
    private final ExerciseRepository exerciseRepository;
    private final ExerciseSubmissionRepository submissionRepository;

    // Tổng quan câu hỏi, đề và lượt làm bài của một khóa
    @Override
    @Transactional(readOnly = true)
    public CourseExerciseStatsResponse getCourseStats(Long courseId, Long userId) {
        // 1. Chỉ giảng viên chủ khóa
        exerciseAccess.requireTeacher(userId);
        Course course = exerciseAccess.findOwnedCourse(courseId, userId);

        // 2. Câu hỏi: một query theo cặp (loại, độ khó), cộng dồn từng chiều
        Map<QuestionType, Long> byType = zeroMap(QuestionType.class);
        Map<Difficulty, Long> byDifficulty = zeroMap(Difficulty.class);
        long totalQuestions = 0;
        for (QuestionRepository.TypeDifficultyCount row : questionRepository.countByTypeAndDifficulty(courseId)) {
            long count = row.getQuestionCount();
            byType.merge(row.getQuestionType(), count, Long::sum);
            byDifficulty.merge(row.getDifficulty(), count, Long::sum);
            totalQuestions += count;
        }

        // 3. Đề theo trạng thái
        Map<ExerciseStatus, Long> byStatus = zeroMap(ExerciseStatus.class);
        long totalExercises = 0;
        for (ExerciseRepository.StatusCount row : exerciseRepository.countByStatusOfCourse(courseId)) {
            byStatus.put(row.getStatus(), row.getExerciseCount());
            totalExercises += row.getExerciseCount();
        }

        // 4. Lượt đã chấm và lượt còn chờ chấm
        ScoreAggregate scores = submissionRepository.aggregateByCourse(
                courseId, SubmissionStatus.COMPLETED, GradingStatus.GRADED, PASS_SCORE);
        long pending = submissionRepository.countByExercise_Lesson_Chapter_Course_IdAndStatusAndGradingStatusIn(
                courseId, SubmissionStatus.COMPLETED, List.of(GradingStatus.PENDING, GradingStatus.FAILED));
        long attempts = longOf(scores.getAttempts());

        return CourseExerciseStatsResponse.builder()
                .courseId(String.valueOf(course.getId()))
                .courseTitle(course.getTitle())
                .questions(new CourseExerciseStatsResponse.QuestionStats(totalQuestions, byType, byDifficulty))
                .exercises(new CourseExerciseStatsResponse.ExerciseStats(totalExercises, byStatus))
                .submissions(CourseExerciseStatsResponse.SubmissionStats.builder()
                        .attempts(attempts)
                        .students(longOf(scores.getStudents()))
                        .avgScore(scale(scores.getAvgScore()))
                        .passRate(percent(longOf(scores.getPassed()), attempts))
                        .pendingGrading(pending)
                        .build())
                .build();
    }

    // Bảng thống kê từng đề của khóa, đề mới tạo trước
    @Override
    @Transactional(readOnly = true)
    public PageResponse<ExerciseStatsRowResponse> getExerciseRows(
            Long courseId, ExerciseStatus status, Long lessonId, int page, int size, Long userId) {
        // 1. Kiểm tra phân trang, quyền chủ khóa
        Pageable pageable = PagingRules.pageable(page, size, MAX_PAGE_SIZE, "createdAt", "desc", Set.of("createdAt"));
        exerciseAccess.requireTeacher(userId);
        exerciseAccess.findOwnedCourse(courseId, userId);

        // 2. Trang đề (đã fetch bài học → chương → khóa)
        Page<Exercise> exercises = exerciseRepository.search(userId, courseId, lessonId, status, null, null, pageable);
        List<Long> ids = exercises.getContent().stream().map(Exercise::getId).toList();
        if (ids.isEmpty()) {
            return PageResponse.from(exercises.map(exercise -> toRow(exercise, 0, null)));
        }

        // 3. Số câu và tổng hợp lượt của cả trang, mỗi thứ một query
        Map<Long, Long> questionCounts = exerciseRepository.countQuestionsByExerciseIds(ids).stream()
                .collect(Collectors.toMap(ExerciseRepository.QuestionCount::getExerciseId,
                        ExerciseRepository.QuestionCount::getQuestionCount));
        Map<Long, ExerciseScoreAggregate> scores = aggregate(ids);

        return PageResponse.from(exercises.map(exercise -> toRow(exercise,
                questionCounts.getOrDefault(exercise.getId(), 0L).intValue(), scores.get(exercise.getId()))));
    }

    // Chi tiết một đề: số liệu, phân bố điểm, thống kê từng câu từ bản chụp
    @Override
    @Transactional(readOnly = true)
    public ExerciseStatsDetailResponse getExerciseDetail(Long exerciseId, Long userId) {
        // 1. Đề phải thuộc khóa của giảng viên
        exerciseAccess.requireTeacher(userId);
        Exercise exercise = exerciseRepository.findByIdAndLesson_Chapter_Course_Teacher_Id(exerciseId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.EXERCISE_NOT_FOUND));

        // 2. Số liệu chung bằng cùng query với bảng từng đề
        long questionCount = exerciseRepository.countQuestionsByExerciseIds(List.of(exerciseId)).stream()
                .mapToLong(ExerciseRepository.QuestionCount::getQuestionCount).sum();
        ExerciseStatsRowResponse row = toRow(exercise, (int) questionCount, aggregate(List.of(exerciseId)).get(exerciseId));

        // 3. Phân bố điểm và từng câu đọc từ các lượt đã chấm, mới nhất trước
        List<ExerciseSubmission> submissions = submissionRepository
                .findByExercise_IdAndStatusAndGradingStatusOrderByStartedAtDesc(
                        exerciseId, SubmissionStatus.COMPLETED, GradingStatus.GRADED);

        return ExerciseStatsDetailResponse.builder()
                .exercise(row)
                .distribution(distribution(submissions))
                .questions(questionStats(submissions))
                .build();
    }

    private Map<Long, ExerciseScoreAggregate> aggregate(List<Long> exerciseIds) {
        return submissionRepository.aggregateByExercises(
                        exerciseIds, SubmissionStatus.COMPLETED, GradingStatus.GRADED, PASS_SCORE).stream()
                .collect(Collectors.toMap(ExerciseScoreAggregate::getExerciseId, Function.identity()));
    }

    private ExerciseStatsRowResponse toRow(Exercise exercise, int questionCount, ScoreAggregate scores) {
        Lesson lesson = exercise.getLesson();
        long attempts = scores == null ? 0 : longOf(scores.getAttempts());
        return ExerciseStatsRowResponse.builder()
                .exerciseId(String.valueOf(exercise.getId()))
                .title(exercise.getTitle())
                .lessonId(String.valueOf(lesson.getId()))
                .lessonName(lesson.getLessonName())
                .status(exercise.getStatus())
                .exerciseType(exercise.getExerciseType())
                .questionCount(questionCount)
                .attempts(attempts)
                .students(scores == null ? 0 : longOf(scores.getStudents()))
                .avgScore(scores == null ? null : scale(scores.getAvgScore()))
                .highestScore(scores == null ? null : scale(scores.getHighestScore()))
                .lowestScore(scores == null ? null : scale(scores.getLowestScore()))
                .passRate(scores == null ? null : percent(longOf(scores.getPassed()), attempts))
                .build();
    }

    // 10 khoảng [i, i+1); điểm 10 vào khoảng cuối
    static List<ExerciseStatsDetailResponse.ScoreBucket> distribution(List<ExerciseSubmission> submissions) {
        long[] counts = new long[BUCKETS];
        for (ExerciseSubmission submission : submissions) {
            BigDecimal score = submission.getScore();
            BigDecimal max = submission.getMaxScore();
            if (score == null || max == null || max.signum() == 0) {
                continue;
            }
            int bucket = score.multiply(TEN).divide(max, 4, RoundingMode.HALF_UP).intValue();
            counts[Math.max(0, Math.min(BUCKETS - 1, bucket))]++;
        }
        List<ExerciseStatsDetailResponse.ScoreBucket> buckets = new ArrayList<>(BUCKETS);
        for (int i = 0; i < BUCKETS; i++) {
            buckets.add(new ExerciseStatsDetailResponse.ScoreBucket(i, i + 1, counts[i]));
        }
        return buckets;
    }

    // Gom câu theo questionId qua mọi bản chụp; nội dung, thứ tự, đáp án lấy theo bản chụp mới nhất
    static List<ExerciseStatsDetailResponse.QuestionStats> questionStats(List<ExerciseSubmission> submissions) {
        Map<Long, QuestionAccumulator> byQuestion = new LinkedHashMap<>();
        for (ExerciseSubmission submission : submissions) {
            SubmissionSnapshot snapshot = submission.getSnapshot();
            if (snapshot == null || snapshot.questions() == null) {
                continue;
            }
            for (SubmissionSnapshot.SnapshotQuestion question : snapshot.questions()) {
                byQuestion.computeIfAbsent(question.questionId(), id -> new QuestionAccumulator(question))
                        .add(question);
            }
        }
        return byQuestion.values().stream()
                .sorted(Comparator.comparing(acc -> acc.first.orderIndex(),
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(QuestionAccumulator::toResponse)
                .toList();
    }

    private static final class QuestionAccumulator {
        private final SubmissionSnapshot.SnapshotQuestion first;
        private final Map<Long, SubmissionSnapshot.SnapshotOption> options = new LinkedHashMap<>();
        private final Map<Long, Long> picks = new LinkedHashMap<>();
        private long answered;
        private long correct;
        private BigDecimal earned = BigDecimal.ZERO;
        private BigDecimal possible = BigDecimal.ZERO;

        private QuestionAccumulator(SubmissionSnapshot.SnapshotQuestion first) {
            this.first = first;
        }

        private void add(SubmissionSnapshot.SnapshotQuestion question) {
            answered++;
            if (question.options() != null) {
                question.options().forEach(option -> options.putIfAbsent(option.optionId(), option));
            }
            SubmissionSnapshot.SnapshotResult result = question.result();
            if (result != null) {
                if (Boolean.TRUE.equals(result.correct())) {
                    correct++;
                }
                if (result.earnedScore() != null) {
                    earned = earned.add(result.earnedScore());
                }
            }
            if (question.score() != null) {
                possible = possible.add(question.score());
            }
            SubmissionSnapshot.SnapshotAnswer answer = question.answer();
            if (answer != null && answer.optionIds() != null) {
                answer.optionIds().forEach(id -> picks.merge(id, 1L, Long::sum));
            }
        }

        private ExerciseStatsDetailResponse.QuestionStats toResponse() {
            boolean essay = first.questionType() == QuestionType.ESSAY;
            boolean choice = CHOICE_TYPES.contains(first.questionType());
            return ExerciseStatsDetailResponse.QuestionStats.builder()
                    .questionId(String.valueOf(first.questionId()))
                    .orderIndex(first.orderIndex())
                    .content(truncate(first.content()))
                    .questionType(first.questionType())
                    .score(first.score())
                    .answered(answered)
                    .correctCount(essay ? 0 : correct)
                    .correctRate(essay ? null : percent(correct, answered))
                    .avgScoreRate(possible.signum() == 0 ? null
                            : earned.multiply(HUNDRED).divide(possible, 2, RoundingMode.HALF_UP))
                    .options(choice ? options.values().stream()
                            .sorted(Comparator.comparing(SubmissionSnapshot.SnapshotOption::orderIndex,
                                    Comparator.nullsLast(Comparator.naturalOrder())))
                            .map(option -> new ExerciseStatsDetailResponse.OptionStats(
                                    String.valueOf(option.optionId()), option.content(), option.correct(),
                                    picks.getOrDefault(option.optionId(), 0L)))
                            .toList() : null)
                    .build();
        }
    }

    private static String truncate(String content) {
        if (content == null || content.length() <= CONTENT_MAX_LENGTH) {
            return content;
        }
        return content.substring(0, CONTENT_MAX_LENGTH);
    }

    private static <E extends Enum<E>> Map<E, Long> zeroMap(Class<E> type) {
        Map<E, Long> map = new EnumMap<>(type);
        for (E value : type.getEnumConstants()) {
            map.put(value, 0L);
        }
        return map;
    }

    private static long longOf(Number value) {
        return value == null ? 0 : value.longValue();
    }

    private static BigDecimal scale(Number value) {
        return value == null ? null : new BigDecimal(value.toString()).setScale(2, RoundingMode.HALF_UP);
    }

    // Phần trăm 2 chữ số; mẫu số 0 thì null
    private static BigDecimal percent(long part, long total) {
        return total == 0 ? null
                : BigDecimal.valueOf(part * 100).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }
}
