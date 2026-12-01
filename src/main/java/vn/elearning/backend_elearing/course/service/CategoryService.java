package vn.elearning.backend_elearing.course.service;


import vn.elearning.backend_elearing.course.dto.request.CreateCategoryRequest;
import vn.elearning.backend_elearing.course.dto.response.CategoryResponse;

import java.util.List;

public interface CategoryService {
    //Create category
    CategoryResponse createCategory(CreateCategoryRequest request);

    //Get all categories (for dropdown)
    List<CategoryResponse> getAllCategories();
}
