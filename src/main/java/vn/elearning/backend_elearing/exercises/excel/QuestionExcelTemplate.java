package vn.elearning.backend_elearing.exercises.excel;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataValidation;
import org.apache.poi.ss.usermodel.DataValidationHelper;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.exercises.enums.QuestionImportType;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

import static vn.elearning.backend_elearing.exercises.excel.QuestionExcelFormat.*;

// Sinh file mẫu .xlsx theo loại: sheet để điền (có danh sách chọn), sheet ví dụ và sheet hướng dẫn
@Component
public class QuestionExcelTemplate {

    private static final List<String> COMMON_GUIDE = List.of(
            "Điểm: số lớn hơn 0, tối đa 2 chữ số thập phân. Để trống = 1.",
            "Độ khó: EASY, MEDIUM, HARD. Để trống = MEDIUM.",
            "Chủ đề: tùy chọn, tối đa 100 ký tự.",
            "Giới hạn: file .xlsx, tối đa 5 MB và 500 câu. Dòng trống được bỏ qua.",
            "Chỉ cần một dòng lỗi là không câu nào được lưu; hệ thống trả danh sách lỗi theo dòng và cột.");

    // ---------------------------------------------------------------- Trắc nghiệm

    private static final List<List<Object>> CHOICE_EXAMPLES = List.of(
            List.of("SINGLE", "2 + 2 = ?", "3", "4", "5", "", "", "", "B", 1, "EASY", "Toán", "2 + 2 = 4"),
            List.of("MULTIPLE", "Số nào là số nguyên tố?", "2", "4", "5", "9", "", "", "A,C", 2, "MEDIUM", "Toán", ""));
    private static final List<String> CHOICE_GUIDE = List.of(
            "Điền câu hỏi vào sheet \"Câu hỏi\", mỗi dòng một câu, bắt đầu từ dòng 2. Không sửa dòng tiêu đề.",
            "Loại: SINGLE (một đáp án đúng) hoặc MULTIPLE (nhiều đáp án đúng).",
            "A–F: các lựa chọn, điền liên tục từ cột A, ít nhất 2 lựa chọn.",
            "Đáp án đúng: chữ cái của lựa chọn đúng, ví dụ B hoặc A,C. SINGLE đúng 1 đáp án.",
            "Giải thích: tùy chọn, hiện cho học viên sau khi làm bài.");

    // ---------------------------------------------------------------- Tự luận

    private static final List<List<Object>> ESSAY_EXAMPLES = List.of(
            List.of("Trình bày tính đa hình trong OOP", "Nêu định nghĩa (2đ), ví dụ code (2đ), lợi ích (1đ)", 5, "HARD", "OOP"));
    private static final List<String> ESSAY_GUIDE = List.of(
            "Điền câu hỏi vào sheet \"Câu hỏi\", mỗi dòng một câu, bắt đầu từ dòng 2. Không sửa dòng tiêu đề.",
            "Rubric: hướng dẫn chấm, bắt buộc. Nên ghi rõ từng ý và điểm của ý.");

    // ---------------------------------------------------------------- Lập trình

    private static final List<List<Object>> CODE_EXAMPLES = List.of(
            List.of("TONG", "Đọc hai số nguyên a và b trên một dòng, in ra a + b.", "PYTHON, JAVA", "PYTHON",
                    "a, b = map(int, input().split())\nprint(a + b)", "a, b = map(int, input().split())\n# Viết code ở đây\n",
                    "", 2000, 2, "EASY", "Nhập môn"),
            List.of("DEM", "Đọc n, in ra số chữ số của n (n ≥ 0).", "PYTHON", "", "", "", "", "", 3, "MEDIUM", "Vòng lặp"));
    private static final List<List<Object>> TEST_EXAMPLES = List.of(
            List.of("TONG", "1 2", "3", "Có"),
            List.of("TONG", "-5 5", "0", "Không"),
            List.of("TONG", "1000000 2000000", "3000000", "Không"),
            List.of("DEM", "123", "3", "Có"),
            List.of("DEM", "0", "1", "Không"));
    private static final List<String> CODE_GUIDE = List.of(
            "Sheet \"Câu hỏi\": mỗi dòng một câu. Sheet \"Test\": mỗi dòng một test. Hai sheet nối với nhau qua cột Mã câu.",
            "Mã câu: tự đặt, không trùng trong file (ví dụ TONG, BAI1). Chỉ dùng để nối với sheet Test, không được lưu.",
            "Ngôn ngữ: các ngôn ngữ học viên được dùng, cách nhau dấu phẩy: PYTHON, JAVA, CPP, C, JAVASCRIPT, SQL.",
            "Ngôn ngữ lời giải và Lời giải mẫu: có cả hai hoặc trống cả hai. Lời giải được lưu, không chạy thử khi import; "
                    + "chạy thử sau trên form sửa câu.",
            "Code khởi đầu: tùy chọn, áp cho ngôn ngữ lời giải (không có lời giải thì cho ngôn ngữ đầu tiên).",
            "SQL khởi tạo: bắt buộc khi có SQL trong Ngôn ngữ (tạo bảng và dữ liệu).",
            "Thời gian (ms): giới hạn mỗi lần chạy, từ 500 đến 10000. Để trống = 2000.",
            "Sheet Test: Input có thể trống; xuống dòng trong ô (Alt+Enter) = nhiều dòng input. Output mong đợi bắt buộc.",
            "Mẫu: Có = test mẫu học viên thấy, Không = test ẩn. Mỗi câu 1–20 test, cần ít nhất 1 test mẫu và 1 test ẩn.");

