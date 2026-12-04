package vn.elearning.backend_elearing.exercises.excel;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataValidation;
import org.apache.poi.ss.usermodel.DataValidationHelper;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import static vn.elearning.backend_elearing.exercises.excel.QuestionExcelFormat.*;

// Sinh file mẫu .xlsx: sheet "Câu hỏi" để điền (có danh sách chọn), sheet "Ví dụ" và "Hướng dẫn"
@Component
public class QuestionExcelTemplate {

    private static final int[] COLUMN_WIDTHS = {12, 50, 20, 20, 20, 20, 20, 20, 14, 8, 10, 16, 40, 40};

    private static final List<List<Object>> EXAMPLES = List.of(
            List.of("SINGLE", "2 + 2 = ?", "3", "4", "5", "", "", "", "B", 1, "EASY", "Toán", "2 + 2 = 4", ""),
            List.of("MULTIPLE", "Số nào là số nguyên tố?", "2", "4", "5", "9", "", "", "A,C", 2, "MEDIUM", "Toán", "", ""),
            List.of("ESSAY", "Trình bày tính đa hình trong OOP", "", "", "", "", "", "", "", 5, "HARD", "OOP", "",
                    "Nêu định nghĩa (2đ), ví dụ code (2đ), lợi ích (1đ)"));

    private static final List<String> GUIDE = List.of(
            "Điền câu hỏi vào sheet \"Câu hỏi\", mỗi dòng một câu, bắt đầu từ dòng 2. Không sửa dòng tiêu đề.",
            "Loại: SINGLE (chọn một), MULTIPLE (chọn nhiều), ESSAY (tự luận).",
            "A–F: các lựa chọn, điền liên tục từ cột A. Trắc nghiệm cần ít nhất 2 lựa chọn. Tự luận để trống.",
            "Đáp án đúng: chữ cái của lựa chọn đúng, ví dụ B hoặc A,C. SINGLE đúng 1 đáp án. Tự luận để trống.",
            "Điểm: số lớn hơn 0, tối đa 2 chữ số thập phân. Để trống = 1.",
            "Độ khó: EASY, MEDIUM, HARD. Để trống = MEDIUM.",
            "Chủ đề: tùy chọn, tối đa 100 ký tự.",
            "Giải thích: tùy chọn, chỉ dùng cho câu trắc nghiệm.",
            "Rubric: hướng dẫn chấm, bắt buộc với câu tự luận.",
            "Giới hạn: file .xlsx, tối đa 5 MB và 500 câu. Dòng trống được bỏ qua.",
            "Chỉ cần một dòng lỗi là không câu nào được lưu; hệ thống trả danh sách lỗi theo dòng và cột.");

    public byte[] build() {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            CellStyle headerStyle = headerStyle(workbook);

            // 1. Sheet điền dữ liệu: tiêu đề, cố định dòng tiêu đề, danh sách chọn cho Loại và Độ khó
            Sheet data = workbook.createSheet(DATA_SHEET);
            writeHeader(data, headerStyle);
            data.createFreezePane(0, 1);
            addDropdown(data, COL_TYPE, TYPE_VALUES);
            addDropdown(data, COL_DIFFICULTY, DIFFICULTY_VALUES);

            // 2. Sheet ví dụ cùng cấu trúc (không được import vì chỉ đọc sheet đầu tiên)
            Sheet example = workbook.createSheet("Ví dụ");
            writeHeader(example, headerStyle);
            for (int i = 0; i < EXAMPLES.size(); i++) {
                Row row = example.createRow(i + 1);
                List<Object> values = EXAMPLES.get(i);
                for (int column = 0; column < values.size(); column++) {
                    Object value = values.get(column);
                    if (value instanceof Number number) {
                        row.createCell(column).setCellValue(number.doubleValue());
                    } else if (!value.toString().isEmpty()) {
                        row.createCell(column).setCellValue(value.toString());
                    }
                }
            }

            // 3. Sheet hướng dẫn
            Sheet guide = workbook.createSheet("Hướng dẫn");
            guide.setColumnWidth(0, 110 * 256);
            for (int i = 0; i < GUIDE.size(); i++) {
                guide.createRow(i).createCell(0).setCellValue(GUIDE.get(i));
            }

            workbook.write(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private CellStyle headerStyle(Workbook workbook) {
        Font font = workbook.createFont();
        font.setBold(true);
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private void writeHeader(Sheet sheet, CellStyle style) {
        Row header = sheet.createRow(0);
        for (int column = 0; column < HEADERS.size(); column++) {
            header.createCell(column).setCellValue(HEADERS.get(column));
            header.getCell(column).setCellStyle(style);
            sheet.setColumnWidth(column, COLUMN_WIDTHS[column] * 256);
        }
    }

    // Danh sách chọn cho một cột, từ dòng 2 đến dòng MAX_QUESTIONS + 1
    private void addDropdown(Sheet sheet, int column, List<String> values) {
        DataValidationHelper helper = sheet.getDataValidationHelper();
        DataValidation validation = helper.createValidation(
                helper.createExplicitListConstraint(values.toArray(String[]::new)),
                new CellRangeAddressList(1, MAX_QUESTIONS, column, column));
        validation.setShowErrorBox(true);
        sheet.addValidationData(validation);
    }
}
