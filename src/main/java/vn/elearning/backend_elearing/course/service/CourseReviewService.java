package vn.elearning.backend_elearing.course.service;

import vn.elearning.backend_elearing.course.dto.response.CourseReviewResponse;

public interface CourseReviewService {

    // Giảng viên chủ khóa gửi duyệt: DRAFT/UNPUBLISHED -> PENDING, ghi SUBMIT
    CourseReviewResponse submitForReview(Long courseId, Long teacherId);

    // Bước duyệt gần nhất của khóa (null nếu chưa từng gửi duyệt)
    CourseReviewResponse getLatestReview(Long courseId, Long teacherId);
}
