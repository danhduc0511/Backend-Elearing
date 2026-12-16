package vn.elearning.backend_elearing.exercises.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.coderunner.config.CodeRunnerProperties;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.dto.request.CodeQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.OptionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.TestCaseRequest;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

// Luật hợp lệ của một câu hỏi, dùng chung cho tạo đề, ngân hàng và import Excel (chuyển đổi nằm ở QuestionMapper)
@Component
public class QuestionRules {

    // Ngôn ngữ đang bật ở code-runner.languages
    private final Predicate<CodeLanguage> languageEnabled;

    @Autowired
    public QuestionRules(CodeRunnerProperties codeRunnerProperties) {
        this.languageEnabled = codeRunnerProperties::isEnabled;
    }

    // Dùng trong test: coi mọi ngôn ngữ đều bật
    public QuestionRules() {
        this.languageEnabled = language -> true;
    }

    // Lý do câu không hợp lệ, null nếu hợp lệ. Import dùng chuỗi này để báo lỗi theo dòng.
    public String findViolation(QuestionRequest question) {
        List<OptionRequest> options = question.options() == null ? List.of() : question.options();

        if (question.questionType() == QuestionType.CODE) {
            return findCodeViolation(question, options);
        }
        if (question.code() != null) {
            return "Chỉ câu lập trình mới có phần code";
        }

        if (question.questionType() == QuestionType.ESSAY) {
            if (!options.isEmpty()) {
                return "Câu tự luận không có lựa chọn";
            }
            if (question.rubric() == null || question.rubric().isBlank()) {
                return "Câu tự luận bắt buộc có rubric";
            }
            return null;
        }

        if (options.size() < 2) {
            return "Câu trắc nghiệm cần ít nhất 2 lựa chọn";
        }
        long correctCount = options.stream().filter(OptionRequest::isCorrect).count();
        if (question.questionType() == QuestionType.SINGLE_CHOICE && correctCount != 1) {
            return "Câu chọn một phải có đúng 1 đáp án";
        }
        if (question.questionType() == QuestionType.MULTIPLE_CHOICE && correctCount < 1) {
            return "Câu chọn nhiều phải có ít nhất 1 đáp án";
        }
        return null;
    }

    // Ném EXERCISE_INVALID_QUESTION nếu câu không hợp lệ
    public void validate(QuestionRequest question) {
        if (findViolation(question) != null) {
            throw new AppException(ErrorCode.EXERCISE_INVALID_QUESTION);
        }
    }

    // Phần code của câu CODE (dùng riêng cho API 120 kiểm tra lời giải mẫu); null nếu hợp lệ
    public String findCodeViolation(CodeQuestionRequest code) {
        if (code == null) {
            return "Câu lập trình cần phần code";
        }
        List<CodeLanguage> languages = code.languages() == null ? List.of() : code.languages();
        if (languages.isEmpty()) {
            return "Cần chọn ít nhất một ngôn ngữ";
        }
        if (new HashSet<>(languages).size() != languages.size()) {
            return "Ngôn ngữ bị trùng";
        }
        if (!languages.stream().allMatch(languageEnabled)) {
            return "Có ngôn ngữ chưa được hỗ trợ";
        }

        Map<CodeLanguage, String> starterCode = code.starterCode() == null ? Map.of() : code.starterCode();
        if (!languages.containsAll(starterCode.keySet())) {
            return "Code khởi đầu chỉ cho các ngôn ngữ đã chọn";
        }

        boolean hasSql = languages.contains(CodeLanguage.SQL);
        boolean hasSetup = code.sqlSetup() != null && !code.sqlSetup().isBlank();
        if (hasSql && !hasSetup) {
            return "Câu SQL bắt buộc có SQL khởi tạo dữ liệu";
        }
        if (!hasSql && code.sqlSetup() != null) {
            return "Chỉ câu có SQL mới có SQL khởi tạo";
        }

        boolean hasSolution = code.solutionCode() != null && !code.solutionCode().isBlank();
        if (hasSolution != (code.solutionLanguage() != null)) {
            return "Lời giải mẫu cần cả ngôn ngữ và code";
        }
        if (code.solutionLanguage() != null && !languages.contains(code.solutionLanguage())) {
            return "Ngôn ngữ của lời giải mẫu phải nằm trong các ngôn ngữ đã chọn";
        }

        List<TestCaseRequest> testCases = code.testCases() == null ? List.of() : code.testCases();
        if (testCases.isEmpty() || testCases.size() > 20) {
            return "Câu lập trình cần từ 1 đến 20 test";
        }
        if (testCases.stream().noneMatch(TestCaseRequest::sample)) {
            return "Cần ít nhất một test mẫu";
        }
        if (testCases.stream().allMatch(TestCaseRequest::sample)) {
            return "Cần ít nhất một test ẩn";
        }
        return null;
    }

    // Đề trắc nghiệm ↔ chọn một/chọn nhiều; đề tự luận ↔ tự luận; đề lập trình ↔ câu CODE
    public boolean matchesExerciseType(QuestionType questionType, ExerciseType exerciseType) {
        return switch (exerciseType) {
            case MULTIPLE_CHOICE -> questionType == QuestionType.SINGLE_CHOICE
                    || questionType == QuestionType.MULTIPLE_CHOICE;
            case ESSAY -> questionType == QuestionType.ESSAY;
            case CODING -> questionType == QuestionType.CODE;
        };
    }

    private String findCodeViolation(QuestionRequest question, List<OptionRequest> options) {
        if (!options.isEmpty()) {
            return "Câu lập trình không có lựa chọn";
        }
        if (question.rubric() != null && !question.rubric().isBlank()) {
            return "Câu lập trình không có hướng dẫn chấm";
        }
        return findCodeViolation(question.code());
    }
}
