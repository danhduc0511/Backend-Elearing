package vn.elearning.backend_elearing.course.dto.request;

import jakarta.validation.constraints.NotBlank;
import vn.elearning.backend_elearing.course.enums.CategoryType;

public record CreateCategoryRequest(
        @NotBlank String title,
        String description,
        CategoryType categoryType
){

}
