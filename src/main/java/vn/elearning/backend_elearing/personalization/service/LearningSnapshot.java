package vn.elearning.backend_elearing.personalization.service;

import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.personalization.dto.response.OverviewResponse.WeeklyGoal;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.LessonMastery;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.TopicMastery;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.NextStep;

import java.util.List;

// Số liệu học tập đã tổng hợp, đầu vào cho lời khuyên AI. Không chứa email hay họ tên.
public record LearningSnapshot(
        Long courseId,
        CourseLevel targetLevel,
        WeeklyGoal weeklyGoal,
        List<CourseProgress> courses,
        List<TopicMastery> topics,
        List<LessonMastery> lessons,
        List<NextStep> nextSteps
) {

    // started: số bài đã mở (có tiến độ), completed: số bài đã xong
    public record CourseProgress(Long courseId, String title, int totalLessons, int startedLessons,
                                 int completedLessons) {
    }

    // Chưa mở bài nào và chưa có bài tập nào được chấm
    public boolean hasActivity() {
        return !topics.isEmpty() || courses.stream().anyMatch(c -> c.startedLessons() > 0);
    }
}
