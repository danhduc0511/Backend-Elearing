package vn.elearning.backend_elearing.admin.service;

import vn.elearning.backend_elearing.admin.dto.response.AdminCourseApprovalResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.course.dto.response.CourseReviewResponse;
import vn.elearning.backend_elearing.course.enums.CourseStaus;

import java.util.List;

public interface AdminCourseReviewService {

    // Danh sách khóa theo trạng thái (mặc định PENDING), mới cập nhật trước
    PageResponse<AdminCourseApprovalResponse> getApprovals(CourseStaus status, int page, int size);

    // PENDING -> PUBLISHED, ghi APPROVE
    CourseReviewResponse approve(Long adminId, Long courseId);

    // PENDING -> DRAFT, ghi REJECT kèm lý do
    CourseReviewResponse reject(Long adminId, Long courseId, String reason);

    // Lịch sử gửi/duyệt/từ chối của một khóa, mới nhất trước
    List<CourseReviewResponse> getReviews(Long courseId);
}
