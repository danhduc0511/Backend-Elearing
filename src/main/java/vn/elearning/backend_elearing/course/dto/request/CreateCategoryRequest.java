package vn.elearning.backend_elearing.course.dto.request;

import vn.elearning.backend_elearing.course.enums.CategoryType;

public record CreateCategoryRequest(
        String title,
        String description,
        CategoryType categoryType
){

}
