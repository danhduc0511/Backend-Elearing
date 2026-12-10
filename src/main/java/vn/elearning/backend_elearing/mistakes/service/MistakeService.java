package vn.elearning.backend_elearing.mistakes.service;

import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeResponse;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeSummaryResponse;
import vn.elearning.backend_elearing.mistakes.dto.response.PracticeResponse;
import vn.elearning.backend_elearing.mistakes.enums.MistakeStatus;

import java.util.List;

public interface MistakeService {

    // Sổ lỗi sai, chưa sửa trước; courseId null là mọi khóa đang học
    PageResponse<MistakeResponse> getMistakes(Long userId, Long courseId, String tag, MistakeStatus status,
                                              int page, int size);

    MistakeSummaryResponse getSummary(Long userId, Long courseId);

    // Tạo bộ ôn tập; đang có lượt dở trong khóa thì trả lượt đó
    PracticeResponse createPractice(Long userId, Long courseId, String tag);

    PracticeResponse submitPractice(Long userId, Long sessionId, List<UserAnswer> answers);

    PracticeResponse getPractice(Long userId, Long sessionId);
}
