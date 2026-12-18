package vn.elearning.backend_elearing.exercises.excel;

import org.apache.poi.ss.usermodel.Workbook;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.dto.request.CodeQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.TestCaseRequest;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportError;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static vn.elearning.backend_elearing.exercises.excel.QuestionExcelFormat.*;

// File lập trình: sheet "Câu hỏi" mỗi dòng một câu, sheet "Test" mỗi dòng một test, nối qua Mã câu.
// Chỉ kiểm tra cấu trúc, không chạy lời giải mẫu
final class CodeSheetReader {

    private static final Map<String, CodeLanguage> LANGUAGE_ALIASES = Map.of(
            "C++", CodeLanguage.CPP, "JS", CodeLanguage.JAVASCRIPT, "PY", CodeLanguage.PYTHON);

    private final QuestionExcelReader reader;

    CodeSheetReader(QuestionExcelReader reader) {
        this.reader = reader;
    }

    private record Draft(ExcelRow row, String content, List<CodeLanguage> languages, CodeLanguage solutionLanguage,
                         String solution, String starter, String sqlSetup, Integer timeLimitMs, BigDecimal score,
                         Difficulty difficulty, String tag) {
    }

    private record Test(int row, TestCaseRequest request) {
    }

    List<ImportedQuestion> read(Workbook workbook, List<QuestionImportError> errors) {
        // 1. Cả hai sheet phải đúng tiêu đề
        ExcelSheet questionSheet = ExcelSheet.open(workbook, DATA_SHEET, CODE_HEADERS, DATA_SHEET, errors);
        ExcelSheet testSheet = ExcelSheet.open(workbook, TEST_SHEET, TEST_HEADERS, TEST_SHEET, errors);
        if (questionSheet == null || testSheet == null) {
            throw new AppException(ErrorCode.QUESTION_IMPORT_INVALID, errors);
        }

        // 2. Đọc câu, Mã câu không trùng
        List<ExcelRow> questionRows = questionSheet.rows();
        QuestionExcelReader.checkQuestionCount(questionRows.size());
        Map<String, Draft> drafts = new LinkedHashMap<>();
        Map<String, Integer> idRows = new HashMap<>();
        for (ExcelRow row : questionRows) {
            String id = row.text(CODE_ID, 50, true);
            if (id != null && idRows.containsKey(id)) {
                row.error(CODE_ID, "Mã câu bị trùng với dòng " + idRows.get(id));
            } else if (id != null) {
                idRows.put(id, row.number());
            }
            Draft draft = parseQuestion(row);
            if (id != null && draft != null && !row.hasErrors()) {
                drafts.put(id, draft);
            }
        }

        // 3. Đọc test, gom theo Mã câu (giữ thứ tự dòng)
        Map<String, List<Test>> tests = new HashMap<>();
        for (ExcelRow row : testSheet.rows()) {
            String id = row.text(CODE_ID, 50, true);
            if (id != null && !idRows.containsKey(id)) {
                row.error(CODE_ID, "Mã câu '" + id + "' không có trong sheet " + DATA_SHEET);
            }
            String input = row.text(INPUT, 65536, false);
            String output = row.text(OUTPUT, 65536, true);
            Boolean sample = parseSample(row);
            if (!row.hasErrors()) {
                tests.computeIfAbsent(id, key -> new ArrayList<>())
                        .add(new Test(row.number(), new TestCaseRequest(input == null ? "" : input, output, sample)));
            }
        }

        // 4. Ghép câu với test rồi kiểm tra bằng luật chung
        List<ImportedQuestion> questions = new ArrayList<>();
        for (Map.Entry<String, Draft> entry : drafts.entrySet()) {
            Draft draft = entry.getValue();
            List<Test> own = tests.getOrDefault(entry.getKey(), List.of());
            CodeQuestionRequest code = new CodeQuestionRequest(
                    draft.languages(),
                    draft.starter() == null ? null : Map.of(starterLanguage(draft), draft.starter()),
                    draft.solutionLanguage(),
                    draft.solution(),
                    draft.sqlSetup(),
                    draft.timeLimitMs(),
                    own.stream().map(Test::request).toList());
            QuestionRequest request = new QuestionRequest(draft.content(), QuestionType.CODE, draft.score(), null, null, null, code);
            if (reader.passesRules(draft.row(), request, CODE_ID)) {
                questions.add(new ImportedQuestion(draft.row().number(), request, draft.difficulty(), draft.tag(),
                        own.stream().map(Test::row).toList()));
            }
        }
        return questions;
    }

