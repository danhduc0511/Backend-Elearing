package vn.elearning.backend_elearing.personalization.dto.response;

import vn.elearning.backend_elearing.personalization.entity.AdviceContent;

import java.time.Instant;

// courseId null là lời khuyên chung; cached = true khi trả bản đã lưu trong 24h
public record AdviceResponse(
        Long courseId,
        AdviceContent advice,
        Instant generatedAt,
        boolean cached
) {
}
