package vn.elearning.backend_elearing.personalization.service;

import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.personalization.enums.LessonStatus;
import vn.elearning.backend_elearing.personalization.enums.NextStepType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// Sinh gợi ý "nên làm gì tiếp" và trạng thái từng bài trong lộ trình.
// Thuần Java, không đọc DB: service chuẩn bị dữ liệu rồi gọi các hàm tĩnh.
public final class NextStepPlanner {

    // Từ số câu chưa sửa này trở lên mới gợi ý "Sửa lỗi sai" cho khóa
    public static final int MIN_OPEN_MISTAKES = 3;

    public static final int INTEREST_BONUS = 10;
    public static final int LEVEL_BONUS = 5;

    private NextStepPlanner() {
    }

    // Khóa đã đăng ký, lessons đã xếp theo thứ tự chương → bài
    public record CourseInfo(Long courseId, String title, Long categoryId, CourseLevel level,
                             List<LessonInfo> lessons) {
    }

    public record LessonInfo(Long lessonId, String lessonName, Long chapterId, String chapterName) {
    }

    public record Progress(boolean completed, Instant updatedAt) {
    }

    // Bài tập đã xuất bản mà người học chưa nộp lần nào
    public record Practice(Long exerciseId, String title, Long lessonId) {
    }

    public record Preferences(Set<Long> categoryIds, CourseLevel targetLevel) {
    }

    /**
     * Kiểm tra vượt: bài đã chứng minh thành thạo (bỏ qua khi chọn bài tiếp theo) và bài đang kiểm tra vượt được.
     */
    public record Skips(Set<Long> provenLessonIds, Set<Long> skipTestLessonIds) {
        public static final Skips NONE = new Skips(Set.of(), Set.of());
    }

    public record NextStep(NextStepType type, int priority, Long courseId, String courseTitle,
                           Long lessonId, String lessonName, Long exerciseId, String exerciseTitle,
                           String reason) {
    }

    /**
     * @param progress     tiến độ theo lessonId (bài chưa mở thì không có)
     * @param weakLessons  tỉ lệ đạt (0–1) của các bài ở mức WEAK, theo lessonId
     * @param practices    bài tập chưa làm, mọi khóa
     */
    public static List<NextStep> plan(List<CourseInfo> courses, Map<Long, Progress> progress,
                                      Map<Long, Double> weakLessons, List<Practice> practices,
                                      Preferences preferences) {
        return plan(courses, progress, weakLessons, practices, preferences, Map.of());
    }

    /**
     * @param openMistakes số câu làm sai chưa sửa theo courseId; từ {@link #MIN_OPEN_MISTAKES} câu
     *                     thì thêm bước FIX_MISTAKES cho khóa (không gắn bài học)
     */
    public static List<NextStep> plan(List<CourseInfo> courses, Map<Long, Progress> progress,
                                      Map<Long, Double> weakLessons, List<Practice> practices,
                                      Preferences preferences, Map<Long, Long> openMistakes) {
        return plan(courses, progress, weakLessons, practices, preferences, openMistakes, Skips.NONE);
    }

