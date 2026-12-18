package vn.elearning.backend_elearing.exercises.excel;

import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;

import java.util.List;

// Một dòng Excel hợp lệ đã chuyển thành câu hỏi; row là số dòng trong file (đếm từ 1).
// testRows: số dòng ở sheet Test của từng test (câu lập trình), cùng thứ tự với code.testCases; câu khác rỗng
public record ImportedQuestion(int row, QuestionRequest question, Difficulty difficulty, String tag, List<Integer> testRows) {

    public ImportedQuestion(int row, QuestionRequest question, Difficulty difficulty, String tag) {
        this(row, question, difficulty, tag, List.of());
    }
}
