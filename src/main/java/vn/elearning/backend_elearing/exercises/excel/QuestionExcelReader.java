package vn.elearning.backend_elearing.exercises.excel;

import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.dto.request.OptionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportError;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.service.QuestionRules;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import static vn.elearning.backend_elearing.exercises.excel.QuestionExcelFormat.*;

// Đọc file Excel ngân hàng câu hỏi. All-or-nothing: có dòng lỗi thì ném QUESTION_IMPORT_INVALID kèm toàn bộ lỗi
@Component
@RequiredArgsConstructor
public class QuestionExcelReader {

    private static final BigDecimal DEFAULT_SCORE = BigDecimal.ONE;
    private static final BigDecimal MAX_SCORE_EXCLUSIVE = new BigDecimal("10000");

    private final QuestionRules questionRules;

    public List<ImportedQuestion> read(MultipartFile file) {
        // 1. Kiểm tra file trước khi mở: có nội dung, ≤5 MB, đuôi .xlsx
        checkFile(file);

        // 2. Mở workbook rồi đọc sheet đầu tiên; đóng workbook khi xong
        Workbook workbook = open(file);
        try (workbook) {
            return readSheet(workbook);
        } catch (IOException exception) {
            throw new AppException(ErrorCode.QUESTION_IMPORT_FILE_INVALID);
        }
    }

    private void checkFile(MultipartFile file) {
        String name = file == null ? null : file.getOriginalFilename();
        if (file == null || file.isEmpty() || file.getSize() > MAX_FILE_SIZE
                || name == null || !name.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw new AppException(ErrorCode.QUESTION_IMPORT_FILE_INVALID);
        }
    }

    // File hỏng, .xls đổi đuôi, file mã hóa hay zip bomb đều làm POI ném lỗi → coi là file không hợp lệ
    private Workbook open(MultipartFile file) {
        try (InputStream input = file.getInputStream()) {
            return new XSSFWorkbook(input);
        } catch (IOException | RuntimeException exception) {
            throw new AppException(ErrorCode.QUESTION_IMPORT_FILE_INVALID);
        }
    }

    private List<ImportedQuestion> readSheet(Workbook workbook) {
        Sheet sheet = workbook.getSheetAt(0);
        DataFormatter formatter = new DataFormatter();
        FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
        List<QuestionImportError> errors = new ArrayList<>();

        // 1. Dòng tiêu đề phải đúng mẫu, sai thì dừng luôn vì các cột sẽ lệch
        checkHeader(sheet.getRow(0), formatter, errors);
        if (!errors.isEmpty()) {
            throw new AppException(ErrorCode.QUESTION_IMPORT_INVALID, errors);
        }

        // 2. Đọc từng dòng dữ liệu, bỏ dòng trống, gom lỗi của mọi dòng
        List<ImportedQuestion> questions = new ArrayList<>();
        int questionCount = 0;
        for (int index = 1; index <= sheet.getLastRowNum(); index++) {
            Row row = sheet.getRow(index);
            String[] values = readValues(row, formatter, evaluator);
            if (Arrays.stream(values).allMatch(Objects::isNull)) {
                continue;
            }
            if (++questionCount > MAX_QUESTIONS) {
                throw new AppException(ErrorCode.QUESTION_IMPORT_FILE_INVALID);
            }
            Cell scoreCell = row.getCell(COL_SCORE);
            ImportedQuestion question = parseRow(index + 1, values, scoreCell, evaluator, errors);
            if (question != null) {
                questions.add(question);
            }
        }

        // 3. File không có câu nào, hoặc có dòng lỗi → không trả câu nào
        if (questionCount == 0) {
            throw new AppException(ErrorCode.QUESTION_IMPORT_FILE_INVALID);
        }
        if (!errors.isEmpty()) {
            throw new AppException(ErrorCode.QUESTION_IMPORT_INVALID, errors);
        }
        return questions;
    }

    private void checkHeader(Row header, DataFormatter formatter, List<QuestionImportError> errors) {
        for (int column = 0; column < HEADERS.size(); column++) {
            String expected = HEADERS.get(column);
            String actual = header == null ? null : clean(formatter.formatCellValue(header.getCell(column)));
            if (!expected.equalsIgnoreCase(actual)) {
                errors.add(new QuestionImportError(1, expected, "Tiêu đề cột phải là '" + expected + "', hãy dùng file mẫu"));
            }
        }
    }

