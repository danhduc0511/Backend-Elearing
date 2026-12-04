package vn.elearning.backend_elearing.exercises.excel;

import java.util.List;

// Cấu trúc file Excel ngân hàng câu hỏi: dùng chung cho file mẫu và phần đọc file
public final class QuestionExcelFormat {

    public static final String CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    public static final String TEMPLATE_FILE_NAME = "mau-ngan-hang-cau-hoi.xlsx";
    public static final String DATA_SHEET = "Câu hỏi";

    public static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    public static final int MAX_QUESTIONS = 500;
    public static final int MAX_OPTIONS = 6;

    // Chỉ số cột (POI đếm từ 0: cột A = 0)
    public static final int COL_TYPE = 0;
    public static final int COL_CONTENT = 1;
    public static final int COL_FIRST_OPTION = 2;
    public static final int COL_ANSWER = COL_FIRST_OPTION + MAX_OPTIONS;
    public static final int COL_SCORE = COL_ANSWER + 1;
    public static final int COL_DIFFICULTY = COL_SCORE + 1;
    public static final int COL_TAG = COL_DIFFICULTY + 1;
    public static final int COL_EXPLANATION = COL_TAG + 1;
    public static final int COL_RUBRIC = COL_EXPLANATION + 1;

    // Tiêu đề dòng 1, đúng thứ tự cột
    public static final List<String> HEADERS = List.of(
            "Loại", "Nội dung", "A", "B", "C", "D", "E", "F",
            "Đáp án đúng", "Điểm", "Độ khó", "Chủ đề", "Giải thích", "Rubric");

    public static final List<String> TYPE_VALUES = List.of("SINGLE", "MULTIPLE", "ESSAY");
    public static final List<String> DIFFICULTY_VALUES = List.of("EASY", "MEDIUM", "HARD");

    private QuestionExcelFormat() {
    }
}
