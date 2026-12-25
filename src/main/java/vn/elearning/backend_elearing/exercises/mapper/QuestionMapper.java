package vn.elearning.backend_elearing.exercises.mapper;

import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.exercises.dto.request.CodeQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.OptionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.TestCaseRequest;
import vn.elearning.backend_elearing.exercises.dto.response.BankQuestionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.BankQuestionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.CodeQuestionDetail;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionDetail;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionOptionDetail;
import vn.elearning.backend_elearing.exercises.dto.response.TestCaseDetail;
import vn.elearning.backend_elearing.exercises.entity.CodeConfig;
import vn.elearning.backend_elearing.exercises.entity.ExerciseQuestion;
import vn.elearning.backend_elearing.exercises.entity.Option;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.entity.QuestionTestCase;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.user.entity.User;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static vn.elearning.backend_elearing.comon.util.TextUtils.stripToNull;

// Chuyển đổi giữa câu hỏi (entity) và request/response
@Component
public class QuestionMapper {

    // Request (đã hợp lệ) → câu ngân hàng kèm lựa chọn hoặc test; câu tự luận bỏ giải thích, câu khác bỏ rubric
    public Question toEntity(QuestionRequest request, Course course, User createdBy, Difficulty difficulty, String tag) {
        boolean essay = request.questionType() == QuestionType.ESSAY;
        boolean code = request.questionType() == QuestionType.CODE;
        Question question = Question.builder()
                .course(course)
                .createdBy(createdBy)
                .difficulty(difficulty)
                .tag(stripToNull(tag))
                .content(request.content().strip())
                .questionType(request.questionType())
                .score(request.score())
                .explanation(essay ? null : stripToNull(request.explanation()))
                .rubric(essay ? request.rubric().strip() : null)
                .codeConfig(code ? toCodeConfig(request.code()) : null)
                .build();
        if (code) {
            List<TestCaseRequest> testCases = request.code().testCases();
            for (int i = 0; i < testCases.size(); i++) {
                question.getTestCases().add(toTestCase(testCases.get(i), i + 1, question));
            }
        } else if (!essay) {
            List<OptionRequest> options = request.options();
            for (int i = 0; i < options.size(); i++) {
                question.getOptions().add(toOption(options.get(i), i + 1, question));
            }
        }
        return question;
    }

    // Ghi đè câu có sẵn bằng dữ liệu mới; lựa chọn và test cũ phải được xóa (và flush) trước khi gọi
    public void updateEntity(Question question, QuestionRequest request, Difficulty difficulty, String tag) {
        Question source = toEntity(request, question.getCourse(), question.getCreatedBy(), difficulty, tag);
        question.setQuestionType(source.getQuestionType());
        question.setContent(source.getContent());
        question.setScore(source.getScore());
        question.setDifficulty(source.getDifficulty());
        question.setTag(source.getTag());
        question.setExplanation(source.getExplanation());
        question.setRubric(source.getRubric());
        question.setCodeConfig(source.getCodeConfig());
        source.getOptions().forEach(option -> {
            option.setQuestion(question);
            question.getOptions().add(option);
        });
        source.getTestCases().forEach(testCase -> {
            testCase.setQuestion(question);
            question.getTestCases().add(testCase);
        });
    }

    // Hai câu giống nội dung, lựa chọn, test; không so điểm, độ khó, chủ đề vì đó là dữ liệu của ngân hàng
    public boolean hasSameContent(Question first, Question second) {
        return first.getQuestionType() == second.getQuestionType()
                && Objects.equals(first.getContent(), second.getContent())
                && Objects.equals(first.getExplanation(), second.getExplanation())
                && Objects.equals(first.getRubric(), second.getRubric())
                && Objects.equals(first.getCodeConfig(), second.getCodeConfig())
                && optionValues(first).equals(optionValues(second))
                && testCaseValues(first).equals(testCaseValues(second));
    }

    private List<List<Object>> optionValues(Question question) {
        return question.getOptions().stream()
                .map(option -> List.<Object>of(option.getContent(), option.getIsCorrect()))
                .toList();
    }

    private List<List<Object>> testCaseValues(Question question) {
        return question.getTestCases().stream()
                .map(test -> List.<Object>of(test.getInput(), test.getExpectedOutput(), test.getIsSample()))
                .toList();
    }

    public BankQuestionResponse toBankResponse(Question question, long exerciseCount) {
        Lesson lesson = question.getLesson();
        return BankQuestionResponse.builder()
                .id(String.valueOf(question.getId()))
                .courseId(String.valueOf(question.getCourse().getId()))
                .chapterId(lesson == null ? null : String.valueOf(lesson.getChapter().getId()))
                .lessonId(lesson == null ? null : String.valueOf(lesson.getId()))
                .lessonTitle(lesson == null ? null : lesson.getLessonName())
                .questionType(question.getQuestionType())
                .content(question.getContent())
                .score(question.getScore())
                .difficulty(question.getDifficulty())
                .tag(question.getTag())
                .explanation(question.getExplanation())
                .rubric(question.getRubric())
                .options(toOptionDetails(question))
                .code(toCodeDetail(question))
                .exerciseCount(exerciseCount)
                .createdAt(question.getCreatedAt())
                .updatedAt(question.getUpdatedAt())
                .build();
    }

