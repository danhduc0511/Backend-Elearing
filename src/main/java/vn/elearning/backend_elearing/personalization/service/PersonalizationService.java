package vn.elearning.backend_elearing.personalization.service;

import vn.elearning.backend_elearing.personalization.dto.response.WeakTopicsResponse;

public interface PersonalizationService {

    // Mức thành thạo của người học; courseId null là mọi khóa
    WeakTopicsResponse getWeakTopics(Long userId, Long courseId);
}
