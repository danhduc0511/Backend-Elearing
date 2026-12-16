package vn.elearning.backend_elearing.exercises.service;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.coderunner.config.CodeRunnerProperties;
import vn.elearning.backend_elearing.exercises.dto.request.CodeQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.OptionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.TestCaseRequest;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// Luật câu CODE (spec mục 6)
class QuestionRulesCodeTest {

    private final QuestionRules rules = new QuestionRules();

    private static final List<TestCaseRequest> TESTS = List.of(
            new TestCaseRequest("1", "1", true), new TestCaseRequest("2", "2", false));

    private static CodeQuestionRequest code(List<CodeLanguage> languages, Map<CodeLanguage, String> starter,
                                            CodeLanguage solutionLanguage, String solution, String sqlSetup,
                                            List<TestCaseRequest> tests) {
        return new CodeQuestionRequest(languages, starter, solutionLanguage, solution, sqlSetup, null, tests);
    }

    private static CodeQuestionRequest python() {
        return code(List.of(CodeLanguage.PYTHON), Map.of(CodeLanguage.PYTHON, "n = input()"),
                CodeLanguage.PYTHON, "print(input())", null, TESTS);
    }

    private static QuestionRequest question(QuestionType type, CodeQuestionRequest code) {
        return new QuestionRequest("Đề", type, BigDecimal.TEN, null, null, null, code);
    }

    @Test
    void acceptsValidCodeQuestion() {
        assertThat(rules.findViolation(question(QuestionType.CODE, python()))).isNull();
        CodeQuestionRequest sql = code(List.of(CodeLanguage.SQL), null, null, null, "CREATE TABLE t(a);", TESTS);
        assertThat(rules.findViolation(question(QuestionType.CODE, sql))).isNull();
    }

    @Test
    void codePartOnlyForCodeQuestion() {
        assertThat(rules.findViolation(question(QuestionType.CODE, null))).isEqualTo("Câu lập trình cần phần code");
        assertThat(rules.findViolation(new QuestionRequest("Đề", QuestionType.ESSAY, BigDecimal.ONE, null, "rubric",
                null, python()))).isEqualTo("Chỉ câu lập trình mới có phần code");
        assertThat(rules.findViolation(new QuestionRequest("Đề", QuestionType.CODE, BigDecimal.ONE, null, null,
                List.of(new OptionRequest("A", true)), python()))).isEqualTo("Câu lập trình không có lựa chọn");
    }

    @Test
    void languagesMustBeUniqueAndEnabled() {
        assertThat(rules.findCodeViolation(code(List.of(CodeLanguage.C, CodeLanguage.C), null, null, null, null, TESTS)))
                .isEqualTo("Ngôn ngữ bị trùng");
        CodeRunnerProperties onlyPython = new CodeRunnerProperties(null, Duration.ofSeconds(1), 1, 1, Map.of(
                CodeLanguage.PYTHON, new CodeRunnerProperties.LanguageConfig("python", "3.12.0", "main.py", "Python")));
        assertThat(new QuestionRules(onlyPython).findCodeViolation(
                code(List.of(CodeLanguage.JAVA), null, null, null, null, TESTS)))
                .isEqualTo("Có ngôn ngữ chưa được hỗ trợ");
    }

    @Test
    void starterCodeAndSolutionMustMatchLanguages() {
        assertThat(rules.findCodeViolation(code(List.of(CodeLanguage.PYTHON), Map.of(CodeLanguage.JAVA, "x"),
                null, null, null, TESTS))).isEqualTo("Code khởi đầu chỉ cho các ngôn ngữ đã chọn");
        assertThat(rules.findCodeViolation(code(List.of(CodeLanguage.PYTHON), null, CodeLanguage.PYTHON, " ",
                null, TESTS))).isEqualTo("Lời giải mẫu cần cả ngôn ngữ và code");
        assertThat(rules.findCodeViolation(code(List.of(CodeLanguage.PYTHON), null, CodeLanguage.CPP, "int main(){}",
                null, TESTS))).isEqualTo("Ngôn ngữ của lời giải mẫu phải nằm trong các ngôn ngữ đã chọn");
    }

    @Test
    void sqlSetupOnlyWithSql() {
        assertThat(rules.findCodeViolation(code(List.of(CodeLanguage.SQL), null, null, null, "  ", TESTS)))
                .isEqualTo("Câu SQL bắt buộc có SQL khởi tạo dữ liệu");
        assertThat(rules.findCodeViolation(code(List.of(CodeLanguage.PYTHON), null, null, null, "CREATE TABLE t(a);", TESTS)))
                .isEqualTo("Chỉ câu có SQL mới có SQL khởi tạo");
    }

    @Test
    void needsSampleAndHiddenTests() {
        List<CodeLanguage> py = List.of(CodeLanguage.PYTHON);
        assertThat(rules.findCodeViolation(code(py, null, null, null, null, List.of(new TestCaseRequest("1", "1", false)))))
                .isEqualTo("Cần ít nhất một test mẫu");
        assertThat(rules.findCodeViolation(code(py, null, null, null, null, List.of(new TestCaseRequest("1", "1", true)))))
                .isEqualTo("Cần ít nhất một test ẩn");
        assertThat(rules.findCodeViolation(code(py, null, null, null, null, List.of())))
                .isEqualTo("Câu lập trình cần từ 1 đến 20 test");
    }

    @Test
    void codingExerciseTakesOnlyCodeQuestions() {
        assertThat(rules.matchesExerciseType(QuestionType.CODE, ExerciseType.CODING)).isTrue();
        assertThat(rules.matchesExerciseType(QuestionType.ESSAY, ExerciseType.CODING)).isFalse();
        assertThat(rules.matchesExerciseType(QuestionType.CODE, ExerciseType.MULTIPLE_CHOICE)).isFalse();
        assertThat(rules.matchesExerciseType(QuestionType.CODE, ExerciseType.ESSAY)).isFalse();
        assertThat(rules.matchesExerciseType(QuestionType.SINGLE_CHOICE, ExerciseType.MULTIPLE_CHOICE)).isTrue();
    }
}