    public byte[] build(QuestionImportType type) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Styles styles = new Styles(workbook);
            switch (type) {
                case CHOICE -> {
                    dataSheet(workbook, styles, DATA_SHEET, CHOICE_HEADERS, Map.of(TYPE, TYPE_VALUES, DIFFICULTY, DIFFICULTY_VALUES));
                    exampleSheet(workbook, styles, "Ví dụ", CHOICE_HEADERS, CHOICE_EXAMPLES);
                    guideSheet(workbook, CHOICE_GUIDE);
                }
                case ESSAY -> {
                    dataSheet(workbook, styles, DATA_SHEET, ESSAY_HEADERS, Map.of(DIFFICULTY, DIFFICULTY_VALUES));
                    exampleSheet(workbook, styles, "Ví dụ", ESSAY_HEADERS, ESSAY_EXAMPLES);
                    guideSheet(workbook, ESSAY_GUIDE);
                }
                case CODE -> {
                    dataSheet(workbook, styles, DATA_SHEET, CODE_HEADERS, Map.of(DIFFICULTY, DIFFICULTY_VALUES));
                    dataSheet(workbook, styles, TEST_SHEET, TEST_HEADERS, Map.of(SAMPLE, SAMPLE_VALUES));
                    exampleSheet(workbook, styles, "Ví dụ - Câu hỏi", CODE_HEADERS, CODE_EXAMPLES);
                    exampleSheet(workbook, styles, "Ví dụ - Test", TEST_HEADERS, TEST_EXAMPLES);
                    guideSheet(workbook, CODE_GUIDE);
                }
            }
            workbook.write(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private record Styles(CellStyle header, CellStyle wrap) {
        Styles(Workbook workbook) {
            this(headerStyle(workbook), wrapStyle(workbook));
        }

        private static CellStyle headerStyle(Workbook workbook) {
            Font font = workbook.createFont();
            font.setBold(true);
            CellStyle style = workbook.createCellStyle();
            style.setFont(font);
            style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            return style;
        }

        private static CellStyle wrapStyle(Workbook workbook) {
            CellStyle style = workbook.createCellStyle();
            style.setWrapText(true);
            style.setVerticalAlignment(VerticalAlignment.TOP);
            return style;
        }
    }

    // Sheet để điền: tiêu đề, cố định dòng tiêu đề, danh sách chọn theo cột
    private void dataSheet(Workbook workbook, Styles styles, String name, List<String> headers,
                           Map<String, List<String>> dropdowns) {
        Sheet sheet = workbook.createSheet(name);
        writeHeader(sheet, styles, headers);
        sheet.createFreezePane(0, 1);
        dropdowns.forEach((column, values) -> addDropdown(sheet, headers.indexOf(column), values));
    }

    // Sheet ví dụ cùng cấu trúc; không được đọc khi import vì reader đọc sheet theo tên
    private void exampleSheet(Workbook workbook, Styles styles, String name, List<String> headers, List<List<Object>> examples) {
        Sheet sheet = workbook.createSheet(name);
        writeHeader(sheet, styles, headers);
        for (int i = 0; i < examples.size(); i++) {
            Row row = sheet.createRow(i + 1);
            List<Object> values = examples.get(i);
            for (int column = 0; column < values.size(); column++) {
                Object value = values.get(column);
                if (value instanceof Number number) {
                    row.createCell(column).setCellValue(number.doubleValue());
                } else if (!value.toString().isEmpty()) {
                    row.createCell(column).setCellValue(value.toString());
                    if (value.toString().contains("\n")) {
                        row.getCell(column).setCellStyle(styles.wrap());
                    }
                }
            }
        }
    }

    private void guideSheet(Workbook workbook, List<String> lines) {
        Sheet guide = workbook.createSheet("Hướng dẫn");
        guide.setColumnWidth(0, 120 * 256);
        int index = 0;
        for (String line : lines) {
            guide.createRow(index++).createCell(0).setCellValue(line);
        }
        for (String line : COMMON_GUIDE) {
            guide.createRow(index++).createCell(0).setCellValue(line);
        }
    }

    private void writeHeader(Sheet sheet, Styles styles, List<String> headers) {
        Row header = sheet.createRow(0);
        for (int column = 0; column < headers.size(); column++) {
            String name = headers.get(column);
            header.createCell(column).setCellValue(name);
            header.getCell(column).setCellStyle(styles.header());
            sheet.setColumnWidth(column, width(name) * 256);
        }
    }

    private static int width(String header) {
        return switch (header) {
            case CONTENT, RUBRIC, SOLUTION, STARTER, SQL_SETUP, EXPLANATION, INPUT, OUTPUT -> 40;
            case "A", "B", "C", "D", "E", "F", LANGUAGES, TAG -> 18;
            default -> 14;
        };
    }

    // Danh sách chọn cho một cột, đủ dòng cho cả sheet Test (mỗi câu tối đa 20 test)
    private void addDropdown(Sheet sheet, int column, List<String> values) {
        DataValidationHelper helper = sheet.getDataValidationHelper();
        DataValidation validation = helper.createValidation(
                helper.createExplicitListConstraint(values.toArray(String[]::new)),
                new CellRangeAddressList(1, MAX_QUESTIONS * 20, column, column));
        validation.setShowErrorBox(true);
        sheet.addValidationData(validation);
    }
}
