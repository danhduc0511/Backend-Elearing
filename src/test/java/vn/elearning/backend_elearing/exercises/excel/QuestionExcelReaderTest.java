package vn.elearning.backend_elearing.exercises.excel;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportError;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.service.QuestionRules;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestionExcelReaderTest {

    private final QuestionExcelReader reader = new QuestionExcelReader(new QuestionRules());

    @Test
    void readsOneHundredValidQuestions() throws IOException {
        List<Object[]> rows = new ArrayList<>();
        for (int i = 1; i <= 100; i++) {
            rows.add(i % 3 == 0
                    ? row("ESSAY", "Tự luận " + i, null, null, null, 5, "HARD", "OOP", null, "Đủ ý")
                    : row("single", "Câu " + i, "Đúng", "Sai", "b", 1.5, null, null, "Giải thích", null));
        }

        List<ImportedQuestion> questions = reader.read(xlsx(rows));

        assertEquals(100, questions.size());
        ImportedQuestion first = questions.get(0);
        assertEquals(2, first.row());
        assertEquals(QuestionType.SINGLE_CHOICE, first.question().questionType());
        assertEquals(new BigDecimal("1.5"), first.question().score());
        assertEquals(Difficulty.MEDIUM, first.difficulty());
        assertTrue(first.question().options().get(1).isCorrect());
        ImportedQuestion essay = questions.get(2);
        assertEquals(QuestionType.ESSAY, essay.question().questionType());
        assertEquals("Đủ ý", essay.question().rubric());
        assertEquals(Difficulty.HARD, essay.difficulty());
    }

    @Test
    void readsMultipleChoiceAndSkipsBlankRows() throws IOException {
        List<Object[]> rows = new ArrayList<>();
        rows.add(row("MULTIPLE", "Số nguyên tố?", "2", "4", "A; C", null, "EASY", null, null, null, "5"));
        rows.add(new Object[0]);
        rows.add(row("SINGLE", "x", "A1", "B1", "A", null, null, null, null, null));

        List<ImportedQuestion> questions = reader.read(xlsx(rows));

        assertEquals(2, questions.size());
        assertEquals(List.of(true, false, true),
                questions.get(0).question().options().stream().map(o -> o.isCorrect()).toList());
        assertEquals(BigDecimal.ONE, questions.get(0).question().score());
        assertEquals(4, questions.get(1).row());
    }

    @Test
    void collectsErrorsOfAllRowsAndSavesNothing() throws IOException {
        List<Object[]> rows = List.of(
                row("SINGLE", "Đáp án G", "A1", "B1", "G", null, null, null, null, null),
                row("SINGLE", "Hai đáp án", "A1", "B1", "A,B", null, null, null, null, null),
                row("ESSAY", "Thiếu rubric", null, null, null, null, null, null, null, null),
                row("SINGLE", "Hợp lệ", "A1", "B1", "A", null, null, null, null, null),
                row("TRUE_FALSE", null, null, null, null, -1, "VERY_HARD", null, null, null));

        AppException exception = assertThrows(AppException.class, () -> reader.read(xlsx(rows)));

        assertEquals(ErrorCode.QUESTION_IMPORT_INVALID, exception.getErrorCode());
        List<QuestionImportError> errors = errors(exception);
        assertTrue(errors.contains(new QuestionImportError(2, "Đáp án đúng", "Đáp án 'G' không hợp lệ, chỉ dùng chữ A–F")));
        assertTrue(errors.contains(new QuestionImportError(3, "Đáp án đúng", "Câu SINGLE chỉ có đúng 1 đáp án")));
        assertTrue(errors.contains(new QuestionImportError(4, "Rubric", "Câu tự luận bắt buộc có rubric")));
        assertFalse(errors.stream().anyMatch(error -> error.row() == 5));
        assertEquals(List.of("Loại", "Nội dung", "Điểm", "Độ khó"),
                errors.stream().filter(error -> error.row() == 6).map(QuestionImportError::column).toList());
    }

    @Test
    void rejectsGapBetweenOptions() throws IOException {
        Object[] gap = row("SINGLE", "x", "A1", null, "A", null, null, null, null, null, "C1");

        AppException exception = assertThrows(AppException.class, () -> reader.read(xlsx(List.<Object[]>of(gap))));

        assertEquals(new QuestionImportError(2, "B", "Lựa chọn phải điền liên tục từ cột A, không bỏ trống ở giữa"),
                errors(exception).get(0));
    }

    @Test
    void rejectsCodeQuestionRows() throws IOException {
        Object[] code = row("code", "Viết hàm", null, null, null, null, null, null, null, null);

        AppException exception = assertThrows(AppException.class, () -> reader.read(xlsx(List.<Object[]>of(code))));

        assertEquals("Không import câu lập trình từ Excel", errors(exception).get(0).message());
    }

    @Test
    void rejectsWrongHeader() throws IOException {
        Workbook workbook = new XSSFWorkbook();
        workbook.createSheet().createRow(0).createCell(0).setCellValue("Type");

        AppException exception = assertThrows(AppException.class, () -> reader.read(file(workbook, "a.xlsx")));

        assertEquals(ErrorCode.QUESTION_IMPORT_INVALID, exception.getErrorCode());
        assertEquals(1, errors(exception).get(0).row());
    }

    @Test
    void rejectsInvalidFiles() throws IOException {
        assertFileInvalid(new MockMultipartFile("file", "a.xlsx", null, new byte[0]));
        assertFileInvalid(new MockMultipartFile("file", "a.xls", null, "x".getBytes(StandardCharsets.UTF_8)));
        assertFileInvalid(new MockMultipartFile("file", "a.xlsx", null, "không phải zip".getBytes(StandardCharsets.UTF_8)));
        assertFileInvalid(new MockMultipartFile("file", "a.xlsx", null, new byte[(int) QuestionExcelFormat.MAX_FILE_SIZE + 1]));
        assertFileInvalid(xlsx(List.of()));
    }

    @Test
    void rejectsMoreThanFiveHundredQuestions() throws IOException {
        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < 501; i++) {
            rows.add(row("SINGLE", "Câu " + i, "A1", "B1", "A", null, null, null, null, null));
        }
        assertFileInvalid(xlsx(rows));
    }

    @Test
    void templateHasDropdownsAndItsExamplesAreValid() throws IOException {
        byte[] template = new QuestionExcelTemplate().build();

        // Sheet "Câu hỏi" trống → không có câu nào
        assertFileInvalid(new MockMultipartFile("file", "mau.xlsx", null, template));

        // Đưa sheet "Ví dụ" lên đầu thì 3 câu ví dụ import được
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(template))) {
            workbook.setSheetOrder("Ví dụ", 0);
            assertEquals(3, reader.read(file(workbook, "vi-du.xlsx")).size());
        }

        // showDropDown="1" trong XML nghĩa là ẨN mũi tên danh sách chọn → không được có
        String sheetXml = zipEntry(template, "xl/worksheets/sheet1.xml");
        assertTrue(sheetXml.contains("<dataValidation"));
        assertFalse(sheetXml.contains("showDropDown=\"1\"") || sheetXml.contains("showDropDown=\"true\""));
    }

    // Loại, Nội dung, A, B, Đáp án, Điểm, Độ khó, Chủ đề, Giải thích, Rubric, [C]
    private Object[] row(String type, String content, String a, String b, String answer, Object score,
                         String difficulty, String tag, String explanation, String rubric, String... more) {
        Object[] values = new Object[QuestionExcelFormat.HEADERS.size()];
        values[QuestionExcelFormat.COL_TYPE] = type;
        values[QuestionExcelFormat.COL_CONTENT] = content;
        values[QuestionExcelFormat.COL_FIRST_OPTION] = a;
        values[QuestionExcelFormat.COL_FIRST_OPTION + 1] = b;
        if (more.length > 0) {
            values[QuestionExcelFormat.COL_FIRST_OPTION + 2] = more[0];
        }
        values[QuestionExcelFormat.COL_ANSWER] = answer;
        values[QuestionExcelFormat.COL_SCORE] = score;
        values[QuestionExcelFormat.COL_DIFFICULTY] = difficulty;
        values[QuestionExcelFormat.COL_TAG] = tag;
        values[QuestionExcelFormat.COL_EXPLANATION] = explanation;
        values[QuestionExcelFormat.COL_RUBRIC] = rubric;
        return values;
    }

    private MockMultipartFile xlsx(List<Object[]> rows) throws IOException {
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet(QuestionExcelFormat.DATA_SHEET);
        Row header = sheet.createRow(0);
        for (int i = 0; i < QuestionExcelFormat.HEADERS.size(); i++) {
            header.createCell(i).setCellValue(QuestionExcelFormat.HEADERS.get(i));
        }
        for (int r = 0; r < rows.size(); r++) {
            Row row = sheet.createRow(r + 1);
            Object[] values = rows.get(r);
            for (int c = 0; c < values.length; c++) {
                if (values[c] instanceof Number number) {
                    row.createCell(c).setCellValue(number.doubleValue());
                } else if (values[c] != null) {
                    row.createCell(c).setCellValue(values[c].toString());
                }
            }
        }
        return file(workbook, "cau-hoi.xlsx");
    }

    private MockMultipartFile file(Workbook workbook, String name) throws IOException {
        try (workbook; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            workbook.write(output);
            return new MockMultipartFile("file", name, QuestionExcelFormat.CONTENT_TYPE, output.toByteArray());
        }
    }

    private void assertFileInvalid(MockMultipartFile file) {
        AppException exception = assertThrows(AppException.class, () -> reader.read(file));
        assertEquals(ErrorCode.QUESTION_IMPORT_FILE_INVALID, exception.getErrorCode());
    }

    @SuppressWarnings("unchecked")
    private List<QuestionImportError> errors(AppException exception) {
        return (List<QuestionImportError>) exception.getDetails();
    }

    private String zipEntry(byte[] zip, String name) throws IOException {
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
