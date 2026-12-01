package vn.elearning.backend_elearing.course.service;

import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.course.dto.request.CreateCourseRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateCourseRequest;
import vn.elearning.backend_elearing.course.dto.response.CourseDetailResponse;
import vn.elearning.backend_elearing.course.dto.response.CreateCourseResponse;
import vn.elearning.backend_elearing.course.dto.response.TeacherCourseSummaryResponse;

public interface CourseService {
    CreateCourseResponse createCourse(CreateCourseRequest request, Long userId);
    CourseDetailResponse updateCourse(Long courseId, UpdateCourseRequest request, Long userId);
    String softDeleteCourse(Long courseId, Long userId);
    PageResponse<CourseDetailResponse> getAllCourse(int page, int size, String sortBy, String direction);
    CourseDetailResponse getCourseBySlug(String slug);
    PageResponse<TeacherCourseSummaryResponse> getMyCourses(Long userId, int page, int size, String sortBy, String direction);
}
