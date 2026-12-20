package vn.elearning.backend_elearing.selfstudy.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.selfstudy.dto.response.ActivityResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.IdTitle;
import vn.elearning.backend_elearing.selfstudy.dto.response.InsightsResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.InsightsResponse.WeakLesson;
import vn.elearning.backend_elearing.selfstudy.dto.response.ReviewItemResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.RoadmapResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.TodayResponse;
import vn.elearning.backend_elearing.selfstudy.entity.ReviewItem;
import vn.elearning.backend_elearing.selfstudy.enums.MasteryLevel;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewReason;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewStatus;
import vn.elearning.backend_elearing.selfstudy.repository.ReviewItemRepository;
import vn.elearning.backend_elearing.selfstudy.service.KnowledgeGapExplainer;
import vn.elearning.backend_elearing.selfstudy.service.KnowledgeGapExplainer.GapContext;
import vn.elearning.backend_elearing.selfstudy.service.SelfStudyService;
import vn.elearning.backend_elearing.selfstudy.service.StudySnapshotLoader;
import vn.elearning.backend_elearing.selfstudy.service.StudySyncService;
import vn.elearning.backend_elearing.selfstudy.service.model.LessonInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.LessonScores;
import vn.elearning.backend_elearing.selfstudy.service.model.StudySnapshot;
import vn.elearning.backend_elearing.selfstudy.service.rule.ActivityCalculator;
import vn.elearning.backend_elearing.selfstudy.service.rule.ForgettingScheduler;
import vn.elearning.backend_elearing.selfstudy.service.rule.LessonPlanner;
import vn.elearning.backend_elearing.selfstudy.service.rule.ReviewItemMapper;
import vn.elearning.backend_elearing.selfstudy.service.rule.ReviewRebalancer;
import vn.elearning.backend_elearing.selfstudy.service.rule.RoadmapBuilder;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

@Service
@RequiredArgsConstructor
public class SelfStudyServiceImpl implements SelfStudyService {

    public static final int MAX_WEAK_LESSONS = 5;

    private final StudySnapshotLoader snapshotLoader;
    private final StudySyncService syncService;
    private final ReviewItemRepository reviewItemRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final ExerciseSubmissionRepository submissionRepository;
    private final LessonRepository lessonRepository;
    private final KnowledgeGapExplainer explainer;
    private final Clock clock;

    @Override
    @Transactional
    public TodayResponse getToday(Long userId) {
        StudySnapshot s = snapshotLoader.load(userId);
        List<ReviewItem> items = syncService.sync(s);
        LocalDate today = s.getToday();
        List<ReviewItem> open = StudySyncService.open(items, s);

        List<ReviewItemResponse> due = open.stream()
                .filter(i -> !i.getDueDate().isAfter(today))
                .sorted(order(s))
                .limit(s.dailyLimit())
                .map(i -> ReviewItemMapper.toResponse(i, s))
                .toList();
        long upcoming = open.stream().filter(i -> i.getDueDate().isAfter(today)).count();
        long handled = items.stream()
                .filter(i -> !i.isPending() && i.getDoneAt() != null && s.hasLesson(i.lessonId()))
                .filter(i -> s.dateOf(i.getDoneAt()).equals(today) && !i.getDueDate().isAfter(today))
                .count();
        return TodayResponse.builder()
                .date(today)
                .dailyLimit(s.dailyLimit())
                .items(due)
                .upcomingCount(upcoming)
                .handledCount(handled)
                .lessonPlan(LessonPlanner.plan(s))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public InsightsResponse getInsights(Long userId, Long courseId) {
        StudySnapshot s = snapshotLoader.load(userId);
        requireEnrolled(s, courseId);
        List<ReviewItem> open = reviewItemRepository.findByUserIdAndStatus(userId, ReviewStatus.PENDING).stream()
                .filter(i -> s.hasLesson(i.lessonId()))
                .filter(i -> courseId == null || courseId.equals(s.courseOf(i.lessonId())))
                .sorted(order(s))
                .toList();
        return new InsightsResponse(byReason(open, ReviewReason.KNOWLEDGE_GAP, s),
                byReason(open, ReviewReason.PRACTICE_GAP, s), weakLessons(s, courseId));
    }

    @Override
    @Transactional
    public ReviewItemResponse markDone(Long userId, Long reviewId) {
        ReviewItem item = pendingItem(userId, reviewId);
        StudySnapshot s = snapshotLoader.load(userId);
        item.close(ReviewStatus.DONE, s.getNow());
        // Ôn chống quên: sang mốc kế tiếp tính từ hôm nay
        if (item.getReason() == ReviewReason.FORGETTING) {
            ForgettingScheduler.next(item, s.getToday())
                    .ifPresent(next -> syncService.save(List.of(next), userId));
        }
        return ReviewItemMapper.toResponse(item, s);
    }

    @Override
    @Transactional
    public ReviewItemResponse skip(Long userId, Long reviewId) {
        ReviewItem item = pendingItem(userId, reviewId);
        StudySnapshot s = snapshotLoader.load(userId);
        item.close(ReviewStatus.SKIPPED, s.getNow());
        return ReviewItemMapper.toResponse(item, s);
    }

    // Không mở transaction quanh lời gọi AI: đọc dữ liệu, gọi AI, rồi lưu
    @Override
    public ReviewItemResponse explain(Long userId, Long reviewId) {
        ReviewItem item = reviewItemRepository.findByIdAndUserId(reviewId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.REVIEW_NOT_FOUND));
        if (item.getReason() != ReviewReason.KNOWLEDGE_GAP) {
            throw new AppException(ErrorCode.REVIEW_EXPLAIN_UNSUPPORTED);
        }
        StudySnapshot s = snapshotLoader.load(userId);
        if (item.getAiNote() == null) {
            item.setAiNote(explainer.explain(gapContext(item, s)));
            item = reviewItemRepository.save(item);
        }
        return ReviewItemMapper.toResponse(item, s);
    }

