package vn.elearning.backend_elearing.ai.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.core.io.ClassPathResource;
import vn.elearning.backend_elearing.ai.config.AiConfig;
import vn.elearning.backend_elearing.ai.dto.response.EssayGrade;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EssayGradingServiceImplTest {

    private static final String GRADE_JSON =
            "{\"score\": 7.5, \"strengths\": \"Đủ ý\", \"weaknesses\": \"Thiếu ví dụ\", \"improvements\": \"Thêm ví dụ\"}";

    private final AiConfig config = new AiConfig();
    private ChatModel chatModel;
    private EssayGradingServiceImpl prompt;

    @BeforeEach
    void setUp() {
        // ChatClient như ứng dụng, model giả
        chatModel = mock(ChatModel.class);
        // Options giống OpenAiChatModel thật (hỗ trợ native)
        when(chatModel.getOptions()).thenReturn(OpenAiChatOptions.builder().build());
        reply(GRADE_JSON);
        ChatClient chatClient = config.chatClient(ChatClient.builder(chatModel),
                new ClassPathResource("prompts/default-system.st"), config.templateRenderer());
        prompt = new EssayGradingServiceImpl(chatClient,
                new ClassPathResource("prompts/essay-grading-system.st"),
                new ClassPathResource("prompts/essay-grading-user.st"));
    }

    // Model giả trả về đúng nội dung này
    private void reply(String content) {
        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(new Generation(new AssistantMessage(content)))));
    }

    private EssayGrade grade(String answer) {
        return prompt.grade("Trình bày OOP", "Đủ 4 tính chất", new BigDecimal("10"), answer);
    }

    // Lấy nội dung message đã gửi theo loại (chuẩn hóa \r\n)
    private String sent(MessageType type) {
        ArgumentCaptor<Prompt> captor = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(captor.capture());
        List<Message> matched = captor.getValue().getInstructions().stream()
                .filter(m -> m.getMessageType() == type).toList();
        assertEquals(1, matched.size());
        return matched.get(0).getText().replace("\r\n", "\n");
    }

    @Test
    void convertsJsonToEssayGrade() {
        EssayGrade result = grade("Đóng gói là ...");

        assertEquals(0, new BigDecimal("7.5").compareTo(result.score()));
        assertEquals("Đủ ý", result.strengths());
        assertEquals("Thiếu ví dụ", result.weaknesses());
        assertEquals("Thêm ví dụ", result.improvements());
    }

    @Test
    void acceptsJsonWrappedInMarkdown() {
        reply("```json\n" + GRADE_JSON + "\n```");

        assertEquals(0, new BigDecimal("7.5").compareTo(grade("Bài làm").score()));
    }

    @Test
    void throwsWhenResponseIsNotJson() {
        reply("Bài làm khá tốt, 8 điểm.");

        assertThrows(RuntimeException.class, () -> grade("Bài làm"));
    }

    @Test
    void sendsSchemaInApiOptions() {
        grade("Bài làm");
        ArgumentCaptor<Prompt> captor = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(captor.capture());

        // Schema nằm trong options gửi API, không nằm trong prompt
        OpenAiChatOptions options = assertInstanceOf(OpenAiChatOptions.class, captor.getValue().getOptions());
        String schema = options.getOutputSchema();
        assertNotNull(schema);
        for (String field : List.of("score", "strengths", "weaknesses", "improvements")) {
            assertTrue(schema.contains("\"" + field + "\""), field);
        }
    }

    @Test
    void userMessageHasNoFormatInstructions() {
        grade("Bài làm");

        // Không còn ép định dạng bằng lời dặn trong prompt
        assertFalse(sent(MessageType.USER).contains("JSON Schema"));
    }

    @Test
    void systemComesFromGradingResource() {
        grade("Đóng gói là ...");
        String system = sent(MessageType.SYSTEM);

        assertTrue(system.contains("điểm từ 0 đến 10."));
        assertTrue(system.contains("- score: điểm số, từ 0 đến 10"));
        // System chấm bài thay system mặc định
        assertFalse(system.contains("trợ lý AI của nền tảng eLearning"));
    }

    @Test
    void userContainsQuestionRubricAndAnswer() {
        grade("Đóng gói là ...");
        String user = sent(MessageType.USER);

        assertTrue(user.contains("Trình bày OOP"));
        assertTrue(user.contains("Đủ 4 tính chất"));
        assertTrue(user.contains("=== BẮT ĐẦU BÀI LÀM ===\nĐóng gói là ...\n=== KẾT THÚC BÀI LÀM ==="));
        assertFalse(user.contains("<question>"));
    }

    @Test
    void keepsSpecialCharactersInAnswer() {
        String answer = "<script>alert(1)</script> {x} a < b";

        grade(answer);

        // Giá trị biến được giữ nguyên, không bị phân tích
        assertTrue(sent(MessageType.USER).contains(answer));
    }

    @Test
    void throwsWhenVariableMissing() {
        PromptTemplate template = PromptTemplate.builder()
                .template("Câu hỏi: <question>, bài làm: <answer>")
                .renderer(config.templateRenderer())
                .build();

        assertThrows(IllegalStateException.class, () -> template.render(Map.of("question", "Q")));
    }
}
