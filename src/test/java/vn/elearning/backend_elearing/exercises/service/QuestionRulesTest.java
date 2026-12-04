package vn.elearning.backend_elearing.exercises.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.dto.request.OptionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QuestionRulesTest {

    private final QuestionRules rules = new QuestionRules();

    @Test
    void acceptsValidQuestions() {
        assertNull(rules.findViolation(choice(QuestionType.SINGLE_CHOICE, true, false)));
        assertNull(rules.findViolation(choice(QuestionType.MULTIPLE_CHOICE, true, false, true)));
        assertNull(rules.findViolation(choice(QuestionType.MULTIPLE_CHOICE, true, true)));
        assertNull(rules.findViolation(essay("Đủ ý", null)));
        assertDoesNotThrow(() -> rules.validate(essay("Đủ ý", List.of())));
    }

    @Test
    void choiceQuestionNeedsAtLeastTwoOptions() {
        assertEquals("Câu trắc nghiệm cần ít nhất 2 lựa chọn", rules.findViolation(choice(QuestionType.SINGLE_CHOICE, true)));
        assertEquals("Câu trắc nghiệm cần ít nhất 2 lựa chọn", rules.findViolation(
                new QuestionRequest("x", QuestionType.MULTIPLE_CHOICE, BigDecimal.ONE, null, null, null)));
    }

    @Test
    void singleChoiceNeedsExactlyOneCorrectOption() {
        assertEquals("Câu chọn một phải có đúng 1 đáp án", rules.findViolation(choice(QuestionType.SINGLE_CHOICE, true, true)));
        assertEquals("Câu chọn một phải có đúng 1 đáp án", rules.findViolation(choice(QuestionType.SINGLE_CHOICE, false, false)));
    }

    @Test
    void multipleChoiceNeedsAtLeastOneCorrectOption() {
        assertEquals("Câu chọn nhiều phải có ít nhất 1 đáp án",
                rules.findViolation(choice(QuestionType.MULTIPLE_CHOICE, false, false)));
    }

    @Test
    void essayNeedsRubricAndNoOptions() {
        assertEquals("Câu tự luận bắt buộc có rubric", rules.findViolation(essay(null, null)));
        assertEquals("Câu tự luận bắt buộc có rubric", rules.findViolation(essay("   ", null)));
        assertEquals("Câu tự luận không có lựa chọn",
                rules.findViolation(essay("Đủ ý", List.of(new OptionRequest("A", true)))));
    }

    @Test
    void validateThrowsInvalidQuestion() {
        AppException exception = assertThrows(AppException.class,
                () -> rules.validate(choice(QuestionType.SINGLE_CHOICE, true, true)));

        assertEquals(ErrorCode.EXERCISE_INVALID_QUESTION, exception.getErrorCode());
    }

    @ParameterizedTest
    @CsvSource({
            "SINGLE_CHOICE, MULTIPLE_CHOICE, true",
            "MULTIPLE_CHOICE, MULTIPLE_CHOICE, true",
            "ESSAY, ESSAY, true",
            "ESSAY, MULTIPLE_CHOICE, false",
            "SINGLE_CHOICE, ESSAY, false",
            "MULTIPLE_CHOICE, ESSAY, false"
    })
    void matchesQuestionTypeWithExerciseType(QuestionType questionType, ExerciseType exerciseType, boolean expected) {
        assertEquals(expected, rules.matchesExerciseType(questionType, exerciseType));
    }

    private QuestionRequest choice(QuestionType type, boolean... correct) {
        List<OptionRequest> options = new java.util.ArrayList<>();
        for (int i = 0; i < correct.length; i++) {
            options.add(new OptionRequest("Lựa chọn " + i, correct[i]));
        }
        return new QuestionRequest("Câu hỏi", type, BigDecimal.ONE, null, null, options);
    }

    private QuestionRequest essay(String rubric, List<OptionRequest> options) {
        return new QuestionRequest("Giải thích", QuestionType.ESSAY, BigDecimal.ONE, null, rubric, options);
    }
}