    // Giá trị hiển thị của từng ô (như người dùng thấy trên Excel), đã trim; ô trống thành null
    private String[] readValues(Row row, DataFormatter formatter, FormulaEvaluator evaluator) {
        String[] values = new String[HEADERS.size()];
        if (row == null) {
            return values;
        }
        for (int column = 0; column < values.length; column++) {
            values[column] = clean(formatter.formatCellValue(row.getCell(column), evaluator));
        }
        return values;
    }

    // Một dòng → câu hỏi; lỗi thì ghi vào errors và trả null
    private ImportedQuestion parseRow(int rowNumber, String[] values, Cell scoreCell, FormulaEvaluator evaluator,
                                      List<QuestionImportError> errors) {
        RowErrors rowErrors = new RowErrors(rowNumber, errors);

        QuestionType type = parseType(values[COL_TYPE]);
        if (isCodeType(values[COL_TYPE])) {
            rowErrors.add(COL_TYPE, "Không import câu lập trình từ Excel");
        } else if (type == null) {
            rowErrors.add(COL_TYPE, "Loại phải là SINGLE, MULTIPLE hoặc ESSAY");
        }

        String content = values[COL_CONTENT];
        if (content == null) {
            rowErrors.add(COL_CONTENT, "Nội dung không được để trống");
        } else if (content.length() > 5000) {
            rowErrors.add(COL_CONTENT, "Nội dung tối đa 5000 ký tự");
        }

        List<String> options = parseOptions(values, rowErrors);
        Set<Integer> correct = parseAnswer(values[COL_ANSWER], type, options.size(), rowErrors);
        String rubric = values[COL_RUBRIC];
        checkByType(type, options.size(), correct.size(), values[COL_ANSWER], rubric, rowErrors);

        BigDecimal score = parseScore(values[COL_SCORE], scoreCell, evaluator, rowErrors);
        Difficulty difficulty = parseDifficulty(values[COL_DIFFICULTY], rowErrors);
        String tag = checkLength(values[COL_TAG], 100, COL_TAG, rowErrors);
        String explanation = checkLength(values[COL_EXPLANATION], 2000, COL_EXPLANATION, rowErrors);
        checkLength(rubric, 5000, COL_RUBRIC, rowErrors);

        if (rowErrors.hasErrors()) {
            return null;
        }

        List<OptionRequest> optionRequests = type == QuestionType.ESSAY ? null : new ArrayList<>();
        if (optionRequests != null) {
            for (int i = 0; i < options.size(); i++) {
                optionRequests.add(new OptionRequest(options.get(i), correct.contains(i)));
            }
        }
        QuestionRequest request = new QuestionRequest(content, type, score, explanation, rubric, optionRequests);

        // Lưới an toàn: luật chung giống API tạo câu
        String violation = questionRules.findViolation(request);
        if (violation != null) {
            rowErrors.add(COL_TYPE, violation);
            return null;
        }
        return new ImportedQuestion(rowNumber, request, difficulty, tag);
    }

    private boolean isCodeType(String value) {
        return value != null && value.equalsIgnoreCase(QuestionType.CODE.name());
    }

    private QuestionType parseType(String value) {
        if (value == null) {
            return null;
        }
        return switch (value.toUpperCase(Locale.ROOT)) {
            case "SINGLE", "SINGLE_CHOICE" -> QuestionType.SINGLE_CHOICE;
            case "MULTIPLE", "MULTIPLE_CHOICE" -> QuestionType.MULTIPLE_CHOICE;
            case "ESSAY" -> QuestionType.ESSAY;
            default -> null;
        };
    }

    // Lựa chọn A–F phải điền liên tục từ A, không bỏ trống ở giữa
    private List<String> parseOptions(String[] values, RowErrors rowErrors) {
        int last = -1;
        for (int i = 0; i < MAX_OPTIONS; i++) {
            if (values[COL_FIRST_OPTION + i] != null) {
                last = i;
            }
        }
        List<String> options = new ArrayList<>();
        for (int i = 0; i <= last; i++) {
            int column = COL_FIRST_OPTION + i;
            String option = values[column];
            if (option == null) {
                rowErrors.add(column, "Lựa chọn phải điền liên tục từ cột A, không bỏ trống ở giữa");
                return List.of();
            }
            if (option.length() > 1000) {
                rowErrors.add(column, "Lựa chọn tối đa 1000 ký tự");
            }
            options.add(option);
        }
        return options;
    }

