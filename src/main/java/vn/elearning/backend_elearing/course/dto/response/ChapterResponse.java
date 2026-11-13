package vn.elearning.backend_elearing.course.dto.response;

import lombok.Builder;

@Builder
public record ChapterResponse(
        Long id,
        String chapterName,
        String description,
        int orderIndex) {
}
