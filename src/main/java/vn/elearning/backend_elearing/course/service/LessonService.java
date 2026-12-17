package vn.elearning.backend_elearing.course.service;

import vn.elearning.backend_elearing.course.dto.request.CreateLessonRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateLessonRequest;
import vn.elearning.backend_elearing.course.dto.response.CreateLessonResponse;
import vn.elearning.backend_elearing.course.dto.response.LessonDetailResponse;

import java.util.List;

public interface LessonService {
    /** Chỉ giảng viên chủ khóa; khóa đã xuất bản thì báo học viên đang học. */
    CreateLessonResponse createLesson(CreateLessonRequest request, Long userId);
    List<LessonDetailResponse> getAllLessonByChapterId(Long chapterId);
    LessonDetailResponse updateLesson(UpdateLessonRequest request, Long userId);
    LessonDetailResponse getLessonById(Long lessonId);
    void deleteLesson(Long lessonId);
}