    /**
     * @param skips bài đã chứng minh (không gợi ý học nữa) và bài kiểm tra vượt được (thêm bước SKIP_TEST
     *              cho bài tiếp theo)
     */
    public static List<NextStep> plan(List<CourseInfo> courses, Map<Long, Progress> progress,
                                      Map<Long, Double> weakLessons, List<Practice> practices,
                                      Preferences preferences, Map<Long, Long> openMistakes, Skips skips) {
        Map<Long, List<Practice>> practicesByLesson = new HashMap<>();
        practices.forEach(p -> practicesByLesson.computeIfAbsent(p.lessonId(), k -> new ArrayList<>()).add(p));

        List<Ranked> ranked = new ArrayList<>();
        for (int courseIndex = 0; courseIndex < courses.size(); courseIndex++) {
            CourseInfo course = courses.get(courseIndex);
            int bonus = bonus(course, preferences);
            Instant lastActivity = lastActivity(course, progress);
            List<LessonInfo> lessons = course.lessons();

            long open = openMistakes.getOrDefault(course.courseId(), 0L);
            if (open >= MIN_OPEN_MISTAKES) {
                ranked.add(new Ranked(new NextStep(NextStepType.FIX_MISTAKES,
                        NextStepType.FIX_MISTAKES.basePriority() + bonus, course.courseId(), course.title(),
                        null, null, null, null,
                        "Bạn còn " + open + " câu làm sai chưa sửa, nên ôn lại để không sai lần nữa"),
                        lastActivity, courseIndex, -1));
            }

            for (int i = 0; i < lessons.size(); i++) {
                LessonInfo lesson = lessons.get(i);
                Double weakRatio = weakLessons.get(lesson.lessonId());
                if (weakRatio != null) {
                    ranked.add(new Ranked(step(NextStepType.REVIEW, bonus, course, lesson, null,
                            "Bạn mới đạt " + percent(weakRatio) + "% ở bài này, nên ôn lại và làm lại bài tập"),
                            lastActivity, courseIndex, i));
                }
                Progress p = progress.get(lesson.lessonId());
                if (p != null && p.completed()) {
                    for (Practice practice : practicesByLesson.getOrDefault(lesson.lessonId(), List.of())) {
                        ranked.add(new Ranked(step(NextStepType.PRACTICE, bonus, course, lesson, practice,
                                "Bạn đã học xong bài này nhưng chưa làm bài tập \"" + practice.title() + "\""),
                                lastActivity, courseIndex, i));
                    }
                }
            }

            int ci = courseIndex;
            Set<Long> proven = skips.provenLessonIds();
            continueLesson(course, progress, proven).ifPresent(lesson -> ranked.add(new Ranked(
                    step(NextStepType.CONTINUE, bonus, course, lesson, null, "Bạn đang học dở bài này"),
                    lastActivity, ci, lessons.indexOf(lesson))));
            nextLesson(course, progress, proven).ifPresent(lesson -> {
                ranked.add(new Ranked(
                        step(NextStepType.NEXT_LESSON, bonus, course, lesson, null, "Bài tiếp theo trong lộ trình"),
                        lastActivity, ci, lessons.indexOf(lesson)));
                if (skips.skipTestLessonIds().contains(lesson.lessonId())) {
                    ranked.add(new Ranked(step(NextStepType.SKIP_TEST, bonus, course, lesson, null,
                            "Đã biết bài này? Làm bài kiểm tra ngắn, đạt thì bỏ qua để học phần còn thiếu"),
                            lastActivity, ci, lessons.indexOf(lesson)));
                }
            });
        }

        // Điểm cao trước; bằng điểm thì khóa vừa học gần đây trước, rồi theo thứ tự khóa và thứ tự bài
        return ranked.stream()
                .sorted(Comparator.comparingInt((Ranked r) -> -r.step.priority())
                        .thenComparing(r -> r.lastActivity, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparingInt(r -> r.courseIndex)
                        .thenComparingInt(r -> r.lessonIndex))
                .map(r -> r.step)
                .toList();
    }

    // Trạng thái từng bài, giữ thứ tự của course.lessons()
    public static Map<Long, LessonStatus> lessonStatuses(CourseInfo course, Map<Long, Progress> progress,
                                                         Set<Long> weakLessonIds) {
        return lessonStatuses(course, progress, weakLessonIds, Set.of());
    }

    // Thứ tự ưu tiên: WEAK > DONE > PROVEN > IN_PROGRESS > NEXT > TODO
    public static Map<Long, LessonStatus> lessonStatuses(CourseInfo course, Map<Long, Progress> progress,
                                                         Set<Long> weakLessonIds, Set<Long> provenLessonIds) {
        Long next = nextLesson(course, progress, provenLessonIds).map(LessonInfo::lessonId).orElse(null);
        Map<Long, LessonStatus> statuses = new LinkedHashMap<>();
        for (LessonInfo lesson : course.lessons()) {
            Progress p = progress.get(lesson.lessonId());
            LessonStatus status;
            if (weakLessonIds.contains(lesson.lessonId())) {
                status = LessonStatus.WEAK;
            } else if (p != null && p.completed()) {
                status = LessonStatus.DONE;
            } else if (provenLessonIds.contains(lesson.lessonId())) {
                status = LessonStatus.PROVEN;
            } else if (p != null) {
                status = LessonStatus.IN_PROGRESS;
            } else if (lesson.lessonId().equals(next)) {
                status = LessonStatus.NEXT;
            } else {
                status = LessonStatus.TODO;
            }
            statuses.put(lesson.lessonId(), status);
        }
        return statuses;
    }

    // Bài đầu tiên (theo thứ tự) chưa bắt đầu học
    public static Optional<LessonInfo> nextLesson(CourseInfo course, Map<Long, Progress> progress) {
        return nextLesson(course, progress, Set.of());
    }

    // Như trên, bỏ qua bài đã chứng minh thành thạo
    public static Optional<LessonInfo> nextLesson(CourseInfo course, Map<Long, Progress> progress,
                                                  Set<Long> provenLessonIds) {
        return course.lessons().stream()
                .filter(l -> !progress.containsKey(l.lessonId()) && !provenLessonIds.contains(l.lessonId()))
                .findFirst();
    }

    // Bài đã mở nhưng chưa xong, lấy bài học gần nhất
    public static Optional<LessonInfo> continueLesson(CourseInfo course, Map<Long, Progress> progress) {
        return continueLesson(course, progress, Set.of());
    }

    // Như trên, bỏ qua bài đã chứng minh thành thạo
    public static Optional<LessonInfo> continueLesson(CourseInfo course, Map<Long, Progress> progress,
                                                      Set<Long> provenLessonIds) {
        return course.lessons().stream()
                .filter(l -> {
                    Progress p = progress.get(l.lessonId());
                    return p != null && !p.completed() && !provenLessonIds.contains(l.lessonId());
                })
                .max(Comparator.comparing(l -> progress.get(l.lessonId()).updatedAt(),
                        Comparator.nullsFirst(Comparator.naturalOrder())));
    }

    private static int bonus(CourseInfo course, Preferences preferences) {
        int bonus = 0;
        if (course.categoryId() != null && preferences.categoryIds().contains(course.categoryId())) {
            bonus += INTEREST_BONUS;
        }
        if (course.level() != null && course.level() == preferences.targetLevel()) {
            bonus += LEVEL_BONUS;
        }
        return bonus;
    }

    private static Instant lastActivity(CourseInfo course, Map<Long, Progress> progress) {
        return course.lessons().stream()
                .map(l -> progress.get(l.lessonId()))
                .filter(p -> p != null && p.updatedAt() != null)
                .map(Progress::updatedAt)
                .max(Comparator.naturalOrder())
                .orElse(null);
    }

    private static NextStep step(NextStepType type, int bonus, CourseInfo course, LessonInfo lesson,
                                 Practice practice, String reason) {
        return new NextStep(type, type.basePriority() + bonus, course.courseId(), course.title(),
                lesson.lessonId(), lesson.lessonName(),
                practice == null ? null : practice.exerciseId(),
                practice == null ? null : practice.title(),
                reason);
    }

    private static long percent(double ratio) {
        return Math.round(ratio * 100);
    }

    private record Ranked(NextStep step, Instant lastActivity, int courseIndex, int lessonIndex) {
    }
}
