package vn.elearning.backend_elearing.course.service;

import vn.elearning.backend_elearing.course.dto.request.CreateCourseRequest;
import vn.elearning.backend_elearing.course.dto.response.CreateCourseResponse;

public interface CourseService {
    CreateCourseResponse createCourse(CreateCourseRequest request, String actorEmail);
}
