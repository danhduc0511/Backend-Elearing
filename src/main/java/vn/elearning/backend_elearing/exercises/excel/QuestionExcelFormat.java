package vn.elearning.backend_elearing.exercises.excel;

import vn.elearning.backend_elearing.exercises.enums.QuestionImportType;

import java.util.List;

// Cấu trúc file Excel ngân hàng câu hỏi theo từng loại: dùng chung cho file mẫu và phần đọc file
public final class QuestionExcelFormat {

    public static final String CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    public static final String DATA_SHEET = "Câu hỏi";
    public static final String TEST_SHEET = "Test";

    public static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    public static final int MAX_QUESTIONS = 500;
    public static final int MAX_OPTIONS = 6;

    // Tên cột (dòng 1)
    public static final String TYPE = "Loại";
    public static final String CONTENT = "Nội dung";
    public static final List<String> OPTIONS = List.of("A", "B", "C", "D", "E", "F");
    public static final String ANSWER = "Đáp án đúng";
    public static final String SCORE = "Điểm";
    public static final String DIFFICULTY = "Độ khó";
    public static final String TAG = "Chủ đề";
    public static final String EXPLANATION = "Giải thích";
    public static final String RUBRIC = "Rubric";
    public static final String CODE_ID = "Mã câu";
    public static final String LANGUAGES = "Ngôn ngữ";
    public static final String SOLUTION_LANGUAGE = "Ngôn ngữ lời giải";
    public static final String SOLUTION = "Lời giải mẫu";
    public static final String STARTER = "Code khởi đầu";
    public static final String SQL_SETUP = "SQL khởi tạo";
    public static final String TIME_LIMIT = "Thời gian (ms)";
    public static final String INPUT = "Input";
    public static final String OUTPUT = "Output mong đợi";
    public static final String SAMPLE = "Mẫu";

    public static final List<String> CHOICE_HEADERS = List.of(
            TYPE, CONTENT, "A", "B", "C", "D", "E", "F", ANSWER, SCORE, DIFFICULTY, TAG, EXPLANATION);
    public static final List<String> ESSAY_HEADERS = List.of(CONTENT, RUBRIC, SCORE, DIFFICULTY, TAG);
    public static final List<String> CODE_HEADERS = List.of(
            CODE_ID, CONTENT, LANGUAGES, SOLUTION_LANGUAGE, SOLUTION, STARTER, SQL_SETUP, TIME_LIMIT, SCORE, DIFFICULTY, TAG);
    public static final List<String> TEST_HEADERS = List.of(CODE_ID, INPUT, OUTPUT, SAMPLE);

    public static final List<String> TYPE_VALUES = List.of("SINGLE", "MULTIPLE");
    public static final List<String> DIFFICULTY_VALUES = List.of("EASY", "MEDIUM", "HARD");
    public static final List<String> SAMPLE_VALUES = List.of("Có", "Không");

    public static String templateFileName(QuestionImportType type) {
        return switch (type) {
            case CHOICE -> "mau-trac-nghiem.xlsx";
            case ESSAY -> "mau-tu-luan.xlsx";
            case CODE -> "mau-lap-trinh.xlsx";
        };
    }

    private QuestionExcelFormat() {
    }
}
