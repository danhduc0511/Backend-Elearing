package vn.elearning.backend_elearing.exercises.excel;

import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportError;
import vn.elearning.backend_elearing.exercises.enums.QuestionImportType;
import vn.elearning.backend_elearing.exercises.service.QuestionRules;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static vn.elearning.backend_elearing.exercises.excel.QuestionExcelFormat.*;

// Đọc file Excel ngân hàng câu hỏi theo loại. All-or-nothing: có dòng lỗi thì ném QUESTION_IMPORT_INVALID kèm toàn bộ lỗi
@Component
@RequiredArgsConstructor
public class QuestionExcelReader {

    private final QuestionRules questionRules;

    public List<ImportedQuestion> read(MultipartFile file, QuestionImportType type) {
        // 1. Kiểm tra file trước khi mở: có nội dung, ≤5 MB, đuôi .xlsx
        checkFile(file);

        // 2. Mở workbook, đọc theo loại; đóng workbook khi xong
        Workbook workbook = open(file);
        try (workbook) {
            List<QuestionImportError> errors = new ArrayList<>();
            List<ImportedQuestion> questions = switch (type) {
                case CHOICE -> new ChoiceSheetReader(this).read(workbook, errors);
                case ESSAY -> new EssaySheetReader(this).read(workbook, errors);
                case CODE -> new CodeSheetReader(this).read(workbook, errors);
            };

            // 3. Có lỗi ở bất kỳ dòng nào → không trả câu nào
            if (!errors.isEmpty()) {
                throw new AppException(ErrorCode.QUESTION_IMPORT_INVALID, errors);
            }
            return questions;
        } catch (IOException exception) {
            throw new AppException(ErrorCode.QUESTION_IMPORT_FILE_INVALID);
        }
    }

    // Mở sheet dữ liệu; tiêu đề sai thì dừng luôn vì các cột sẽ lệch
    ExcelSheet requireSheet(Workbook workbook, String name, List<String> headers, String label,
                            List<QuestionImportError> errors) {
        ExcelSheet sheet = ExcelSheet.open(workbook, name, headers, label, errors);
        if (sheet == null) {
            throw new AppException(ErrorCode.QUESTION_IMPORT_INVALID, errors);
        }
        return sheet;
    }

    // Sheet câu hỏi phải có 1–500 dòng dữ liệu
    static void checkQuestionCount(int count) {
        if (count == 0 || count > MAX_QUESTIONS) {
            throw new AppException(ErrorCode.QUESTION_IMPORT_FILE_INVALID);
        }
    }

    // Lưới an toàn: luật chung giống API tạo câu; vi phạm thì ghi lỗi vào cột chỉ định
    boolean passesRules(ExcelRow row, QuestionRequest request, String column) {
        String violation = questionRules.findViolation(request);
        if (violation != null) {
            row.error(column, violation);
            return false;
        }
        return true;
    }

    static String upper(String value) {
        return value == null ? null : value.toUpperCase(Locale.ROOT);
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
}
