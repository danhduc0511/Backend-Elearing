package vn.elearning.backend_elearing.exercises.excel;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportError;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Một dòng dữ liệu: đọc giá trị theo tên cột, kiểm tra các trường dùng chung và gom lỗi của dòng
final class ExcelRow {

    private static final BigDecimal DEFAULT_SCORE = BigDecimal.ONE;
    private static final BigDecimal MAX_SCORE_EXCLUSIVE = new BigDecimal("10000");

    private final int number;
    private final Map<String, String> values;
    private final Row row;
    private final List<String> headers;
    private final FormulaEvaluator evaluator;
    private final String sheet;
    private final List<QuestionImportError> errors;
    private final int errorsBefore;

    ExcelRow(int number, Map<String, String> values, Row row, List<String> headers, FormulaEvaluator evaluator,
             String sheet, List<QuestionImportError> errors) {
        this.number = number;
        this.values = values;
        this.row = row;
        this.headers = headers;
        this.evaluator = evaluator;
        this.sheet = sheet;
        this.errors = errors;
        this.errorsBefore = errors.size();
    }

    int number() {
        return number;
    }

    String get(String column) {
        return values.get(column);
    }

    void error(String column, String message) {
        errors.add(new QuestionImportError(sheet, number, column, message));
    }

    boolean hasErrors() {
        return errors.size() > errorsBefore;
    }

    // Chữ bắt buộc hoặc không, tối đa max ký tự
    String text(String column, int max, boolean required) {
        String value = get(column);
        if (value == null) {
            if (required) {
                error(column, column + " không được để trống");
            }
            return null;
        }
        if (value.length() > max) {
            error(column, column + " tối đa " + max + " ký tự");
        }
        return value;
    }

    // Ô số lấy giá trị thật (không qua định dạng hiển thị, tránh 1.5 bị làm tròn thành 2); ô chữ thì tự parse
    BigDecimal score() {
        String text = get(QuestionExcelFormat.SCORE);
        if (text == null) {
            return DEFAULT_SCORE;
        }
        BigDecimal score = number(QuestionExcelFormat.SCORE, text);
        if (score == null) {
            error(QuestionExcelFormat.SCORE, "Điểm phải là số");
            return null;
        }
        score = score.stripTrailingZeros();
        if (score.signum() <= 0) {
            error(QuestionExcelFormat.SCORE, "Điểm phải lớn hơn 0");
        } else if (score.scale() > 2 || score.compareTo(MAX_SCORE_EXCLUSIVE) >= 0) {
            error(QuestionExcelFormat.SCORE, "Điểm tối đa 4 chữ số phần nguyên và 2 chữ số thập phân");
        }
        return score;
    }

    // Số nguyên trong [min, max]; trống thì null
    Integer integer(String column, int min, int max) {
        String text = get(column);
        if (text == null) {
            return null;
        }
        BigDecimal value = number(column, text);
        if (value == null || value.stripTrailingZeros().scale() > 0) {
            error(column, column + " phải là số nguyên");
            return null;
        }
        if (value.compareTo(BigDecimal.valueOf(min)) < 0 || value.compareTo(BigDecimal.valueOf(max)) > 0) {
            error(column, column + " phải từ " + min + " đến " + max);
            return null;
        }
        return value.intValue();
    }

    Difficulty difficulty() {
        String value = get(QuestionExcelFormat.DIFFICULTY);
        if (value == null) {
            return Difficulty.MEDIUM;
        }
        try {
            return Difficulty.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            error(QuestionExcelFormat.DIFFICULTY, "Độ khó phải là EASY, MEDIUM hoặc HARD");
            return null;
        }
    }

    String tag() {
        return text(QuestionExcelFormat.TAG, 100, false);
    }

    private BigDecimal number(String column, String text) {
        Cell cell = row.getCell(headers.indexOf(column));
        try {
            CellType type = cell == null ? CellType.BLANK
                    : cell.getCellType() == CellType.FORMULA ? evaluator.evaluateFormulaCell(cell) : cell.getCellType();
            return type == CellType.NUMERIC
                    ? BigDecimal.valueOf(cell.getNumericCellValue())
                    : new BigDecimal(text.replace(',', '.'));
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
