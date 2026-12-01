package vn.elearning.backend_elearing.ai.service;

import vn.elearning.backend_elearing.ai.dto.response.EssayGrade;

import java.math.BigDecimal;

// Chấm câu tự luận bằng AI
public interface EssayGradingService {

    EssayGrade grade(String question, String rubric, BigDecimal maxScore, String answer);
}
