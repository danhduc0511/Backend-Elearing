package vn.elearning.backend_elearing.ai.service.impl;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import vn.elearning.backend_elearing.ai.dto.response.EssayGrade;
import vn.elearning.backend_elearing.ai.service.EssayGradingService;

import java.math.BigDecimal;
import java.util.Map;

// Dựng request chấm tự luận từ file prompt
@Service
public class EssayGradingServiceImpl implements EssayGradingService {

    private final ChatClient chatClient;
    private final Resource systemPrompt;
    private final Resource userPrompt;

    public EssayGradingServiceImpl(ChatClient chatClient,
                                   @Value("classpath:prompts/essay-grading-system.st") Resource systemPrompt,
                                   @Value("classpath:prompts/essay-grading-user.st") Resource userPrompt) {
        this.chatClient = chatClient;
        this.systemPrompt = systemPrompt;
        this.userPrompt = userPrompt;
    }

    // Gọi model, nhận kết quả dạng đối tượng
    @Override
    public EssayGrade grade(String question, String rubric, BigDecimal maxScore, String answer) {
        return prepare(question, rubric, maxScore, answer)
                .call()
                .entity(EssayGrade.class);
    }

    // Gắn system, user và điền biến
    private ChatClient.ChatClientRequestSpec prepare(String question, String rubric,
                                                     BigDecimal maxScore, String answer) {
        return chatClient.prompt()
                .system(s -> s.text(systemPrompt).param("maxScore", maxScore.toPlainString()))
                .user(u -> u.text(userPrompt).params(Map.of(
                        "question", question,
                        "rubric", rubric,
                        "answer", answer)));
    }
}
