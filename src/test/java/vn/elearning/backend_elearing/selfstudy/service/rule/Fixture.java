package vn.elearning.backend_elearing.selfstudy.service.rule;

import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.selfstudy.entity.ReviewItem;
import vn.elearning.backend_elearing.selfstudy.entity.StudyGoal;
import vn.elearning.backend_elearing.selfstudy.entity.StudyGoalCourse;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewReason;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewStatus;
import vn.elearning.backend_elearing.selfstudy.service.model.Attempt;
import vn.elearning.backend_elearing.selfstudy.service.model.ExerciseInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.LessonInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.ProgressInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.StudySnapshot;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Dựng dữ liệu học tập giả cho test luật; hôm nay là 20/12/2026 (giờ VN)
class Fixture {

    static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    static final LocalDate TODAY = LocalDate.of(2026, 12, 20);
    static final Instant NOW = TODAY.atTime(9, 0).atZone(ZONE).toInstant();

    final Map<Long, String> courses = new LinkedHashMap<>();
    final List<Long> active = new ArrayList<>();
    final List<LessonInfo> lessons = new ArrayList<>();
    final List<ExerciseInfo> exercises = new ArrayList<>();
    final List<Attempt> attempts = new ArrayList<>();
    final Map<Long, ProgressInfo> progress = new HashMap<>();
    StudyGoal goal;
    private long nextItemId = 1;

    // Khóa courseId có các bài lessonIds, mỗi bài một chương riêng (chương id = lesson id)
    Fixture course(long courseId, long... lessonIds) {
        courses.put(courseId, "Khóa " + courseId);
        active.add(courseId);
        for (long id : lessonIds) {
            lessons.add(new LessonInfo(id, "Bài " + id, courseId, id, "Chương " + id));
        }
        return this;
    }

    // Khóa có chương: mỗi mảng là một chương gồm các bài
    Fixture courseWithChapters(long courseId, long[]... chapters) {
        courses.put(courseId, "Khóa " + courseId);
        active.add(courseId);
        for (long[] chapter : chapters) {
            for (long id : chapter) {
                lessons.add(new LessonInfo(id, "Bài " + id, courseId, chapter[0] * 1000, "Chương " + chapter[0]));
            }
        }
        return this;
    }

    Fixture exercise(long id, long lessonId, ExerciseType type) {
        exercises.add(new ExerciseInfo(id, lessonId, type));
        return this;
    }

    // Lượt nộp đạt percent% vào ngày date
    Fixture attempt(long exerciseId, long lessonId, ExerciseType type, int percent, LocalDate date) {
        attempts.add(new Attempt(exerciseId, lessonId, type, BigDecimal.valueOf(percent), BigDecimal.valueOf(100),
                date.atTime(10, attempts.size() % 50).atZone(ZONE).toInstant()));
        return this;
    }

    Fixture completed(long lessonId, LocalDate on) {
        Instant at = on.atTime(8, 0).atZone(ZONE).toInstant();
        progress.put(lessonId, new ProgressInfo(lessonId, true, at, at));
        return this;
    }

    Fixture opened(long lessonId, LocalDate on) {
        Instant at = on.atTime(8, 0).atZone(ZONE).toInstant();
        progress.put(lessonId, new ProgressInfo(lessonId, false, null, at));
        return this;
    }

    Fixture goal(LocalDate targetDate, int dailyLimit, long... courseIds) {
        List<StudyGoalCourse> list = new ArrayList<>();
        for (int i = 0; i < courseIds.length; i++) {
            list.add(new StudyGoalCourse(courseIds[i], i));
        }
        goal = StudyGoal.builder().id(1L).userId(42L).skillName("Backend").targetDate(targetDate)
                .dailyLimit(dailyLimit).planStartDate(TODAY).courses(list).build();
        return this;
    }

    StudySnapshot snapshot() {
        return new StudySnapshot(42L, TODAY, NOW, ZONE, goal, courses, active, lessons, exercises, attempts, progress);
    }

    ReviewItem item(long lessonId, ReviewReason reason, int stage, LocalDate due, ReviewStatus status) {
        Lesson lesson = new Lesson();
        lesson.setId(lessonId);
        long id = nextItemId++;
        return ReviewItem.builder().id(id).userId(42L).lesson(lesson).reason(reason).stage((short) stage)
                .dueDate(due).status(status).createdAt(NOW.minusSeconds(10_000 - id)).build();
    }

    ReviewItem pending(long lessonId, ReviewReason reason, LocalDate due) {
        return item(lessonId, reason, 0, due, ReviewStatus.PENDING);
    }

    static LocalDate daysAgo(int n) {
        return TODAY.minusDays(n);
    }
}
