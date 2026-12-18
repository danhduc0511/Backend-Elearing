package vn.elearning.backend_elearing.exercises.excel;

import org.apache.poi.ss.usermodel.Workbook;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportError;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static vn.elearning.backend_elearing.exercises.excel.QuestionExcelFormat.*;

// File tự luận: mỗi dòng một câu, rubric bắt buộc
final class EssaySheetReader {

    private final QuestionExcelReader reader;

    EssaySheetReader(QuestionExcelReader reader) {
        this.reader = reader;
    }

    List<ImportedQuestion> read(Workbook workbook, List<QuestionImportError> errors) {
        List<ExcelRow> rows = reader.requireSheet(workbook, DATA_SHEET, ESSAY_HEADERS, null, errors).rows();
        QuestionExcelReader.checkQuestionCount(rows.size());
        List<ImportedQuestion> questions = new ArrayList<>();
        for (ExcelRow row : rows) {
            String content = row.text(CONTENT, 5000, true);
            String rubric = row.text(RUBRIC, 5000, true);
            BigDecimal score = row.score();
            Difficulty difficulty = row.difficulty();
            String tag = row.tag();
            if (row.hasErrors()) {
                continue;
            }
            QuestionRequest request = new QuestionRequest(content, QuestionType.ESSAY, score, null, rubric, null);
            if (reader.passesRules(row, request, CONTENT)) {
                questions.add(new ImportedQuestion(row.number(), request, difficulty, tag));
            }
        }
        return questions;
    }
}
