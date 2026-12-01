package vn.elearning.backend_elearing.document.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateLessonDocumentRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 500) String description
) {
}
