package vn.elearning.backend_elearing.exercises.excel;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.dto.request.CodeQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportError;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.QuestionImportType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.service.QuestionRules;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static vn.elearning.backend_elearing.exercises.excel.QuestionExcelFormat.*;
import static vn.elearning.backend_elearing.exercises.enums.QuestionImportType.CHOICE;
import static vn.elearning.backend_elearing.exercises.enums.QuestionImportType.CODE;
import static vn.elearning.backend_elearing.exercises.enums.QuestionImportType.ESSAY;

class QuestionExcelReaderTest {

    private final QuestionExcelReader reader = new QuestionExcelReader(new QuestionRules());

    // ---------------------------------------------------------------- Trắc nghiệm

    @Test
    void choiceReadsOneHundredQuestions() throws IOException {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 1; i <= 100; i++) {
            rows.add(i % 2 == 0
                    ? row(TYPE, "single", CONTENT, "Câu " + i, "A", "Đúng", "B", "Sai", ANSWER, "a", SCORE, 1.5, EXPLANATION, "Vì")
                    : row(TYPE, "MULTIPLE", CONTENT, "Câu " + i, "A", "2", "B", "4", "C", "5", ANSWER, "A; C", DIFFICULTY, "easy"));
        }

        List<ImportedQuestion> questions = reader.read(file(sheet(DATA_SHEET, CHOICE_HEADERS, rows)), CHOICE);

