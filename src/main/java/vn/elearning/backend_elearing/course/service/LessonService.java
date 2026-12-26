package vn.elearning.backend_elearing.course.service;

import vn.elearning.backend_elearing.course.dto.request.CreateLessonRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateLessonRequest;
import vn.elearning.backend_elearing.course.dto.response.CreateLessonResponse;
import vn.elearning.backend_elearing.course.dto.response.LessonDetailResponse;
import vn.elearning.backend_elearing.course.entity.Lesson;

import java.util.List;

public interface LessonService {
    /** Chỉ giảng viên chủ khóa; khóa đã xuất bản thì báo học viên đang học. */
    CreateLessonResponse createLesson(CreateLessonRequest request, Long userId);
    /** Người không có quyền xem nhận videoKey và markdownContent = null, canAccess = false. */
    List<LessonDetailResponse> getAllLessonByChapterId(Long chapterId, Long userId);
    LessonDetailResponse updateLesson(UpdateLessonRequest request, Long userId);
    /** Người không có quyền xem nhận videoKey và markdownContent = null, canAccess = false. */
    LessonDetailResponse getLessonById(Long lessonId, Long userId);
    /** Bài học mà người gọi xem được nội dung; không có quyền thì FORBIDDEN. */
    Lesson getViewableLesson(Long lessonId, Long userId);
    /** Chỉ giảng viên chủ khóa hoặc admin. */
    void deleteLesson(Long lessonId, Long userId);
}