    // "A" hoặc "A,C" (cho phép dấu phẩy, chấm phẩy, khoảng trắng) → vị trí lựa chọn đúng (0 = A)
    private Set<Integer> parseAnswer(String value, QuestionType type, int optionCount, RowErrors rowErrors) {
        Set<Integer> correct = new LinkedHashSet<>();
        if (value == null || type == null || type == QuestionType.ESSAY) {
            return correct;
        }
        for (String token : value.toUpperCase(Locale.ROOT).split("[,;\\s]+")) {
            if (token.isEmpty()) {
                continue;
            }
            if (!token.matches("[A-F]")) {
                rowErrors.add(COL_ANSWER, "Đáp án '" + token + "' không hợp lệ, chỉ dùng chữ A–F");
                continue;
            }
            int index = token.charAt(0) - 'A';
            if (index >= optionCount) {
                rowErrors.add(COL_ANSWER, "Đáp án " + token + " trỏ vào lựa chọn đang trống");
            } else if (!correct.add(index)) {
                rowErrors.add(COL_ANSWER, "Đáp án " + token + " bị lặp");
            }
        }
        return correct;
    }

    private void checkByType(QuestionType type, int optionCount, int correctCount, String answer, String rubric,
                             RowErrors rowErrors) {
        if (type == QuestionType.ESSAY) {
            if (optionCount > 0) {
                rowErrors.add(COL_FIRST_OPTION, "Câu tự luận không có lựa chọn");
            }
            if (answer != null) {
                rowErrors.add(COL_ANSWER, "Câu tự luận để trống đáp án đúng");
            }
            if (rubric == null) {
                rowErrors.add(COL_RUBRIC, "Câu tự luận bắt buộc có rubric");
            }
            return;
        }
        if (type == null) {
            return;
        }
        if (optionCount < 2) {
            rowErrors.add(COL_FIRST_OPTION, "Câu trắc nghiệm cần ít nhất 2 lựa chọn");
        }
        if (answer == null) {
            rowErrors.add(COL_ANSWER, "Chưa nhập đáp án đúng");
        } else if (type == QuestionType.SINGLE_CHOICE && correctCount > 1) {
            rowErrors.add(COL_ANSWER, "Câu SINGLE chỉ có đúng 1 đáp án");
        }
    }

    // Ô số lấy giá trị thật (không qua định dạng hiển thị, tránh 1.5 bị làm tròn thành 2); ô chữ thì tự parse
    private BigDecimal parseScore(String text, Cell cell, FormulaEvaluator evaluator, RowErrors rowErrors) {
        if (text == null) {
            return DEFAULT_SCORE;
        }
        BigDecimal score;
        try {
            CellType type = cell == null ? CellType.BLANK
                    : cell.getCellType() == CellType.FORMULA ? evaluator.evaluateFormulaCell(cell) : cell.getCellType();
            score = type == CellType.NUMERIC
                    ? BigDecimal.valueOf(cell.getNumericCellValue())
                    : new BigDecimal(text.replace(',', '.'));
        } catch (NumberFormatException exception) {
            rowErrors.add(COL_SCORE, "Điểm phải là số");
            return null;
        }
        score = score.stripTrailingZeros();
        if (score.signum() <= 0) {
            rowErrors.add(COL_SCORE, "Điểm phải lớn hơn 0");
        } else if (score.scale() > 2 || score.compareTo(MAX_SCORE_EXCLUSIVE) >= 0) {
            rowErrors.add(COL_SCORE, "Điểm tối đa 4 chữ số phần nguyên và 2 chữ số thập phân");
        }
        return score;
    }

    private Difficulty parseDifficulty(String value, RowErrors rowErrors) {
        if (value == null) {
            return Difficulty.MEDIUM;
        }
        try {
            return Difficulty.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            rowErrors.add(COL_DIFFICULTY, "Độ khó phải là EASY, MEDIUM hoặc HARD");
            return null;
        }
    }

    private String checkLength(String value, int max, int column, RowErrors rowErrors) {
        if (value != null && value.length() > max) {
            rowErrors.add(column, HEADERS.get(column) + " tối đa " + max + " ký tự");
        }
        return value;
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    // Gom lỗi của một dòng vào danh sách chung, cột ghi theo tiêu đề
    private record RowErrors(int row, List<QuestionImportError> errors, int startSize) {
        RowErrors(int row, List<QuestionImportError> errors) {
            this(row, errors, errors.size());
        }

        void add(int column, String message) {
            errors.add(new QuestionImportError(row, HEADERS.get(column), message));
        }

        boolean hasErrors() {
            return errors.size() > startSize;
        }
    }
}
