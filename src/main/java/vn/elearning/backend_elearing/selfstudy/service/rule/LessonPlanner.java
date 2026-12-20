package vn.elearning.backend_elearing.selfstudy.service.rule;

import vn.elearning.backend_elearing.selfstudy.dto.response.IdTitle;
import vn.elearning.backend_elearing.selfstudy.dto.response.TodayResponse.LessonPlan;
import vn.elearning.backend_elearing.selfstudy.dto.response.TodayResponse.PlannedLesson;
import vn.elearning.backend_elearing.selfstudy.entity.StudyGoal;
import vn.elearning.backend_elearing.selfstudy.service.model.LessonInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.ProgressInfo;
import vn.elearning.backend_elearing.selfstudy.service.model.StudySnapshot;

import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Học tiếp hôm nay: số bài cần học và các bài chưa xong kế tiếp, xoay vòng giữa các khóa xét
public final class LessonPlanner {

    public static final int MAX_COURSES_WITHOUT_GOAL = 4;
    public static final int MAX_TARGET = 5;

    private LessonPlanner() {
    }

    public static LessonPlan plan(StudySnapshot s) {
        List<Long> courses = coursesToStudy(s);
        Map<Long, List<LessonInfo>> remaining = new LinkedHashMap<>();
        int totalRemaining = 0;
        int completedToday = 0;
        for (Long courseId : courses) {
            List<LessonInfo> left = new ArrayList<>();
            for (LessonInfo lesson : s.lessonsOf(courseId)) {
                ProgressInfo p = s.getProgress().get(lesson.id());
                if (p != null && p.completed()) {
                    if (p.completedAt() != null && s.dateOf(p.completedAt()).equals(s.getToday())) {
                        completedToday++;
                    }
                } else {
                    left.add(lesson);
                }
            }
            remaining.put(courseId, left);
            totalRemaining += left.size();
        }
        int target = target(s, courses.size(), totalRemaining);

        List<PlannedLesson> lessons = new ArrayList<>();
        int need = Math.max(0, target - completedToday);
        for (int round = 0; lessons.size() < need; round++) {
            boolean any = false;
            for (Long courseId : courses) {
                List<LessonInfo> left = remaining.get(courseId);
                if (round < left.size() && lessons.size() < need) {
                    LessonInfo l = left.get(round);
                    lessons.add(new PlannedLesson(new IdTitle(courseId, s.getCourseTitles().get(courseId)),
                            new IdTitle(l.id(), l.title()), l.chapterTitle()));
                    any = true;
                }
            }
            if (!any) {
                break;
            }
        }
        return new LessonPlan(target, completedToday, lessons);
    }

    // Khóa trong mục tiêu; chưa có thì tối đa 4 khóa đang học đăng ký gần nhất
    static List<Long> coursesToStudy(StudySnapshot s) {
        List<Long> goalCourses = s.goalCourseIds();
        if (!goalCourses.isEmpty()) {
            return goalCourses;
        }
        return s.getActiveCourseIds().stream().limit(MAX_COURSES_WITHOUT_GOAL).toList();
    }

    // Có ngày đích: ⌈bài còn lại / số ngày còn lại (tính cả hôm nay)⌉ kẹp 1–5; không có: 1 bài mỗi khóa
    static int target(StudySnapshot s, int courseCount, int totalRemaining) {
        if (courseCount == 0) {
            return 0;
        }
        StudyGoal goal = s.getGoal();
        if (goal == null || goal.getTargetDate() == null || s.goalCourseIds().isEmpty()) {
            return courseCount;
        }
        long daysLeft = Math.max(1, ChronoUnit.DAYS.between(s.getToday(), goal.getTargetDate()) + 1);
        int perDay = (int) ((totalRemaining + daysLeft - 1) / daysLeft);
        return Math.min(MAX_TARGET, Math.max(1, perDay));
    }
}
