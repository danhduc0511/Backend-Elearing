package vn.elearning.backend_elearing.personalization.service;

import vn.elearning.backend_elearing.personalization.dto.request.UpdateLearningProfileRequest;
import vn.elearning.backend_elearing.personalization.dto.response.LearningProfileResponse;

public interface LearningProfileService {

    // Hồ sơ của người học; chưa có thì trả giá trị mặc định, không tạo dòng mới
    LearningProfileResponse getProfile(Long userId);

    // Tạo mới hoặc ghi đè toàn bộ hồ sơ
    LearningProfileResponse updateProfile(Long userId, UpdateLearningProfileRequest request);
}