    private Draft parseQuestion(ExcelRow row) {
        String content = row.text(CONTENT, 5000, true);
        List<CodeLanguage> languages = parseLanguages(row);
        CodeLanguage solutionLanguage = row.get(SOLUTION_LANGUAGE) == null ? null : parseLanguage(row, SOLUTION_LANGUAGE, row.get(SOLUTION_LANGUAGE));
        String solution = row.text(SOLUTION, 65536, false);
        if ((solution == null) != (row.get(SOLUTION_LANGUAGE) == null)) {
            row.error(SOLUTION, "Lời giải mẫu và Ngôn ngữ lời giải phải có cả hai hoặc trống cả hai");
        } else if (solutionLanguage != null && !languages.contains(solutionLanguage)) {
            row.error(SOLUTION_LANGUAGE, "Ngôn ngữ lời giải phải nằm trong cột Ngôn ngữ");
        }
        String starter = row.text(STARTER, 20000, false);
        String sqlSetup = row.text(SQL_SETUP, 20000, false);
        if (languages.contains(CodeLanguage.SQL) && sqlSetup == null) {
            row.error(SQL_SETUP, "Câu có SQL bắt buộc có SQL khởi tạo");
        } else if (!languages.isEmpty() && !languages.contains(CodeLanguage.SQL) && sqlSetup != null) {
            row.error(SQL_SETUP, "Chỉ câu có SQL mới có SQL khởi tạo");
        }
        Integer timeLimitMs = row.integer(TIME_LIMIT, 500, 10000);
        BigDecimal score = row.score();
        Difficulty difficulty = row.difficulty();
        String tag = row.tag();
        return row.hasErrors() ? null : new Draft(row, content, languages, solutionLanguage, solution, starter, sqlSetup,
                timeLimitMs, score, difficulty, tag);
    }

    private List<CodeLanguage> parseLanguages(ExcelRow row) {
        String value = row.get(LANGUAGES);
        if (value == null) {
            row.error(LANGUAGES, "Cần ít nhất một ngôn ngữ");
            return List.of();
        }
        List<CodeLanguage> languages = new ArrayList<>();
        for (String token : value.split("[,;\\s]+")) {
            if (token.isEmpty()) {
                continue;
            }
            CodeLanguage language = parseLanguage(row, LANGUAGES, token);
            if (language != null && languages.contains(language)) {
                row.error(LANGUAGES, "Ngôn ngữ " + token + " bị lặp");
            } else if (language != null) {
                languages.add(language);
            }
        }
        return languages;
    }

    private CodeLanguage parseLanguage(ExcelRow row, String column, String token) {
        String value = QuestionExcelReader.upper(token.strip());
        CodeLanguage alias = LANGUAGE_ALIASES.get(value);
        if (alias != null) {
            return alias;
        }
        try {
            return CodeLanguage.valueOf(value);
        } catch (IllegalArgumentException exception) {
            row.error(column, "Ngôn ngữ '" + token + "' không hợp lệ, chỉ dùng PYTHON, JAVA, CPP, C, JAVASCRIPT, SQL");
            return null;
        }
    }

    // Có / Không (cũng nhận Yes/No, True/False, 1/0); trống = Không
    private Boolean parseSample(ExcelRow row) {
        String value = QuestionExcelReader.upper(row.get(SAMPLE));
        if (value == null) {
            return false;
        }
        return switch (value) {
            case "CÓ", "CO", "YES", "Y", "TRUE", "1", "X" -> true;
            case "KHÔNG", "KHONG", "NO", "N", "FALSE", "0" -> false;
            default -> {
                row.error(SAMPLE, "Mẫu phải là Có hoặc Không");
                yield null;
            }
        };
    }

    // Code khởi đầu áp cho ngôn ngữ lời giải; không có lời giải thì cho ngôn ngữ đầu tiên
    private static CodeLanguage starterLanguage(Draft draft) {
        return draft.solutionLanguage() != null ? draft.solutionLanguage() : draft.languages().getFirst();
    }
}
