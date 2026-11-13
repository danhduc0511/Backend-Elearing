package vn.elearning.backend_elearing.course.service;

import vn.elearning.backend_elearing.course.dto.request.EnrollCourseRequest;
import vn.elearning.backend_elearing.course.dto.response.EnrollmentResponse;

import java.util.List;

public interface EnrollService {
    EnrollmentResponse enrollCourse(Long userId, EnrollCourseRequest request);
    List<EnrollmentResponse> getMyEnrollments(Long userId);
}
