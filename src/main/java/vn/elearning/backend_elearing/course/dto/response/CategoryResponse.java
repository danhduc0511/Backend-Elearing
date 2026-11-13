package vn.elearning.backend_elearing.course.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.CategoryType;

@Builder
public record CategoryResponse(
        Long id,
        String title,
        CategoryType categoryType
) {
}
