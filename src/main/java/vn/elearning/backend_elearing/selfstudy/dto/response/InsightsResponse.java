package vn.elearning.backend_elearing.selfstudy.dto.response;

import vn.elearning.backend_elearing.selfstudy.enums.MasteryLevel;

import java.util.List;

public record InsightsResponse(
        List<ReviewItemResponse> knowledgeGaps,
        List<ReviewItemResponse> practiceGaps,
        List<WeakLesson> weakLessons
) {
    public record WeakLesson(IdTitle course, IdTitle lesson, int percent, MasteryLevel level) {
    }
}
