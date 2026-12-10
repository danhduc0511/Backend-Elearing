package vn.elearning.backend_elearing.skiptests.service;

import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.skiptests.dto.response.SkipTestResponse;
import vn.elearning.backend_elearing.skiptests.dto.response.SkipTestStatusResponse;

import java.util.List;

public interface SkipTestService {

    SkipTestStatusResponse getStatus(Long userId, Long lessonId);

    /** Bắt đầu, hoặc trả lượt đang làm dở của bài */
    SkipTestResponse start(Long userId, Long lessonId);

    SkipTestResponse submit(Long userId, Long testId, List<UserAnswer> answers);

    SkipTestResponse get(Long userId, Long testId);
}
