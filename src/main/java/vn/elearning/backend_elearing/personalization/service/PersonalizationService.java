package vn.elearning.backend_elearing.personalization.service;

import vn.elearning.backend_elearing.personalization.dto.response.OverviewResponse;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse;
import vn.elearning.backend_elearing.personalization.dto.response.WeakTopicsResponse;

public interface PersonalizationService {

    // Mức thành thạo của người học; courseId null là mọi khóa
    WeakTopicsResponse getWeakTopics(Long userId, Long courseId);

    // Lộ trình một khóa đã đăng ký: trạng thái từng bài
    RoadmapResponse getRoadmap(Long userId, Long courseId);

    // Mục tiêu tuần + top 5 bước tiếp theo + top 3 chủ đề yếu, trên các khóa đang học
    OverviewResponse getOverview(Long userId);

    // Số liệu cho lời khuyên AI; courseId null là mọi khóa đang học, có courseId thì phải đã enroll
    LearningSnapshot getLearningSnapshot(Long userId, Long courseId);
}
