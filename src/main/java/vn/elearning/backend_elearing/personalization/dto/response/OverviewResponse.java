package vn.elearning.backend_elearing.personalization.dto.response;

import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.TopicMastery;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.NextStep;

import java.util.List;

// Trang tổng quan: mục tiêu tuần, top bước tiếp theo, top chủ đề yếu
public record OverviewResponse(
        WeeklyGoal weeklyGoal,
        List<NextStep> nextSteps,
        List<TopicMastery> weakTopics
) {

    // completed: số bài hoàn thành từ 00:00 thứ Hai tuần này (giờ Việt Nam); percent tối đa 100
    public record WeeklyGoal(long completed, int goal, int percent) {
    }
}
