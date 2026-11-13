package vn.elearning.backend_elearing.course.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import vn.elearning.backend_elearing.course.dto.request.CreateCategoryRequest;
import vn.elearning.backend_elearing.course.dto.response.CategoryResponse;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.course.service.CategoryService;

@RequiredArgsConstructor
@Service
public class CategoryServiceImpl implements CategoryService {
    private final CategoryRepository categoryRepository;

    @Override
    public CategoryResponse createCategory(CreateCategoryRequest request) {
        Category category = Category.builder()
                .title(request.title())
                .description(request.description())
                .build();

        category = categoryRepository.save(category);

        return CategoryResponse.builder()
                .id(category.getId())
                .title(category.getTitle())
                .categoryType(category.getCategoryType())
                .build();
    }
}
