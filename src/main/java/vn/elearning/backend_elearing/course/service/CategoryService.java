package vn.elearning.backend_elearing.course.service;


import vn.elearning.backend_elearing.course.dto.request.CreateCategoryRequest;
import vn.elearning.backend_elearing.course.dto.response.CategoryResponse;

public interface CategoryService {
    //Create category
    CategoryResponse createCategory(CreateCategoryRequest request);
}
