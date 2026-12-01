package vn.elearning.backend_elearing.document.dto.response;

import lombok.Builder;

@Builder
public record LessonDocumentStatsResponse(
        long total,
        long totalDownloads,
        long pdf,
        long doc,
        long slide,
        long zip
) {
}