    public BankQuestionSummaryResponse toBankSummary(Question question, long exerciseCount) {
        Course course = question.getCourse();
        Lesson lesson = question.getLesson();
        return BankQuestionSummaryResponse.builder()
                .id(String.valueOf(question.getId()))
                .courseId(String.valueOf(course.getId()))
                .courseTitle(course.getTitle())
                .chapterId(lesson == null ? null : String.valueOf(lesson.getChapter().getId()))
                .lessonId(lesson == null ? null : String.valueOf(lesson.getId()))
                .lessonTitle(lesson == null ? null : lesson.getLessonName())
                .questionType(question.getQuestionType())
                .content(question.getContent())
                .score(question.getScore())
                .difficulty(question.getDifficulty())
                .tag(question.getTag())
                .exerciseCount(exerciseCount)
                .updatedAt(question.getUpdatedAt())
                .build();
    }

    // Câu trong đề kèm đáp án; thứ tự và điểm lấy theo đề, nội dung lấy theo câu
    public QuestionDetail toQuestionDetail(ExerciseQuestion exerciseQuestion) {
        Question question = exerciseQuestion.getQuestion();
        return QuestionDetail.builder()
                .id(String.valueOf(question.getId()))
                .content(question.getContent())
                .questionType(question.getQuestionType())
                .score(exerciseQuestion.getScore())
                .orderIndex(exerciseQuestion.getOrderIndex())
                .explanation(question.getExplanation())
                .rubric(question.getRubric())
                .options(toOptionDetails(question))
                .code(toCodeDetail(question))
                .build();
    }

    // Lựa chọn kèm đáp án đúng; null với câu tự luận, CODE
    public List<QuestionOptionDetail> toOptionDetails(Question question) {
        if (question.getQuestionType() == QuestionType.ESSAY || question.getQuestionType() == QuestionType.CODE) {
            return null;
        }
        return question.getOptions().stream()
                .map(option -> QuestionOptionDetail.builder()
                        .id(String.valueOf(option.getId()))
                        .orderIndex(option.getOrderIndex())
                        .content(option.getContent())
                        .isCorrect(option.getIsCorrect())
                        .build())
                .toList();
    }

    // Phần code đầy đủ cho giảng viên (lời giải mẫu, SQL setup, mọi test); null với câu không phải CODE
    public CodeQuestionDetail toCodeDetail(Question question) {
        CodeConfig config = question.getCodeConfig();
        if (question.getQuestionType() != QuestionType.CODE || config == null) {
            return null;
        }
        List<TestCaseDetail> testCases = question.getTestCases().stream()
                .map(testCase -> new TestCaseDetail(String.valueOf(testCase.getId()), testCase.getOrderIndex(),
                        testCase.getInput(), testCase.getExpectedOutput(), testCase.getIsSample()))
                .toList();
        return new CodeQuestionDetail(config.languages(), config.starterCode() == null ? Map.of() : config.starterCode(),
                config.solutionLanguage(), config.solutionCode(), config.sqlSetup(), config.effectiveTimeLimitMs(), testCases);
    }

    // Request (đã hợp lệ) → cấu hình lưu JSONB; bỏ code khởi đầu rỗng, thời gian mặc định 2000 ms
    public CodeConfig toCodeConfig(CodeQuestionRequest request) {
        Map<CodeLanguage, String> starterCode = new LinkedHashMap<>();
        if (request.starterCode() != null) {
            request.starterCode().forEach((language, source) -> {
                if (source != null && !source.isBlank()) {
                    starterCode.put(language, source);
                }
            });
        }
        boolean hasSolution = request.solutionCode() != null && !request.solutionCode().isBlank();
        return CodeConfig.builder()
                .languages(List.copyOf(request.languages()))
                .starterCode(starterCode)
                .solutionLanguage(hasSolution ? request.solutionLanguage() : null)
                .solutionCode(hasSolution ? request.solutionCode() : null)
                .sqlSetup(stripToNull(request.sqlSetup()))
                .timeLimitMs(request.timeLimitMs() == null ? CodeConfig.DEFAULT_TIME_LIMIT_MS : request.timeLimitMs())
                .build();
    }

    private QuestionTestCase toTestCase(TestCaseRequest request, int orderIndex, Question question) {
        return QuestionTestCase.builder()
                .question(question)
                .orderIndex(orderIndex)
                .input(request.input() == null ? "" : request.input())
                .expectedOutput(request.expectedOutput())
                .isSample(request.sample())
                .build();
    }

    private Option toOption(OptionRequest request, int orderIndex, Question question) {
        return Option.builder()
                .question(question)
                .orderIndex(orderIndex)
                .content(request.content().strip())
                .isCorrect(request.isCorrect())
                .build();
    }
}
