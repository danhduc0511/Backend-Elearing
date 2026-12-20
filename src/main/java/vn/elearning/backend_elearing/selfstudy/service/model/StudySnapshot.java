package vn.elearning.backend_elearing.selfstudy.service.model;

import lombok.Getter;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.selfstudy.entity.StudyGoal;
import vn.elearning.backend_elearing.selfstudy.entity.StudyGoalCourse;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// Dữ liệu học tập của một học viên trong các khóa đã đăng ký (chưa hủy), nạp một lần cho mỗi yêu cầu
@Getter
public final class StudySnapshot {

    private final Long userId;
    private final LocalDate today;
    private final Instant now;
    private final ZoneId zone;
    private final StudyGoal goal;
    // Khóa đã đăng ký, đăng ký gần nhất trước
    private final Map<Long, String> courseTitles;
    // Khóa đang học (ACTIVE), đăng ký gần nhất trước
    private final List<Long> activeCourseIds;
    private final List<LessonInfo> lessons;
    private final List<ExerciseInfo> exercises;
    private final Map<Long, ProgressInfo> progress;
    private final LessonScores scores;

    private final Map<Long, LessonInfo> lessonById = new HashMap<>();
    private final Map<Long, List<LessonInfo>> lessonsByCourse = new LinkedHashMap<>();
    private final Map<Long, Integer> indexInCourse = new HashMap<>();
    private final Map<Long, List<ExerciseInfo>> exercisesByLesson = new HashMap<>();

    public StudySnapshot(Long userId, LocalDate today, Instant now, ZoneId zone, StudyGoal goal,
                         Map<Long, String> courseTitles, List<Long> activeCourseIds, List<LessonInfo> lessons,
                         List<ExerciseInfo> exercises, List<Attempt> attempts, Map<Long, ProgressInfo> progress) {
        this.userId = userId;
        this.today = today;
        this.now = now;
        this.zone = zone;
        this.goal = goal;
        this.courseTitles = courseTitles;
        this.activeCourseIds = activeCourseIds;
        this.lessons = lessons;
        this.exercises = exercises;
        this.progress = progress;
        this.scores = new LessonScores(attempts);
        for (LessonInfo l : lessons) {
            lessonById.put(l.id(), l);
            List<LessonInfo> list = lessonsByCourse.computeIfAbsent(l.courseId(), k -> new ArrayList<>());
            indexInCourse.put(l.id(), list.size());
            list.add(l);
        }
        exercises.stream().sorted(java.util.Comparator.comparing(ExerciseInfo::id))
                .forEach(e -> exercisesByLesson.computeIfAbsent(e.lessonId(), k -> new ArrayList<>()).add(e));
    }

    public Optional<LessonInfo> lesson(Long lessonId) {
        return Optional.ofNullable(lessonById.get(lessonId));
    }

    public boolean hasLesson(Long lessonId) {
        return lessonById.containsKey(lessonId);
    }

    public List<LessonInfo> lessonsOf(Long courseId) {
        return lessonsByCourse.getOrDefault(courseId, List.of());
    }

    // Tối đa n bài liền trước cùng khóa, gần nhất trước
    public List<LessonInfo> previousLessons(Long lessonId, int n) {
        LessonInfo lesson = lessonById.get(lessonId);
        if (lesson == null) {
            return List.of();
        }
        List<LessonInfo> list = lessonsOf(lesson.courseId());
        List<LessonInfo> result = new ArrayList<>();
        for (int i = indexInCourse.get(lessonId) - 1; i >= 0 && result.size() < n; i--) {
            result.add(list.get(i));
        }
        return result;
    }

    public List<ExerciseInfo> exercisesOf(Long lessonId) {
        return exercisesByLesson.getOrDefault(lessonId, List.of());
    }

    public List<ExerciseInfo> codingExercisesOf(Long lessonId) {
        return exercisesOf(lessonId).stream().filter(e -> e.type() == ExerciseType.CODING).toList();
    }

    public boolean isCompleted(Long lessonId) {
        ProgressInfo p = progress.get(lessonId);
        return p != null && p.completed();
    }

    public LocalDate dateOf(Instant instant) {
        return instant.atZone(zone).toLocalDate();
    }

    public int dailyLimit() {
        return goal == null ? StudyGoal.DEFAULT_DAILY_LIMIT : goal.getDailyLimit();
    }

    // Khóa trong mục tiêu còn đăng ký, theo thứ tự lộ trình
    public List<Long> goalCourseIds() {
        if (goal == null) {
            return List.of();
        }
        return goal.getCourses().stream()
                .map(StudyGoalCourse::getCourseId)
                .filter(courseTitles::containsKey)
                .toList();
    }

    public Set<Long> goalCourseIdSet() {
        return new LinkedHashSet<>(goalCourseIds());
    }

    public Long courseOf(Long lessonId) {
        LessonInfo lesson = lessonById.get(lessonId);
        return lesson == null ? null : lesson.courseId();
    }
}
