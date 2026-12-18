package vn.elearning.backend_elearing.exercises.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

// Một lỗi khi import Excel: sheet (chỉ có với file nhiều sheet), số dòng trong file, tên cột và lý do
@JsonInclude(JsonInclude.Include.NON_NULL)
public record QuestionImportError(String sheet, int row, String column, String message) {

    // File một sheet: không ghi tên sheet
    public QuestionImportError(int row, String column, String message) {
        this(null, row, column, message);
    }
}
