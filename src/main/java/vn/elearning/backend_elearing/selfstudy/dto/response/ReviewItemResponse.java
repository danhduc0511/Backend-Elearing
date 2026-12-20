package vn.elearning.backend_elearing.selfstudy.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.selfstudy.entity.AiNote;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewReason;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewStatus;

import java.time.LocalDate;

@Builder
public record ReviewItemResponse(
        Long id,
        ReviewReason reason,
        ReviewStatus status,
        // 0–3 chỉ với FORGETTING, còn lại null
        Integer stage,
        // Chỉ với FORGETTING mốc 0: ngày học và điểm lần nộp đầu
        Origin origin,
        LocalDate dueDate,
        int overdueDays,
        IdTitle course,
        IdTitle lesson,
        // Chỉ với KNOWLEDGE_GAP: bài đang kẹt dẫn tới bài gốc
        IdTitle sourceLesson,
        Long exerciseId,
        AiNote aiNote
) {
    public record Origin(LocalDate learnedAt, int percent) {
    }
}
