package vn.elearning.backend_elearing.personalization.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.entity.LessonProgress;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.exercises.entity.Exercise;
import vn.elearning.backend_elearing.exercises.entity.ExerciseSubmission;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotQuestion;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.repository.ExerciseRepository;
import vn.elearning.backend_elearing.exercises.repository.ExerciseSubmissionRepository;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.mistakes.service.MistakeFinder;
import vn.elearning.backend_elearing.skiptests.service.SkipTestFinder;
import vn.elearning.backend_elearing.skiptests.service.SkipTestRules.Availability;
import vn.elearning.backend_elearing.skiptests.service.SkipTestRules.Reason;
import vn.elearning.backend_elearing.personalization.config.PersonalizationConfig;
import vn.elearning.backend_elearing.personalization.dto.response.OverviewResponse;
import vn.elearning.backend_elearing.personalization.dto.response.OverviewResponse.WeeklyGoal;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse.ChapterItem;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse.LessonItem;
import vn.elearning.backend_elearing.personalization.dto.response.WeakTopicsResponse;
import vn.elearning.backend_elearing.personalization.entity.LearningProfile;
import vn.elearning.backend_elearing.personalization.enums.ExerciseState;
import vn.elearning.backend_elearing.personalization.enums.LessonStatus;
import vn.elearning.backend_elearing.personalization.enums.MasteryLevel;
import vn.elearning.backend_elearing.personalization.repository.LearningProfileRepository;
import vn.elearning.backend_elearing.personalization.service.LearningSnapshot;
import vn.elearning.backend_elearing.personalization.service.LearningSnapshot.CourseProgress;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.GradedAttempt;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.LessonMastery;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.MasteryReport;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.QuestionScore;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.TopicMastery;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.CourseInfo;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.LessonInfo;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.NextStep;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.Practice;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.Preferences;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.Progress;
import vn.elearning.backend_elearing.personalization.service.PersonalizationService;
import vn.elearning.backend_elearing.personalization.service.RoadmapRules;
import vn.elearning.backend_elearing.personalization.service.RoadmapRules.Attempt;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PersonalizationServiceImpl implements PersonalizationService {

    static final int OVERVIEW_STEPS = 5;
    static final int OVERVIEW_WEAK_TOPICS = 3;

    private final ExerciseSubmissionRepository exerciseSubmissionRepository;
    private final QuestionRepository questionRepository;
    private final ExerciseRepository exerciseRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final LessonRepository lessonRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final LearningProfileRepository learningProfileRepository;
    private final MistakeFinder mistakeFinder;
    private final SkipTestFinder skipTestFinder;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public WeakTopicsResponse getWeakTopics(Long userId, Long courseId) {
        // Không chỉ định khóa thì chỉ tính các khóa học viên đang tập trung
        MasteryReport report = courseId == null
                ? masteryReport(userId, courseIdsOfCourses(focusCourses(userId, profileOf(userId))))
                : masteryReport(userId, courseId);
        return new WeakTopicsResponse(report.topics(), report.lessons());
    }

    @Override
    @Transactional(readOnly = true)
    public RoadmapResponse getRoadmap(Long userId, Long courseId) {
        Course course = requireCourse(courseId);
        Enrollment enrollment = requireEnrollment(userId, courseId);

        List<Lesson> lessons = lessonRepository.findOrderedByCourseIds(List.of(courseId));
        CourseInfo info = courseInfo(course, lessons);
        List<LessonProgress> progressRows = lessonProgressRepository.findByUserInCourses(userId, List.of(courseId));
        Map<Long, Progress> progress = progressOf(progressRows);
        Map<Long, LessonProgress> progressByLesson = byLessonId(progressRows);
        Set<Long> weakLessonIds = weakLessons(masteryReport(userId, courseId)).keySet();
        Map<Long, Availability> skipTests = skipTestFinder.availability(userId, lessonIdsOf(List.of(info)),
                doneLessonIds(progress));
        Set<Long> proven = provenOf(skipTests);
        Map<Long, LessonStatus> statuses = NextStepPlanner.lessonStatuses(info, progress, weakLessonIds, proven);
        Map<Long, List<ExerciseState>> exerciseStates = exerciseStatesByLesson(userId, courseId);

        // Gom bài theo chương, giữ thứ tự lộ trình
        Map<Long, List<LessonItem>> lessonsByChapter = new LinkedHashMap<>();
        Map<Long, String> chapterNames = new HashMap<>();
        for (Lesson lesson : lessons) {
            Long lessonId = lesson.getId();
            LessonProgress p = progressByLesson.get(lessonId);
            List<ExerciseState> states = exerciseStates.getOrDefault(lessonId, List.of());
            int passed = (int) states.stream().filter(st -> st == ExerciseState.PASSED).count();
            chapterNames.putIfAbsent(lesson.getChapter().getId(), lesson.getChapter().getChapterName());
            lessonsByChapter.computeIfAbsent(lesson.getChapter().getId(), id -> new ArrayList<>())
                    .add(new LessonItem(lessonId, lesson.getLessonName(), statuses.get(lessonId),
                            skipTests.containsKey(lessonId) && skipTests.get(lessonId).available(),
                            RoadmapRules.watchedPercent(lesson.getLessonType(), lesson.getDurationSeconds(),
                                    p == null ? null : p.getWatchedSeconds()),
                            states.size(), passed, RoadmapRules.worst(states)));
        }
        List<ChapterItem> chapters = lessonsByChapter.entrySet().stream().map(e -> {
            int done = (int) e.getValue().stream().filter(l -> isCompleted(progress, l.lessonId())).count();
            int size = e.getValue().size();
            return new ChapterItem(e.getKey(), chapterNames.get(e.getKey()), size, done,
                    RoadmapRules.percent(done, size), e.getValue());
        }).toList();

        int total = info.lessons().size();
        int completed = (int) info.lessons().stream().filter(l -> isCompleted(progress, l.lessonId())).count();
        return RoadmapResponse.builder()
                .courseId(course.getId())
                .courseTitle(course.getTitle())
                .totalLessons(total)
                .completedLessons(completed)
                .progressPercent(RoadmapRules.percent(completed, total))
                .enrolledAt(enrollment.getCreatedAt())
                .nextLessonId(NextStepPlanner.nextLesson(info, progress, proven)
                        .map(LessonInfo::lessonId).orElse(null))
                .currentLessonId(NextStepPlanner.continueLesson(info, progress, proven)
                        .map(LessonInfo::lessonId).orElse(null))
                .chapters(chapters)
                .build();
    }

    private static boolean isCompleted(Map<Long, Progress> progress, Long lessonId) {
        Progress p = progress.get(lessonId);
        return p != null && p.completed();
    }

    private Course requireCourse(Long courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
    }

    // Lượt ghi danh của chính người học; chưa ghi danh → 8001
    private Enrollment requireEnrollment(Long userId, Long courseId) {
        return enrollmentRepository.findByUserIdAndCourseId(userId, courseId)
                .orElseThrow(() -> new AppException(ErrorCode.PERSONALIZATION_NOT_ENROLLED));
    }

    // Lượt đã nộp trong khóa, gom theo bài tập (một query)
    private Map<Long, List<Attempt>> attemptsByExercise(Long userId, Long courseId) {
        return exerciseSubmissionRepository.findAttemptsInCourse(userId, courseId, SubmissionStatus.COMPLETED)
                .stream()
                .map(r -> new Attempt(r.getExerciseId(), r.getGradingStatus(), r.getScore(), r.getMaxScore(),
                        r.getSubmittedAt()))
                .collect(Collectors.groupingBy(Attempt::exerciseId));
    }

    // Trạng thái từng bài tập đã xuất bản, gom theo bài học
    private Map<Long, List<ExerciseState>> exerciseStatesByLesson(Long userId, Long courseId) {
        List<Exercise> exercises = exerciseRepository
                .findWithLessonByCourseIds(List.of(courseId), ExerciseStatus.PUBLISHED);
        if (exercises.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<Attempt>> attempts = attemptsByExercise(userId, courseId);
        return exercises.stream().collect(Collectors.groupingBy(e -> e.getLesson().getId(),
                Collectors.mapping(e -> RoadmapRules.summarize(attempts.getOrDefault(e.getId(), List.of())).state(),
                        Collectors.toList())));
    }

    private static Map<Long, LessonProgress> byLessonId(List<LessonProgress> rows) {
        Map<Long, LessonProgress> map = new HashMap<>();
        rows.forEach(p -> map.put(p.getLesson().getId(), p));
        return map;
    }

    @Override
    @Transactional(readOnly = true)
    public OverviewResponse getOverview(Long userId) {
        LearningProfile profile = profileOf(userId);
        List<Course> courses = focusCourses(userId, profile);
        MasteryReport report = masteryReport(userId, courseIdsOfCourses(courses));

        List<CourseInfo> infos = courseInfos(courses);
        Map<Long, Progress> progress = progressOf(userId, courseIdsOf(infos));
        List<NextStep> steps = nextSteps(userId, infos, progress, report, preferences(profile));

        List<TopicMastery> weakTopics = report.topics().stream()
                .filter(t -> t.level() == MasteryLevel.WEAK)
                .limit(OVERVIEW_WEAK_TOPICS)
                .toList();
        return new OverviewResponse(weeklyGoal(userId, profile),
                steps.stream().limit(OVERVIEW_STEPS).toList(), weakTopics);
    }

    @Override
    @Transactional(readOnly = true)
    public LearningSnapshot getLearningSnapshot(Long userId, Long courseId) {
        LearningProfile profile = profileOf(userId);
        List<Course> courses = courseId == null
                ? focusCourses(userId, profile)
                : List.of(requireEnrolledCourse(userId, courseId));
        MasteryReport report = masteryReport(userId, courseIdsOfCourses(courses));

        List<CourseInfo> infos = courseInfos(courses);
        Map<Long, Progress> progress = progressOf(userId, courseIdsOf(infos));
        List<CourseProgress> courseProgress = infos.stream().map(info -> {
            int started = 0;
            int completed = 0;
            for (LessonInfo lesson : info.lessons()) {
                Progress p = progress.get(lesson.lessonId());
                if (p != null) {
                    started++;
                    if (p.completed()) {
                        completed++;
                    }
                }
            }
            return new CourseProgress(info.courseId(), info.title(), info.lessons().size(), started, completed);
        }).toList();

        List<NextStep> steps = nextSteps(userId, infos, progress, report, preferences(profile));
        return new LearningSnapshot(courseId,
                profile == null ? LearningProfile.DEFAULT_LEVEL : profile.getTargetLevel(),
                weeklyGoal(userId, profile),
                courseProgress,
                report.topics(),
                report.lessons(),
                steps.stream().limit(OVERVIEW_STEPS).toList());
    }

    private Course requireEnrolledCourse(Long userId, Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
        if (!enrollmentRepository.existsByUserIdAndCourseId(userId, courseId)) {
            throw new AppException(ErrorCode.PERSONALIZATION_NOT_ENROLLED);
        }
        return course;
    }

    private LearningProfile profileOf(Long userId) {
        return learningProfileRepository.findByUser_Id(userId).orElse(null);
    }

    // Khóa đang học mà học viên chọn tập trung; chưa chọn hoặc không còn khóa nào hợp lệ thì mọi khóa đang học
    private List<Course> focusCourses(Long userId, LearningProfile profile) {
        List<Course> active = activeCourses(userId);
        if (profile == null || profile.getFocusCourses().isEmpty()) {
            return active;
        }
        Set<Long> focusIds = profile.getFocusCourses().stream().map(Course::getId).collect(Collectors.toSet());
        List<Course> focused = active.stream().filter(c -> focusIds.contains(c.getId())).toList();
        return focused.isEmpty() ? active : focused;
    }

    private static Set<Long> courseIdsOfCourses(List<Course> courses) {
        return courses.stream().map(Course::getId).collect(Collectors.toSet());
    }

    private List<Course> activeCourses(Long userId) {
        return enrollmentRepository.findWithCourseByUser(userId, EnrollmentStatus.ACTIVE)
                .stream().map(Enrollment::getCourseId).toList();
    }

    // Kèm danh sách bài đã xếp theo lộ trình, một query cho mọi khóa
    private List<CourseInfo> courseInfos(List<Course> courses) {
        if (courses.isEmpty()) {
            return List.of();
        }
        List<Long> courseIds = courses.stream().map(Course::getId).toList();
        Map<Long, List<Lesson>> lessonsByCourse = lessonRepository.findOrderedByCourseIds(courseIds).stream()
                .collect(Collectors.groupingBy(l -> l.getChapter().getCourse().getId(),
                        LinkedHashMap::new, Collectors.toList()));
        return courses.stream()
                .map(c -> courseInfo(c, lessonsByCourse.getOrDefault(c.getId(), List.of())))
                .toList();
    }

    private static List<Long> courseIdsOf(List<CourseInfo> infos) {
        return infos.stream().map(CourseInfo::courseId).toList();
    }

    private List<NextStep> nextSteps(Long userId, List<CourseInfo> infos, Map<Long, Progress> progress,
                                     MasteryReport report, Preferences preferences) {
        if (infos.isEmpty()) {
            return List.of();
        }
        List<Long> courseIds = courseIdsOf(infos);
        Set<Long> attempted = exerciseSubmissionRepository
                .findExerciseIdsByUserAndStatus(userId, SubmissionStatus.COMPLETED);
        List<Practice> practices = exerciseRepository
                .findWithLessonByCourseIds(courseIds, ExerciseStatus.PUBLISHED).stream()
                .filter(e -> !attempted.contains(e.getId()))
                .map(e -> new Practice(e.getId(), e.getTitle(), e.getLesson().getId()))
                .toList();

        Map<Long, Availability> skipTests = skipTestFinder.availability(userId, lessonIdsOf(infos),
                doneLessonIds(progress));
        Set<Long> skipTestLessonIds = skipTests.entrySet().stream()
                .filter(e -> e.getValue().available())
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
        return NextStepPlanner.plan(infos, progress, weakLessons(report), practices, preferences,
                mistakeFinder.openCountByCourse(userId),
                new NextStepPlanner.Skips(provenOf(skipTests), skipTestLessonIds));
    }

    private static List<Long> lessonIdsOf(List<CourseInfo> infos) {
        return infos.stream().flatMap(c -> c.lessons().stream()).map(LessonInfo::lessonId).toList();
    }

    private static Set<Long> doneLessonIds(Map<Long, Progress> progress) {
        return progress.entrySet().stream()
                .filter(e -> e.getValue().completed())
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    private static Set<Long> provenOf(Map<Long, Availability> skipTests) {
        return skipTests.entrySet().stream()
                .filter(e -> e.getValue().reason() == Reason.ALREADY_PROVEN)
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    // Số bài hoàn thành từ 00:00 thứ Hai tuần này, giờ Việt Nam
    private WeeklyGoal weeklyGoal(Long userId, LearningProfile profile) {
        Instant weekStart = LocalDate.now(clock)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .atStartOfDay(PersonalizationConfig.ZONE)
                .toInstant();
        long completed = lessonProgressRepository
                .countByUser_IdAndIsCompletedTrueAndUpdatedAtGreaterThanEqual(userId, weekStart);
        int goal = profile == null ? LearningProfile.DEFAULT_WEEKLY_GOAL : profile.getWeeklyLessonGoal();
        int percent = (int) Math.min(100, Math.round(completed * 100.0 / goal));
        return new WeeklyGoal(completed, goal, percent);
    }

    private static Preferences preferences(LearningProfile profile) {
        return new Preferences(profile == null ? LearningProfile.DEFAULT_LEVEL : profile.getTargetLevel());
    }

    private static CourseInfo courseInfo(Course course, List<Lesson> orderedLessons) {
        List<LessonInfo> lessons = orderedLessons.stream()
                .map(l -> new LessonInfo(l.getId(), l.getLessonName(),
                        l.getChapter().getId(), l.getChapter().getChapterName()))
                .toList();
        return new CourseInfo(course.getId(), course.getTitle(), course.getCourseLevel(), lessons);
    }

    private Map<Long, Progress> progressOf(Long userId, Collection<Long> courseIds) {
        return progressOf(lessonProgressRepository.findByUserInCourses(userId, courseIds));
    }

    private static Map<Long, Progress> progressOf(List<LessonProgress> rows) {
        Map<Long, Progress> progress = new HashMap<>();
        for (LessonProgress p : rows) {
            progress.put(p.getLesson().getId(),
                    new Progress(Boolean.TRUE.equals(p.getIsCompleted()), p.getUpdatedAt()));
        }
        return progress;
    }

    // lessonId → tỉ lệ đạt của các bài ở mức WEAK
    private static Map<Long, Double> weakLessons(MasteryReport report) {
        return report.lessons().stream()
                .filter(l -> l.level() == MasteryLevel.WEAK)
                .collect(Collectors.toMap(LessonMastery::lessonId, LessonMastery::ratio, (a, b) -> a));
    }

    // Đọc các lượt đã chấm, tra tag câu hỏi rồi giao cho MasteryCalculator; courseId null là mọi khóa
    MasteryReport masteryReport(Long userId, Long courseId) {
        return masteryReport(userId, courseId == null ? null : Set.of(courseId));
    }

    // Như trên, chỉ tính các khóa trong courseIds (null là mọi khóa)
    MasteryReport masteryReport(Long userId, Set<Long> courseIds) {
        List<ExerciseSubmission> submissions = exerciseSubmissionRepository
                .findWithLessonByUser(userId, SubmissionStatus.COMPLETED, GradingStatus.GRADED)
                .stream()
                .filter(s -> courseIds == null || courseIds.contains(courseOf(s).getId()))
                .filter(s -> s.getSnapshot() != null && s.getSnapshot().questions() != null)
                .toList();

        Map<Long, String> tags = tagsOf(submissions);
        List<GradedAttempt> attempts = submissions.stream()
                .map(s -> toAttempt(s, tags))
                .toList();
        return MasteryCalculator.calculate(attempts);
    }

    // Snapshot không lưu tag nên tra lại ngân hàng câu hỏi, một query cho mọi câu
    private Map<Long, String> tagsOf(List<ExerciseSubmission> submissions) {
        Set<Long> questionIds = submissions.stream()
                .flatMap(s -> s.getSnapshot().questions().stream())
                .map(SnapshotQuestion::questionId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (questionIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> tags = new HashMap<>();
        questionRepository.findTagsByIds(questionIds)
                .forEach(t -> tags.put(t.getId(), t.getTag()));
        return tags;
    }

    private static GradedAttempt toAttempt(ExerciseSubmission submission, Map<Long, String> tags) {
        Lesson lesson = submission.getExercise().getLesson();
        Course course = lesson.getChapter().getCourse();
        List<QuestionScore> scores = submission.getSnapshot().questions().stream()
                .map(q -> new QuestionScore(q.questionId(), tags.get(q.questionId()),
                        earnedOf(q), q.score()))
                .toList();
        return new GradedAttempt(submission.getExercise().getId(), lesson.getId(), lesson.getLessonName(),
                course.getId(), course.getTitle(), submission.getSubmittedAt(), scores);
    }

    private static BigDecimal earnedOf(SnapshotQuestion question) {
        return question.result() == null ? null : question.result().earnedScore();
    }

    private static Course courseOf(ExerciseSubmission submission) {
        return submission.getExercise().getLesson().getChapter().getCourse();
    }
}
