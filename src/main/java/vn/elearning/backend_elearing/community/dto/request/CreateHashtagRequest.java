package vn.elearning.backend_elearing.community.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateHashtagRequest(
        @NotBlank(message = "Tên hashtag không được để trống")
        @Size(max = 100, message = "Tên hashtag không được vượt quá 100 ký tự")
        String name
) {
}
