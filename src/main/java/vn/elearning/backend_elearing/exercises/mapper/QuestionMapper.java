package vn.elearning.backend_elearing.exercises.mapper;

import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.exercises.dto.request.OptionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.response.BankQuestionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.BankQuestionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionDetail;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionOptionDetail;
import vn.elearning.backend_elearing.exercises.entity.ExerciseQuestion;
import vn.elearning.backend_elearing.exercises.entity.Option;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.user.entity.User;

import java.util.List;

import static vn.elearning.backend_elearing.comon.util.TextUtils.stripToNull;

// Chuyển đổi giữa câu hỏi (entity) và request/response
@Component
public class QuestionMapper {

    // Request (đã hợp lệ) → câu ngân hàng kèm lựa chọn; câu tự luận bỏ giải thích, câu trắc nghiệm bỏ rubric
    public Question toEntity(QuestionRequest request, Course course, User createdBy, Difficulty difficulty, String tag) {
        boolean essay = request.questionType() == QuestionType.ESSAY;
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
                .build();
        if (!essay) {
            List<OptionRequest> options = request.options();
            for (int i = 0; i < options.size(); i++) {
                question.getOptions().add(toOption(options.get(i), i + 1, question));
            }
        }
        return question;
    }

    // Ghi đè câu có sẵn bằng dữ liệu mới; lựa chọn cũ phải được xóa (và flush) trước khi gọi
    public void updateEntity(Question question, QuestionRequest request, Difficulty difficulty, String tag) {
        Question source = toEntity(request, question.getCourse(), question.getCreatedBy(), difficulty, tag);
        question.setQuestionType(source.getQuestionType());
        question.setContent(source.getContent());
        question.setScore(source.getScore());
        question.setDifficulty(source.getDifficulty());
        question.setTag(source.getTag());
        question.setExplanation(source.getExplanation());
        question.setRubric(source.getRubric());
        source.getOptions().forEach(option -> {
            option.setQuestion(question);
            question.getOptions().add(option);
        });
    }

    public BankQuestionResponse toBankResponse(Question question, long exerciseCount) {
        return BankQuestionResponse.builder()
                .id(String.valueOf(question.getId()))
                .courseId(String.valueOf(question.getCourse().getId()))
                .questionType(question.getQuestionType())
                .content(question.getContent())
                .score(question.getScore())
                .difficulty(question.getDifficulty())
                .tag(question.getTag())
                .explanation(question.getExplanation())
                .rubric(question.getRubric())
                .options(toOptionDetails(question))
                .exerciseCount(exerciseCount)
                .createdAt(question.getCreatedAt())
                .updatedAt(question.getUpdatedAt())
                .build();
    }

    public BankQuestionSummaryResponse toBankSummary(Question question, long exerciseCount) {
        Course course = question.getCourse();
        return BankQuestionSummaryResponse.builder()
                .id(String.valueOf(question.getId()))
                .courseId(String.valueOf(course.getId()))
                .courseTitle(course.getTitle())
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
                .build();
    }

    // Lựa chọn kèm đáp án đúng; null với câu tự luận
    public List<QuestionOptionDetail> toOptionDetails(Question question) {
        if (question.getQuestionType() == QuestionType.ESSAY) {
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

    private Option toOption(OptionRequest request, int orderIndex, Question question) {
        return Option.builder()
                .question(question)
                .orderIndex(orderIndex)
                .content(request.content().strip())
                .isCorrect(request.isCorrect())
                .build();
    }
}