    private GapContext gapContext(ReviewItem item, StudySnapshot s) {
        Long rootId = item.lessonId();
        Long stuckId = item.getSourceLesson() == null ? null : item.getSourceLesson().getId();
        Lesson root = lessonRepository.findById(rootId)
                .orElseThrow(() -> new AppException(ErrorCode.REVIEW_NOT_FOUND));
        Lesson stuck = stuckId == null ? null : lessonRepository.findById(stuckId).orElse(null);
        LessonInfo rootInfo = s.lesson(rootId).orElse(null);
        return new GapContext(
                rootInfo == null ? null : s.getCourseTitles().get(rootInfo.courseId()),
                root.getLessonName(),
                rootInfo == null ? null : rootInfo.chapterTitle(),
                percentOf(s, rootId),
                root.getDescription(),
                root.getMarkdownContent(),
                stuck == null ? null : stuck.getLessonName(),
                stuck == null ? null : percentOf(s, stuck.getId()),
                stuck == null ? null : stuck.getDescription());
    }

    private static Integer percentOf(StudySnapshot s, Long lessonId) {
        OptionalDouble p = s.getScores().lessonPercent(lessonId);
        return p.isEmpty() ? null : (int) Math.floor(p.getAsDouble() * 100);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RoadmapResponse> getRoadmap(Long userId, Long courseId) {
        StudySnapshot s = snapshotLoader.load(userId);
        requireEnrolled(s, courseId);
        Optional<Long> course = courseId != null ? Optional.of(courseId) : RoadmapBuilder.defaultCourse(s);
        return course.map(id -> RoadmapBuilder.build(s, id));
    }

    @Override
    @Transactional(readOnly = true)
    public ActivityResponse getActivity(Long userId) {
        List<LocalDate> lessonDays = lessonProgressRepository.findCompletedAtByUser(userId).stream()
                .map(t -> t.atZone(clock.getZone()).toLocalDate())
                .toList();
        List<LocalDate> submissionDays = submissionRepository
                .findSubmittedAtByUser(userId, SubmissionStatus.COMPLETED).stream()
                .map(t -> t.atZone(clock.getZone()).toLocalDate())
                .toList();
        return ActivityCalculator.calculate(lessonDays, submissionDays, LocalDate.now(clock));
    }

    private ReviewItem pendingItem(Long userId, Long reviewId) {
        ReviewItem item = reviewItemRepository.findByIdAndUserId(reviewId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.REVIEW_NOT_FOUND));
        if (!item.isPending()) {
            throw new AppException(ErrorCode.REVIEW_NOT_PENDING);
        }
        return item;
    }

    private static void requireEnrolled(StudySnapshot s, Long courseId) {
        if (courseId != null && !s.getCourseTitles().containsKey(courseId)) {
            throw new AppException(ErrorCode.SELF_STUDY_NOT_ENROLLED);
        }
    }

    private static Comparator<ReviewItem> order(StudySnapshot s) {
        return ReviewRebalancer.order(s.goalCourseIdSet(), i -> s.courseOf(i.lessonId()));
    }

    private static List<ReviewItemResponse> byReason(List<ReviewItem> items, ReviewReason reason, StudySnapshot s) {
        return items.stream()
                .filter(i -> i.getReason() == reason)
                .map(i -> ReviewItemMapper.toResponse(i, s))
                .toList();
    }

    // Tối đa 5 bài đã có bài nộp đã chấm và điểm < 80%, yếu nhất trước
    private static List<WeakLesson> weakLessons(StudySnapshot s, Long courseId) {
        List<WeakLesson> result = new ArrayList<>();
        for (LessonInfo lesson : s.getLessons()) {
            if (courseId != null && !courseId.equals(lesson.courseId())) {
                continue;
            }
            OptionalDouble p = s.getScores().lessonPercent(lesson.id());
            if (p.isEmpty() || p.getAsDouble() >= LessonScores.GOOD) {
                continue;
            }
            int percent = (int) Math.floor(p.getAsDouble() * 100);
            result.add(new WeakLesson(new IdTitle(lesson.courseId(), s.getCourseTitles().get(lesson.courseId())),
                    new IdTitle(lesson.id(), lesson.title()), percent,
                    p.getAsDouble() < LessonScores.WEAK ? MasteryLevel.WEAK : MasteryLevel.AVERAGE));
        }
        return result.stream()
                .sorted(Comparator.comparingInt(WeakLesson::percent))
                .limit(MAX_WEAK_LESSONS)
                .toList();
    }
}
