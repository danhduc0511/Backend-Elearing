package vn.elearning.backend_elearing.exercises.excel;

import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportError;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// Một sheet đã đúng tiêu đề: đọc từng dòng dữ liệu thành giá trị theo tên cột
final class ExcelSheet {

    private final Sheet sheet;
    private final List<String> headers;
    private final String label;
    private final List<QuestionImportError> errors;
    private final DataFormatter formatter = new DataFormatter();
    private final FormulaEvaluator evaluator;

    private ExcelSheet(Sheet sheet, List<String> headers, String label, List<QuestionImportError> errors) {
        this.sheet = sheet;
        this.headers = headers;
        this.label = label;
        this.errors = errors;
        this.evaluator = sheet.getWorkbook().getCreationHelper().createFormulaEvaluator();
    }

    // Tìm sheet theo tên và kiểm tra dòng tiêu đề; sai thì ghi lỗi và trả null (các cột sẽ lệch nên không đọc tiếp).
    // label: tên sheet ghi vào lỗi, null với file chỉ có một sheet dữ liệu
    static ExcelSheet open(Workbook workbook, String name, List<String> headers, String label,
                           List<QuestionImportError> errors) {
        Sheet sheet = workbook.getSheet(name);
        if (sheet == null) {
            errors.add(new QuestionImportError(label, 1, name, "Thiếu sheet '" + name + "', hãy dùng đúng file mẫu của loại này"));
            return null;
        }
        Row header = sheet.getRow(0);
        DataFormatter formatter = new DataFormatter();
        int before = errors.size();
        for (int column = 0; column < headers.size(); column++) {
            String expected = headers.get(column);
            String actual = header == null ? null : clean(formatter.formatCellValue(header.getCell(column)));
            if (!expected.equalsIgnoreCase(actual)) {
                errors.add(new QuestionImportError(label, 1, expected,
                        "Tiêu đề cột phải là '" + expected + "', hãy dùng đúng file mẫu của loại này"));
            }
        }
        return errors.size() > before ? null : new ExcelSheet(sheet, headers, label, errors);
    }

    // Các dòng có dữ liệu (bỏ dòng trống), giá trị như người dùng thấy trên Excel, đã trim; ô trống thành null
    List<ExcelRow> rows() {
        List<ExcelRow> rows = new ArrayList<>();
        for (int index = 1; index <= sheet.getLastRowNum(); index++) {
            Row row = sheet.getRow(index);
            if (row == null) {
                continue;
            }
            Map<String, String> values = new HashMap<>();
            for (int column = 0; column < headers.size(); column++) {
                values.put(headers.get(column), clean(formatter.formatCellValue(row.getCell(column), evaluator)));
            }
            if (values.values().stream().allMatch(Objects::isNull)) {
                continue;
            }
            rows.add(new ExcelRow(index + 1, values, row, headers, evaluator, label, errors));
        }
        return rows;
    }

    static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
