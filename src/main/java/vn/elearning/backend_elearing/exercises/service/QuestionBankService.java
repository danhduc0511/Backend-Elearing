package vn.elearning.backend_elearing.exercises.service;

import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.exercises.dto.request.CreateBankQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateBankQuestionRequest;
import vn.elearning.backend_elearing.exercises.dto.response.BankQuestionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.BankQuestionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportResponse;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import org.springframework.web.multipart.MultipartFile;
import vn.elearning.backend_elearing.exercises.enums.QuestionImportType;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionCountsResponse;

public interface QuestionBankService {

    BankQuestionResponse createQuestion(CreateBankQuestionRequest request, Long userId);

    PageResponse<BankQuestionSummaryResponse> getQuestions(
            Long userId, Long courseId, Long chapterId, Long lessonId, boolean unassigned, QuestionType questionType, Difficulty difficulty, String tag, String keyword,
            int page, int size, String sortBy, String direction);

    BankQuestionResponse getQuestion(Long questionId, Long userId);

    BankQuestionResponse updateQuestion(Long questionId, UpdateBankQuestionRequest request, Long userId);

    void deleteQuestion(Long questionId, Long userId);

    QuestionImportResponse importQuestions(Long courseId, Long lessonId, QuestionImportType type, MultipartFile file, Long userId);

    QuestionCountsResponse countQuestions(Long courseId, Long userId);

    byte[] getImportTemplate(QuestionImportType type);
}
