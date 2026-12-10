package vn.elearning.backend_elearing.mistakes.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotAnswer;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotOption;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotQuestion;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeExplanationResponse;
import vn.elearning.backend_elearing.mistakes.entity.ExplanationContent;
import vn.elearning.backend_elearing.mistakes.entity.MistakeExplanation;
import vn.elearning.backend_elearing.mistakes.repository.MistakeExplanationRepository;
import vn.elearning.backend_elearing.mistakes.service.MistakeCollector.Mistake;
import vn.elearning.backend_elearing.mistakes.service.MistakeExplanationService;
import vn.elearning.backend_elearing.mistakes.service.MistakeFinder;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// AI giải thích lỗi sai trắc nghiệm. Cache theo (câu, tập đáp án đã chọn), dùng chung mọi học viên.
// Không mở transaction quanh lời gọi LLM để không giữ kết nối DB lâu.
@Slf4j
@Service
public class MistakeExplanationServiceImpl implements MistakeExplanationService {

    static final String NONE = "(không có)";
    static final String EMPTY_ANSWER_KEY = "none";

    private final MistakeFinder mistakeFinder;
    private final MistakeExplanationRepository explanationRepository;
    private final QuestionRepository questionRepository;
    private final ChatClient chatClient;
    private final Resource systemPrompt;
    private final Resource userPrompt;
    private final Clock clock;

    public MistakeExplanationServiceImpl(MistakeFinder mistakeFinder,
                                         MistakeExplanationRepository explanationRepository,
                                         QuestionRepository questionRepository,
                                         ChatClient chatClient,
                                         @Value("classpath:prompts/mistake-explain-system.st") Resource systemPrompt,
                                         @Value("classpath:prompts/mistake-explain-user.st") Resource userPrompt,
                                         Clock clock) {
        this.mistakeFinder = mistakeFinder;
        this.explanationRepository = explanationRepository;
        this.questionRepository = questionRepository;
        this.chatClient = chatClient;
        this.systemPrompt = systemPrompt;
        this.userPrompt = userPrompt;
        this.clock = clock;
    }

    @Override
    public MistakeExplanationResponse explain(Long userId, Long questionId) {
        // Chỉ câu học viên đã từng sai trong khóa đang học; còn lại coi như không tồn tại
        Mistake mistake = mistakeFinder.find(userId, null).stream()
                .filter(m -> m.questionId().equals(questionId))
                .findFirst()
                .orElseThrow(() -> new AppException(ErrorCode.MISTAKE_NOT_FOUND));
        SnapshotQuestion question = mistake.lastWrong();
        if (question.questionType() == QuestionType.ESSAY) {
            throw new AppException(ErrorCode.MISTAKE_EXPLAIN_UNSUPPORTED);
        }

        String answerKey = answerKey(question.answer());
        var cached = explanationRepository.findByQuestion_IdAndAnswerKey(questionId, answerKey);
        if (cached.isPresent()) {
            return toResponse(questionId, cached.get(), true);
        }

        ExplanationContent content = callAi(question);
        try {
            MistakeExplanation saved = explanationRepository.save(MistakeExplanation.builder()
                    .question(questionRepository.getReferenceById(questionId))
                    .answerKey(answerKey)
                    .content(content)
                    .build());
            return toResponse(questionId, saved, false);
        } catch (DataIntegrityViolationException e) {
            // Người khác vừa lưu cùng khóa: dùng bản đó
            return explanationRepository.findByQuestion_IdAndAnswerKey(questionId, answerKey)
                    .map(existing -> toResponse(questionId, existing, true))
                    .orElseThrow(() -> e);
        }
    }

    private ExplanationContent callAi(SnapshotQuestion question) {
        ExplanationContent content;
        try {
            content = chatClient.prompt()
                    .system(s -> s.text(systemPrompt))
                    .user(u -> u.text(userPrompt).params(promptParams(question)))
                    .call()
                    .entity(ExplanationContent.class);
        } catch (RuntimeException e) {
            log.warn("Không tạo được giải thích lỗi sai: {}", e.getMessage());
            throw new AppException(ErrorCode.MISTAKE_AI_UNAVAILABLE);
        }
        if (content == null || isBlank(content.whyWrong()) || isBlank(content.correctReasoning())) {
            log.warn("AI trả giải thích rỗng");
            throw new AppException(ErrorCode.MISTAKE_AI_UNAVAILABLE);
        }
        return content;
    }

    // Chỉ nội dung câu hỏi; không có email, họ tên hay id người học
    static Map<String, Object> promptParams(SnapshotQuestion question) {
        List<SnapshotOption> options = question.options() == null ? List.of() : question.options().stream()
                .sorted(Comparator.comparing(SnapshotOption::orderIndex, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        Map<Long, String> labels = new java.util.HashMap<>();
        for (int i = 0; i < options.size(); i++) {
            labels.put(options.get(i).optionId(), String.valueOf((char) ('A' + i)));
        }
        Set<Long> chosen = question.answer() == null || question.answer().optionIds() == null
                ? Set.of() : Set.copyOf(question.answer().optionIds());
        String chosenText = options.stream().filter(o -> chosen.contains(o.optionId()))
                .map(o -> labels.get(o.optionId())).collect(Collectors.joining(", "));
        String correctText = options.stream().filter(SnapshotOption::correct)
                .map(o -> labels.get(o.optionId())).collect(Collectors.joining(", "));
        return Map.of(
                "questionType", question.questionType() == QuestionType.MULTIPLE_CHOICE
                        ? "Chọn nhiều đáp án" : "Chọn một đáp án",
                "content", question.content(),
                "options", options.stream()
                        .map(o -> labels.get(o.optionId()) + ". " + o.content())
                        .collect(Collectors.joining("\n")),
                "chosen", chosenText.isEmpty() ? "(bỏ trống)" : chosenText,
                "correct", correctText.isEmpty() ? NONE : correctText,
                "explanation", isBlank(question.explanation()) ? NONE : question.explanation());
    }

    // Id đáp án đã chọn, tăng dần, nối bằng "-"
    static String answerKey(SnapshotAnswer answer) {
        if (answer == null || answer.optionIds() == null || answer.optionIds().isEmpty()) {
            return EMPTY_ANSWER_KEY;
        }
        return answer.optionIds().stream().sorted().distinct().map(String::valueOf).collect(Collectors.joining("-"));
    }

    private MistakeExplanationResponse toResponse(Long questionId, MistakeExplanation e, boolean cached) {
        ExplanationContent c = e.getContent();
        return new MistakeExplanationResponse(String.valueOf(questionId), c.whyWrong(), c.correctReasoning(),
                c.keyTakeaway(), e.getCreatedAt() == null ? clock.instant() : e.getCreatedAt(), cached);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
