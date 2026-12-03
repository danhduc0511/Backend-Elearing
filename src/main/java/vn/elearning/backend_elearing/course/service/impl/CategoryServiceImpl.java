package vn.elearning.backend_elearing.course.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.course.dto.request.CreateCategoryRequest;
import vn.elearning.backend_elearing.course.dto.response.CategoryResponse;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.course.service.CategoryService;

import java.util.List;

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
        // Giữ mặc định COURSE khi client không gửi categoryType
        if (request.categoryType() != null) {
            category.setCategoryType(request.categoryType());
        }

        category = categoryRepository.save(category);

        return toCategoryResponse(category);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> getAllCategories() {
        // 1. Lấy toàn bộ danh mục, sắp xếp theo tên
        // 2. Ánh xạ sang CategoryResponse
        return categoryRepository.findAllByOrderByTitleAsc().stream()
                .map(this::toCategoryResponse)
                .toList();
    }

    private CategoryResponse toCategoryResponse(Category category) {
        return CategoryResponse.builder()
                .id(category.getId())
                .title(category.getTitle())
                .categoryType(category.getCategoryType())
                .build();
    }
}
