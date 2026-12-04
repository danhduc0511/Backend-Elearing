package vn.elearning.backend_elearing.exercises.dto.response;

import java.util.List;

// Kết quả import thành công: số câu đã lưu và id theo đúng thứ tự dòng trong file
public record QuestionImportResponse(int importedCount, List<String> questionIds) {
}
