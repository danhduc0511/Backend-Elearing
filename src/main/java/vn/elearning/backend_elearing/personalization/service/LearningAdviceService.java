package vn.elearning.backend_elearing.personalization.service;

import vn.elearning.backend_elearing.personalization.dto.response.AdviceResponse;

public interface LearningAdviceService {

    // Lời khuyên AI; dùng lại bản tạo dưới 24h trừ khi refresh = true
    AdviceResponse getAdvice(Long userId, Long courseId, boolean refresh);
}
