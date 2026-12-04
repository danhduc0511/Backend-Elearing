package vn.elearning.backend_elearing.exercises.excel;

import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;

// Một dòng Excel hợp lệ đã chuyển thành câu hỏi; row là số dòng trong file (đếm từ 1)
public record ImportedQuestion(int row, QuestionRequest question, Difficulty difficulty, String tag) {
}
