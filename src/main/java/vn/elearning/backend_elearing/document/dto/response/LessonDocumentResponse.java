package vn.elearning.backend_elearing.document.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.document.enums.DocumentFileType;

import java.time.Instant;

@Builder
public record LessonDocumentResponse(
        Long id,
        String title,
        String description,
        String fileUrl,
        String fileName,
        DocumentFileType fileType,
        long fileSize,
        long downloadCount,
        Long lessonId,
        String lessonName,
        Long courseId,
        String courseTitle,
        Instant createdAt
) {
}
