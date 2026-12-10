package vn.elearning.backend_elearing.mistakes.service;

import vn.elearning.backend_elearing.mistakes.dto.response.MistakeExplanationResponse;

public interface MistakeExplanationService {

    // AI giải thích lần sai gần nhất của câu; dùng lại bản đã lưu cho cùng tập đáp án
    MistakeExplanationResponse explain(Long userId, Long questionId);
}
