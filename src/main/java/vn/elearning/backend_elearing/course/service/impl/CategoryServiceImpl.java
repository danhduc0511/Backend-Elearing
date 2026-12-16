package vn.elearning.backend_elearing.course.service.impl;

import vn.elearning.backend_elearing.config.CacheNames;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.course.dto.request.CreateCategoryRequest;
import vn.elearning.backend_elearing.course.dto.response.CategoryResponse;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.course.service.CategoryService;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@RequiredArgsConstructor
@Service
public class CategoryServiceImpl implements CategoryService {
    private final CategoryRepository categoryRepository;

    @Override
    @CacheEvict(cacheNames = CacheNames.CATEGORIES, allEntries = true)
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
    @Cacheable(cacheNames = CacheNames.CATEGORIES, key = "'all'")
    public List<CategoryResponse> getAllCategories() {
        // 1. Lấy toàn bộ danh mục, sắp xếp theo tên
        // 2. Ánh xạ sang CategoryResponse
        // Trả ArrayList (không dùng toList()): danh sách bất biến là lớp final nên
        // không được lưu kèm @class trong cache Redis và đọc lại sẽ lỗi
        return categoryRepository.findAllByOrderByTitleAsc().stream()
                .map(this::toCategoryResponse)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private CategoryResponse toCategoryResponse(Category category) {
        return CategoryResponse.builder()
                .id(category.getId())
                .title(category.getTitle())
                .categoryType(category.getCategoryType())
                .build();
    }
}
