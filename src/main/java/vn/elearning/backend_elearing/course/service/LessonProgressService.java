package vn.elearning.backend_elearing.course.service;

import vn.elearning.backend_elearing.course.dto.response.CourseProgressResponse;
import vn.elearning.backend_elearing.course.dto.request.UpdateProgressRequest;

public interface LessonProgressService {
    //Call khi : pause video , next Lesson , complete Lesson
    void upsertProgress(Long userId, Long lessonId, UpdateProgressRequest request);
    CourseProgressResponse getCourseProgress(Long userId, Long courseId);
}
