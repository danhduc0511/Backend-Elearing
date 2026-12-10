package vn.elearning.backend_elearing.admin.dto.response;

import vn.elearning.backend_elearing.course.enums.CategoryType;

import java.time.Instant;

// Danh mục cho trang quản trị, kèm số khóa học và bài viết đang dùng danh mục
public record AdminCategoryResponse(
        Long id,
        String title,
        String description,
        CategoryType categoryType,
        boolean featured,
        long coursesCount,
        long articlesCount,
        Instant createdAt,
        Instant updatedAt
) {
}
