package vn.elearning.backend_elearing.community.dto.request;

import jakarta.validation.constraints.NotNull;

public record PinPostRequest(@NotNull Boolean pinned) {
}
