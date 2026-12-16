package vn.elearning.backend_elearing.admin.service.impl;

import vn.elearning.backend_elearing.config.CacheNames;
import org.springframework.cache.annotation.CacheEvict;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.admin.dto.request.CreateCategoryRequest;
import vn.elearning.backend_elearing.admin.dto.request.UpdateCategoryRequest;
import vn.elearning.backend_elearing.admin.dto.response.AdminCategoryResponse;
import vn.elearning.backend_elearing.admin.service.AdminCategoryService;
import vn.elearning.backend_elearing.blog.repository.ArticleRepository;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.enums.CategoryType;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminCategoryServiceImpl implements AdminCategoryService {

    private final CategoryRepository categoryRepository;
    private final CourseRepository courseRepository;
    private final ArticleRepository articleRepository;
    private final AuditLogService auditLogService;

    @Override
    @Transactional(readOnly = true)
    public List<AdminCategoryResponse> getCategories(CategoryType type) {
        List<Category> categories = type == null
                ? categoryRepository.findAllByOrderByTitleAsc()
                : categoryRepository.findByCategoryTypeOrderByTitleAsc(type);

        // Đếm khóa học / bài viết cho mọi danh mục bằng 2 truy vấn gộp (số danh mục ít, không phân trang)
        Map<Long, Long> courseCounts = toCountMap(courseRepository.countGroupByCategory());
        Map<Long, Long> articleCounts = toCountMap(articleRepository.countGroupByCategory());

        return categories.stream()
                .map(category -> toResponse(category,
                        courseCounts.getOrDefault(category.getId(), 0L),
                        articleCounts.getOrDefault(category.getId(), 0L)))
                .toList();
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CacheNames.CATEGORIES, allEntries = true)
    public AdminCategoryResponse create(CreateCategoryRequest request) {
        Category category = Category.builder()
                .title(request.title().strip())
                .description(normalizeDescription(request.description()))
                .categoryType(request.categoryType() != null ? request.categoryType() : CategoryType.COURSE)
                .featured(Boolean.TRUE.equals(request.featured()))
                .build();
        // flush để có createdAt/updatedAt trong kết quả trả về
        Category saved = categoryRepository.saveAndFlush(category);
        auditLogService.record(AuditAction.CATEGORY_CREATED, AuditTargetType.CATEGORY, saved.getId(), saved.getTitle());
        return toResponse(saved, 0L, 0L);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL, CacheNames.CATEGORIES}, allEntries = true)
    public AdminCategoryResponse update(Long categoryId, UpdateCategoryRequest request) {
        Category category = findCategory(categoryId);

        category.setTitle(request.title().strip());
        category.setDescription(normalizeDescription(request.description()));
        category.setFeatured(request.featured());
        // flush để @LastModifiedDate cập nhật updatedAt trước khi trả về
        Category saved = categoryRepository.saveAndFlush(category);
        auditLogService.record(AuditAction.CATEGORY_UPDATED, AuditTargetType.CATEGORY, categoryId, saved.getTitle());

        return toResponse(saved,
                courseRepository.countByCategory_Id(categoryId),
                articleRepository.countByCategory_Id(categoryId));
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {CacheNames.COURSE_LIST, CacheNames.COURSE_DETAIL, CacheNames.CATEGORIES}, allEntries = true)
    public void delete(Long categoryId) {
        Category category = findCategory(categoryId);

        // Category có cascade xuống courses: phải chặn để không xóa kéo theo khóa học
        if (courseRepository.countByCategory_Id(categoryId) > 0
                || articleRepository.countByCategory_Id(categoryId) > 0) {
            throw new AppException(ErrorCode.ADMIN_CATEGORY_IN_USE);
        }

        categoryRepository.deleteProfileLinks(categoryId);
        categoryRepository.delete(category);
        auditLogService.record(AuditAction.CATEGORY_DELETED, AuditTargetType.CATEGORY, categoryId, category.getTitle());
    }

    // Mô tả rỗng hoặc toàn khoảng trắng lưu thành null
    private static String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.strip();
    }

    private Category findCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));
    }

    private static Map<Long, Long> toCountMap(List<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
    }

    private static AdminCategoryResponse toResponse(Category category, long coursesCount, long articlesCount) {
        return new AdminCategoryResponse(
                category.getId(),
                category.getTitle(),
                category.getDescription(),
                category.getCategoryType(),
                category.isFeatured(),
                coursesCount,
                articlesCount,
                category.getCreatedAt(),
                category.getUpdatedAt());
    }
}
