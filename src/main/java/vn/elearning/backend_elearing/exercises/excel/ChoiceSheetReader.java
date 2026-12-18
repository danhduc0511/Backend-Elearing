package vn.elearning.backend_elearing.exercises.excel;

import org.apache.poi.ss.usermodel.Workbook;
import vn.elearning.backend_elearing.exercises.dto.request.OptionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportError;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static vn.elearning.backend_elearing.exercises.excel.QuestionExcelFormat.*;

// File trắc nghiệm: mỗi dòng một câu SINGLE hoặc MULTIPLE
final class ChoiceSheetReader {

    private final QuestionExcelReader reader;

    ChoiceSheetReader(QuestionExcelReader reader) {
        this.reader = reader;
    }

    List<ImportedQuestion> read(Workbook workbook, List<QuestionImportError> errors) {
        List<ExcelRow> rows = reader.requireSheet(workbook, DATA_SHEET, CHOICE_HEADERS, null, errors).rows();
        QuestionExcelReader.checkQuestionCount(rows.size());
        List<ImportedQuestion> questions = new ArrayList<>();
        for (ExcelRow row : rows) {
            ImportedQuestion question = parse(row);
            if (question != null) {
                questions.add(question);
            }
        }
        return questions;
    }

    private ImportedQuestion parse(ExcelRow row) {
        QuestionType type = parseType(row);
        String content = row.text(CONTENT, 5000, true);
        List<String> options = parseOptions(row);
        Set<Integer> correct = parseAnswer(row, options.size());
        if (type != null) {
            if (options.size() < 2) {
                row.error("A", "Câu trắc nghiệm cần ít nhất 2 lựa chọn");
            }
            if (row.get(ANSWER) == null) {
                row.error(ANSWER, "Chưa nhập đáp án đúng");
            } else if (type == QuestionType.SINGLE_CHOICE && correct.size() > 1) {
                row.error(ANSWER, "Câu SINGLE chỉ có đúng 1 đáp án");
            }
        }
        BigDecimal score = row.score();
        Difficulty difficulty = row.difficulty();
        String tag = row.tag();
        String explanation = row.text(EXPLANATION, 2000, false);
        if (row.hasErrors()) {
            return null;
        }

        List<OptionRequest> optionRequests = new ArrayList<>();
        for (int i = 0; i < options.size(); i++) {
            optionRequests.add(new OptionRequest(options.get(i), correct.contains(i)));
        }
        QuestionRequest request = new QuestionRequest(content, type, score, explanation, null, optionRequests);
        return reader.passesRules(row, request, TYPE) ? new ImportedQuestion(row.number(), request, difficulty, tag) : null;
    }

    private QuestionType parseType(ExcelRow row) {
        String value = QuestionExcelReader.upper(row.get(TYPE));
        if (value == null) {
            row.error(TYPE, "Loại không được để trống");
            return null;
        }
        return switch (value) {
            case "SINGLE", "SINGLE_CHOICE" -> QuestionType.SINGLE_CHOICE;
            case "MULTIPLE", "MULTIPLE_CHOICE" -> QuestionType.MULTIPLE_CHOICE;
            default -> {
                row.error(TYPE, "Loại phải là SINGLE hoặc MULTIPLE; tự luận và lập trình dùng file mẫu riêng");
                yield null;
            }
        };
    }

    // Lựa chọn A–F phải điền liên tục từ A, không bỏ trống ở giữa
    private List<String> parseOptions(ExcelRow row) {
        int last = -1;
        for (int i = 0; i < MAX_OPTIONS; i++) {
            if (row.get(OPTIONS.get(i)) != null) {
                last = i;
            }
        }
        List<String> options = new ArrayList<>();
        for (int i = 0; i <= last; i++) {
            String column = OPTIONS.get(i);
            if (row.get(column) == null) {
                row.error(column, "Lựa chọn phải điền liên tục từ cột A, không bỏ trống ở giữa");
                return List.of();
            }
            options.add(row.text(column, 1000, true));
        }
        return options;
    }

    // "A" hoặc "A,C" (cho phép dấu phẩy, chấm phẩy, khoảng trắng) → vị trí lựa chọn đúng (0 = A)
    private Set<Integer> parseAnswer(ExcelRow row, int optionCount) {
        Set<Integer> correct = new LinkedHashSet<>();
        String value = QuestionExcelReader.upper(row.get(ANSWER));
        if (value == null) {
            return correct;
        }
        for (String token : value.split("[,;\\s]+")) {
            if (token.isEmpty()) {
                continue;
            }
            if (!token.matches("[A-F]")) {
                row.error(ANSWER, "Đáp án '" + token + "' không hợp lệ, chỉ dùng chữ A–F");
                continue;
            }
            int index = token.charAt(0) - 'A';
            if (index >= optionCount) {
                row.error(ANSWER, "Đáp án " + token + " trỏ vào lựa chọn đang trống");
            } else if (!correct.add(index)) {
                row.error(ANSWER, "Đáp án " + token + " bị lặp");
            }
        }
        return correct;
    }
}