        assertEquals(100, questions.size());
        ImportedQuestion multiple = questions.get(0);
        assertEquals(2, multiple.row());
        assertEquals(QuestionType.MULTIPLE_CHOICE, multiple.question().questionType());
        assertEquals(List.of(true, false, true), multiple.question().options().stream().map(o -> o.isCorrect()).toList());
        assertEquals(BigDecimal.ONE, multiple.question().score());
        assertEquals(Difficulty.EASY, multiple.difficulty());
        ImportedQuestion single = questions.get(1);
        assertEquals(QuestionType.SINGLE_CHOICE, single.question().questionType());
        assertEquals(new BigDecimal("1.5"), single.question().score());
        assertEquals(Difficulty.MEDIUM, single.difficulty());
        assertEquals("Vì", single.question().explanation());
    }

    @Test
    void choiceCollectsErrorsOfAllRowsAndSavesNothing() throws IOException {
        List<Map<String, Object>> rows = List.of(
                row(TYPE, "SINGLE", CONTENT, "Đáp án G", "A", "x", "B", "y", ANSWER, "G"),
                row(TYPE, "SINGLE", CONTENT, "Hai đáp án", "A", "x", "B", "y", ANSWER, "A,B"),
                row(TYPE, "ESSAY", CONTENT, "Tự luận"),
                row(TYPE, "SINGLE", CONTENT, "Bỏ trống B", "A", "x", "C", "z", ANSWER, "A"));

        List<QuestionImportError> errors = invalid(() -> reader.read(file(sheet(DATA_SHEET, CHOICE_HEADERS, rows)), CHOICE));

        assertTrue(errors.contains(new QuestionImportError(2, ANSWER, "Đáp án 'G' không hợp lệ, chỉ dùng chữ A–F")));
        assertTrue(errors.contains(new QuestionImportError(3, ANSWER, "Câu SINGLE chỉ có đúng 1 đáp án")));
        assertTrue(errors.contains(new QuestionImportError(4, TYPE,
                "Loại phải là SINGLE hoặc MULTIPLE; tự luận và lập trình dùng file mẫu riêng")));
        assertTrue(errors.contains(new QuestionImportError(5, "B", "Lựa chọn phải điền liên tục từ cột A, không bỏ trống ở giữa")));
        assertNull(errors.get(0).sheet());
    }

    @Test
    void choiceRejectsMoreThanFiveHundredQuestions() throws IOException {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < 501; i++) {
            rows.add(row(TYPE, "SINGLE", CONTENT, "Câu " + i, "A", "x", "B", "y", ANSWER, "A"));
        }
        assertFileInvalid(file(sheet(DATA_SHEET, CHOICE_HEADERS, rows)), CHOICE);
    }

    // ---------------------------------------------------------------- Tự luận

    @Test
    void essayReadsRubricAndDefaults() throws IOException {
        List<Map<String, Object>> rows = List.of(
                row(CONTENT, "Trình bày đa hình", RUBRIC, "Định nghĩa (2đ)", SCORE, 5, DIFFICULTY, "HARD", TAG, "OOP"),
                row(CONTENT, "Giải thích JOIN", RUBRIC, "Đủ ý"));

        List<ImportedQuestion> questions = reader.read(file(sheet(DATA_SHEET, ESSAY_HEADERS, rows)), ESSAY);

        assertEquals(2, questions.size());
        assertEquals(QuestionType.ESSAY, questions.get(0).question().questionType());
        assertEquals("Định nghĩa (2đ)", questions.get(0).question().rubric());
        assertEquals(new BigDecimal("5"), questions.get(0).question().score());
        assertEquals("OOP", questions.get(0).tag());
        assertEquals(BigDecimal.ONE, questions.get(1).question().score());
        assertEquals(Difficulty.MEDIUM, questions.get(1).difficulty());
    }

    @Test
    void essayRequiresRubric() throws IOException {
        List<Map<String, Object>> rows = List.of(row(CONTENT, "Thiếu rubric", SCORE, "abc"));

        List<QuestionImportError> errors = invalid(() -> reader.read(file(sheet(DATA_SHEET, ESSAY_HEADERS, rows)), ESSAY));

        assertTrue(errors.contains(new QuestionImportError(2, RUBRIC, "Rubric không được để trống")));
        assertTrue(errors.contains(new QuestionImportError(2, SCORE, "Điểm phải là số")));
    }

    @Test
    void fileOfAnotherTypeFailsOnHeader() throws IOException {
        List<Map<String, Object>> rows = List.of(row(CONTENT, "x", RUBRIC, "y"));

        List<QuestionImportError> errors = invalid(() -> reader.read(file(sheet(DATA_SHEET, ESSAY_HEADERS, rows)), CHOICE));

        assertEquals(1, errors.get(0).row());
        assertEquals("Tiêu đề cột phải là 'Loại', hãy dùng đúng file mẫu của loại này", errors.get(0).message());
    }

    // ---------------------------------------------------------------- Lập trình

    @Test
    void codeJoinsTestsByIdAndKeepsTheirRows() throws IOException {
        Workbook workbook = new XSSFWorkbook();
        addSheet(workbook, DATA_SHEET, CODE_HEADERS, List.of(
                row(CODE_ID, "TONG", CONTENT, "a + b", LANGUAGES, "python, Java", SOLUTION_LANGUAGE, "PYTHON",
                        SOLUTION, "a, b = map(int, input().split())\nprint(a + b)", STARTER, "# code",
                        TIME_LIMIT, 3000, SCORE, 2),
                row(CODE_ID, "SQL1", CONTENT, "Lấy tên", LANGUAGES, "SQL", SQL_SETUP, "CREATE TABLE t(x INT);")));
        addSheet(workbook, TEST_SHEET, TEST_HEADERS, List.of(
                row(CODE_ID, "SQL1", OUTPUT, "1", SAMPLE, "Có"),
                row(CODE_ID, "TONG", INPUT, "1 2", OUTPUT, "3", SAMPLE, "Có"),
                row(CODE_ID, "TONG", INPUT, "5\n6", OUTPUT, "11"),
                row(CODE_ID, "SQL1", OUTPUT, "2", SAMPLE, "Không")));

        List<ImportedQuestion> questions = reader.read(file(workbook), CODE);

        assertEquals(2, questions.size());
        ImportedQuestion tong = questions.get(0);
        CodeQuestionRequest code = tong.question().code();
        assertEquals(QuestionType.CODE, tong.question().questionType());
        assertEquals(List.of(CodeLanguage.PYTHON, CodeLanguage.JAVA), code.languages());
        assertEquals(Map.of(CodeLanguage.PYTHON, "# code"), code.starterCode());
        assertEquals(3000, code.timeLimitMs());
        assertEquals(2, code.testCases().size());
        assertEquals("5\n6", code.testCases().get(1).input());
        assertFalse(code.testCases().get(1).sample());
        assertEquals(List.of(3, 4), tong.testRows());
        CodeQuestionRequest sql = questions.get(1).question().code();
        assertEquals("", sql.testCases().get(0).input());
        assertNull(sql.solutionCode());
        assertEquals(List.of(2, 5), questions.get(1).testRows());
    }

    @Test
    void codeReportsErrorsWithSheetName() throws IOException {
        Workbook workbook = new XSSFWorkbook();
        addSheet(workbook, DATA_SHEET, CODE_HEADERS, List.of(
                row(CODE_ID, "A", CONTENT, "x", LANGUAGES, "RUBY"),
                row(CODE_ID, "A", CONTENT, "y", LANGUAGES, "PYTHON", SOLUTION, "print(1)"),
                row(CODE_ID, "B", CONTENT, "z", LANGUAGES, "PYTHON"),
                row(CODE_ID, "C", CONTENT, "w", LANGUAGES, "SQL")));
        addSheet(workbook, TEST_SHEET, TEST_HEADERS, List.of(
                row(CODE_ID, "X", OUTPUT, "1"),
                row(CODE_ID, "B", OUTPUT, "1", SAMPLE, "Có"),
                row(CODE_ID, "B", SAMPLE, "maybe")));

        List<QuestionImportError> errors = invalid(() -> reader.read(file(workbook), CODE));

        assertTrue(errors.contains(new QuestionImportError(DATA_SHEET, 2, LANGUAGES,
                "Ngôn ngữ 'RUBY' không hợp lệ, chỉ dùng PYTHON, JAVA, CPP, C, JAVASCRIPT, SQL")));
        assertTrue(errors.contains(new QuestionImportError(DATA_SHEET, 3, CODE_ID, "Mã câu bị trùng với dòng 2")));
        assertTrue(errors.contains(new QuestionImportError(DATA_SHEET, 3, SOLUTION,
                "Lời giải mẫu và Ngôn ngữ lời giải phải có cả hai hoặc trống cả hai")));
        assertTrue(errors.contains(new QuestionImportError(DATA_SHEET, 5, SQL_SETUP, "Câu có SQL bắt buộc có SQL khởi tạo")));
        assertTrue(errors.contains(new QuestionImportError(TEST_SHEET, 2, CODE_ID, "Mã câu 'X' không có trong sheet Câu hỏi")));
        assertTrue(errors.contains(new QuestionImportError(TEST_SHEET, 4, OUTPUT, "Output mong đợi không được để trống")));
        assertTrue(errors.contains(new QuestionImportError(TEST_SHEET, 4, SAMPLE, "Mẫu phải là Có hoặc Không")));
    }

    @Test
    void codeNeedsSampleAndHiddenTests() throws IOException {
        Workbook workbook = new XSSFWorkbook();
        addSheet(workbook, DATA_SHEET, CODE_HEADERS, List.of(
                row(CODE_ID, "A", CONTENT, "x", LANGUAGES, "PYTHON"),
                row(CODE_ID, "B", CONTENT, "y", LANGUAGES, "PYTHON")));
        addSheet(workbook, TEST_SHEET, TEST_HEADERS, List.of(
                row(CODE_ID, "A", OUTPUT, "1", SAMPLE, "Có"),
                row(CODE_ID, "A", OUTPUT, "2", SAMPLE, "Có")));

        List<QuestionImportError> errors = invalid(() -> reader.read(file(workbook), CODE));

        assertTrue(errors.contains(new QuestionImportError(DATA_SHEET, 2, CODE_ID, "Cần ít nhất một test ẩn")));
        assertTrue(errors.contains(new QuestionImportError(DATA_SHEET, 3, CODE_ID, "Câu lập trình cần từ 1 đến 20 test")));
    }

    @Test
    void codeNeedsTestSheet() throws IOException {
        Workbook workbook = new XSSFWorkbook();
        addSheet(workbook, DATA_SHEET, CODE_HEADERS, List.of(row(CODE_ID, "A", CONTENT, "x", LANGUAGES, "PYTHON")));

        List<QuestionImportError> errors = invalid(() -> reader.read(file(workbook), CODE));

        assertEquals(new QuestionImportError(TEST_SHEET, 1, TEST_SHEET, "Thiếu sheet 'Test', hãy dùng đúng file mẫu của loại này"),
                errors.get(0));
    }

    // ---------------------------------------------------------------- File và file mẫu

    @Test
    void rejectsInvalidFiles() throws IOException {
        assertFileInvalid(new MockMultipartFile("file", "a.xlsx", null, new byte[0]), CHOICE);
        assertFileInvalid(new MockMultipartFile("file", "a.xls", null, "x".getBytes(StandardCharsets.UTF_8)), ESSAY);
        assertFileInvalid(new MockMultipartFile("file", "a.xlsx", null, "không phải zip".getBytes(StandardCharsets.UTF_8)), CODE);
        assertFileInvalid(new MockMultipartFile("file", "a.xlsx", null, new byte[(int) MAX_FILE_SIZE + 1]), CHOICE);
        assertFileInvalid(file(sheet(DATA_SHEET, CHOICE_HEADERS, List.of())), CHOICE);
    }

    @Test
    void templatesAreEmptyAndTheirExamplesAreValid() throws IOException {
        Map<QuestionImportType, Integer> exampleCounts = Map.of(CHOICE, 2, ESSAY, 1, CODE, 2);
        for (QuestionImportType type : QuestionImportType.values()) {
            byte[] template = new QuestionExcelTemplate().build(type);

            // Sheet để điền đang trống → không có câu nào
            assertFileInvalid(new MockMultipartFile("file", "mau.xlsx", null, template), type);

            // Đổi tên sheet ví dụ thành sheet dữ liệu thì các câu ví dụ import được
            try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(template))) {
                workbook.removeSheetAt(workbook.getSheetIndex(DATA_SHEET));
                if (type == CODE) {
                    workbook.removeSheetAt(workbook.getSheetIndex(TEST_SHEET));
                    workbook.setSheetName(workbook.getSheetIndex("Ví dụ - Câu hỏi"), DATA_SHEET);
                    workbook.setSheetName(workbook.getSheetIndex("Ví dụ - Test"), TEST_SHEET);
                } else {
                    workbook.setSheetName(workbook.getSheetIndex("Ví dụ"), DATA_SHEET);
                }
                assertEquals(exampleCounts.get(type), reader.read(file(workbook), type).size(), type.name());
            }

            // showDropDown="1" trong XML nghĩa là ẨN mũi tên danh sách chọn → không được có
            String sheetXml = zipEntry(template, "xl/worksheets/sheet1.xml");
            assertTrue(sheetXml.contains("<dataValidation"));
            assertFalse(sheetXml.contains("showDropDown=\"1\"") || sheetXml.contains("showDropDown=\"true\""));
        }
    }

    // ---------------------------------------------------------------- Hỗ trợ

    // Cặp (tên cột, giá trị) xen kẽ
    private static Map<String, Object> row(Object... pairs) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            values.put((String) pairs[i], pairs[i + 1]);
        }
        return values;
    }

    private static Workbook sheet(String name, List<String> headers, List<Map<String, Object>> rows) {
        Workbook workbook = new XSSFWorkbook();
        addSheet(workbook, name, headers, rows);
        return workbook;
    }

    private static void addSheet(Workbook workbook, String name, List<String> headers, List<Map<String, Object>> rows) {
        Sheet sheet = workbook.createSheet(name);
        Row header = sheet.createRow(0);
        Map<String, Integer> columns = new HashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            header.createCell(i).setCellValue(headers.get(i));
            columns.put(headers.get(i), i);
        }
        for (int r = 0; r < rows.size(); r++) {
            Row row = sheet.createRow(r + 1);
            rows.get(r).forEach((column, value) -> {
                int index = columns.get(column);
                if (value instanceof Number number) {
                    row.createCell(index).setCellValue(number.doubleValue());
                } else if (value != null) {
                    row.createCell(index).setCellValue(value.toString());
                }
            });
        }
    }

    private static MockMultipartFile file(Workbook workbook) throws IOException {
        try (workbook; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            workbook.write(output);
            return new MockMultipartFile("file", "cau-hoi.xlsx", CONTENT_TYPE, output.toByteArray());
        }
    }

    private void assertFileInvalid(MockMultipartFile file, QuestionImportType type) {
        AppException exception = assertThrows(AppException.class, () -> reader.read(file, type));
        assertEquals(ErrorCode.QUESTION_IMPORT_FILE_INVALID, exception.getErrorCode());
    }

    @SuppressWarnings("unchecked")
    private static List<QuestionImportError> invalid(org.junit.jupiter.api.function.Executable call) {
        AppException exception = assertThrows(AppException.class, call);
        assertEquals(ErrorCode.QUESTION_IMPORT_INVALID, exception.getErrorCode());
        return (List<QuestionImportError>) exception.getDetails();
    }

    private static String zipEntry(byte[] zip, String name) throws IOException {
        try (ZipInputStream input = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry entry; (entry = input.getNextEntry()) != null; ) {
                if (entry.getName().equals(name)) {
                    return new String(input.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        throw new IllegalStateException("Không có " + name);
    }
}
