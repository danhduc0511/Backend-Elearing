package vn.elearning.backend_elearing.selfstudy.service;

import vn.elearning.backend_elearing.selfstudy.dto.request.UpdateGoalRequest;
import vn.elearning.backend_elearing.selfstudy.dto.response.GoalResponse;

public interface StudyGoalService {

    GoalResponse getGoal(Long userId);

    GoalResponse updateGoal(Long userId, UpdateGoalRequest request);
}
