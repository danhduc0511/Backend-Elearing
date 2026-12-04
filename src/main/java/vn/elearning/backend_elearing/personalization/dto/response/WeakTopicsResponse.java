package vn.elearning.backend_elearing.personalization.dto.response;

import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.LessonMastery;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.TopicMastery;

import java.util.List;

// Thành thạo theo chủ đề và theo bài học, yếu nhất đứng đầu; ratio từ 0 đến 1
public record WeakTopicsResponse(
        List<TopicMastery> topics,
        List<LessonMastery> lessons
) {
}
