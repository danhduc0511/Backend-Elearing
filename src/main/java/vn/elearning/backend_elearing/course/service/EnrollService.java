package vn.elearning.backend_elearing.course.service;

import vn.elearning.backend_elearing.course.dto.request.EnrollCourseRequest;
import vn.elearning.backend_elearing.course.dto.response.EnrollmentResponse;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.user.entity.User;

import java.math.BigDecimal;

import java.util.List;

public interface EnrollService {
    EnrollmentResponse enrollCourse(Long userId, EnrollCourseRequest request);
    List<EnrollmentResponse> getMyEnrollments(Long userId);

    /**
     * Ghi danh sau khi đã nhận tiền (webhook thanh toán gọi, trong transaction của nó):
     * tạo ghi danh ACTIVE với giá đã trả và gửi thông báo như đăng ký thường.
     * Không kiểm tra giá hay trạng thái khóa; bên gọi tự kiểm tra học viên chưa có ghi danh.
     */
    Enrollment enrollPaid(User student, Course course, BigDecimal pricePaid);
}
