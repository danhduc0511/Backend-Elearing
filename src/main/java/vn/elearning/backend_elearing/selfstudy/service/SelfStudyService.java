package vn.elearning.backend_elearing.selfstudy.service;

import vn.elearning.backend_elearing.selfstudy.dto.response.ActivityResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.InsightsResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.ReviewItemResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.RoadmapResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.TodayResponse;

import java.util.Optional;

public interface SelfStudyService {

    TodayResponse getToday(Long userId);

    InsightsResponse getInsights(Long userId, Long courseId);

    ReviewItemResponse markDone(Long userId, Long reviewId);

    ReviewItemResponse skip(Long userId, Long reviewId);

    // AI giải thích item hổng nền; đã có lời giải thích thì trả lại, không gọi AI lần nữa
    ReviewItemResponse explain(Long userId, Long reviewId);

    // Chưa đăng ký khóa nào thì rỗng
    Optional<RoadmapResponse> getRoadmap(Long userId, Long courseId);

    ActivityResponse getActivity(Long userId);
}
