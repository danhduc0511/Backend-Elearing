package vn.elearning.backend_elearing.exercises.dto.response;

// Một lỗi khi import Excel: số dòng trong file, tên cột và lý do
public record QuestionImportError(int row, String column, String message) {
}
