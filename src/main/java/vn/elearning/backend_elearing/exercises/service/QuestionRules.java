package vn.elearning.backend_elearing.exercises.service;

import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.exercises.dto.request.OptionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.QuestionRequest;
import vn.elearning.backend_elearing.exercises.entity.Option;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.user.entity.User;

import java.util.List;

// Luật hợp lệ của một câu hỏi, dùng chung cho tạo đề, ngân hàng và import Excel
@Component
public class QuestionRules {

    // Lý do câu không hợp lệ, null nếu hợp lệ. Import dùng chuỗi này để báo lỗi theo dòng.
    public String findViolation(QuestionRequest question) {
        List<OptionRequest> options = question.options() == null ? List.of() : question.options();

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

    // Đề tự luận chỉ nhận câu tự luận; đề trắc nghiệm chỉ nhận câu chọn một / chọn nhiều
    public boolean matchesExerciseType(QuestionType questionType, ExerciseType exerciseType) {
        return (exerciseType == ExerciseType.ESSAY) == (questionType == QuestionType.ESSAY);
    }

    // Chuyển câu hỏi request (đã hợp lệ) thành câu ngân hàng kèm lựa chọn
    public Question toQuestion(QuestionRequest request, Course course, User createdBy, Difficulty difficulty) {
        boolean essay = request.questionType() == QuestionType.ESSAY;
        Question question = Question.builder()
                .course(course)
                .createdBy(createdBy)
                .difficulty(difficulty)
                .content(request.content().strip())
                .questionType(request.questionType())
                .score(request.score())
                .explanation(essay ? null : stripToNull(request.explanation()))
                .rubric(essay ? request.rubric().strip() : null)
                .build();

        if (!essay) {
            List<OptionRequest> options = request.options();
            for (int i = 0; i < options.size(); i++) {
                OptionRequest option = options.get(i);
                question.getOptions().add(Option.builder()
                        .question(question)
                        .orderIndex(i + 1)
                        .content(option.content().strip())
                        .isCorrect(option.isCorrect())
                        .build());
            }
        }
        return question;
    }

    private String stripToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.strip();
    }
}
