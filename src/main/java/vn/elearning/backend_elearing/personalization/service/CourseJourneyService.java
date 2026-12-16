package vn.elearning.backend_elearing.personalization.service;

import vn.elearning.backend_elearing.personalization.dto.response.LessonResourcesResponse;

// Lộ trình song song: tài nguyên một bài và hành trình học tập trong một khóa
public interface CourseJourneyService {

    LessonResourcesResponse getLessonResources(Long userId, Long courseId, Long lessonId);
}
