package vn.elearning.backend_elearing.course.dto.response;

import lombok.Builder;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.CourseType;

import java.math.BigDecimal;
import java.util.List;

@Builder
public record CourseDetailResponse(
        Long id,
        String title,
        String slug,
        String description,
        List<String> prerequisites,
        List<String> whatYouWillLearn,
        BigDecimal price,
        int durationHours,
        CourseLevel courseLevel,
        CourseType courseType,
        String thumbnailUrl,
        CourseStaus courseStaus,
        List<ChapterResponse> chapters,
        Long teacherId,
        Long categoryId,
        // Tên danh mục: FE lọc khóa theo danh mục mà không phải gọi thêm API danh mục
        String categoryName,
        // Điểm đánh giá (đánh giá đang hiện): null khi chưa có đánh giá
        Double ratingAverage,
        long ratingCount
) {
}
