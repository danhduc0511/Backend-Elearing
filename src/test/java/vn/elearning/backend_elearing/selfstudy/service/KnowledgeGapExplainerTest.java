package vn.elearning.backend_elearing.selfstudy.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.core.io.ClassPathResource;
import vn.elearning.backend_elearing.ai.config.AiConfig;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.selfstudy.entity.AiNote;
import vn.elearning.backend_elearing.selfstudy.service.KnowledgeGapExplainer.GapContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeGapExplainerTest {

    private static final GapContext CTX = new GapContext("Java OOP", "Lớp và đối tượng", "Chương 1", 55,
            "Khái niệm lớp, đối tượng, constructor", "x".repeat(5000), "Kế thừa", 40, "extends, super");

    private ChatModel chatModel;
    private KnowledgeGapExplainer explainer;

    @BeforeEach
    void setUp() {
        AiConfig config = new AiConfig();
        chatModel = mock(ChatModel.class);
        when(chatModel.getOptions()).thenReturn(OpenAiChatOptions.builder().build());
        ChatClient chatClient = config.chatClient(ChatClient.builder(chatModel),
                new ClassPathResource("prompts/default-system.st"), config.templateRenderer());
        explainer = new KnowledgeGapExplainer(chatClient,
                new ClassPathResource("prompts/knowledge-gap-system.st"),
                new ClassPathResource("prompts/knowledge-gap-user.st"));
    }

    private void reply(String json) {
        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(new Generation(new AssistantMessage(json)))));
    }

    private String sentUser() {
        ArgumentCaptor<Prompt> captor = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(captor.capture());
        return captor.getValue().getInstructions().stream()
                .filter(m -> m.getMessageType() == MessageType.USER)
                .findFirst().orElseThrow().getText();
    }

    @Test
    void parsesNoteAndFillsPrompt() {
        reply("{\"summary\": \" Bạn chưa nắm constructor. \", \"gaps\": [\"Constructor\", \" \"], "
                + "\"suggestions\": [\"Xem lại mục 2\"]}");

        AiNote note = explainer.explain(CTX);

        assertThat(note.summary()).isEqualTo("Bạn chưa nắm constructor.");
        assertThat(note.gaps()).containsExactly("Constructor");
        assertThat(note.suggestions()).containsExactly("Xem lại mục 2");
        String user = sentUser();
        assertThat(user).contains("Bài gốc cần ôn: Lớp và đối tượng (chương: Chương 1)")
                .contains("Điểm bài gốc: 55%")
                .contains("Bài đang kẹt: Kế thừa")
                .contains("Điểm bài đang kẹt: 40%");
        // Nội dung bài gốc bị cắt
        assertThat(user).doesNotContain("x".repeat(3001));
    }

    @Test
    void sameLessonWhenNoStuckLesson() {
        reply("{\"summary\": \"S\", \"gaps\": [], \"suggestions\": []}");
        GapContext ctx = new GapContext("Java", "Bài 5", null, null, null, null, null, null, null);

        explainer.explain(ctx);

        assertThat(sentUser()).contains("Bài đang kẹt: (chính là bài gốc)").contains("Điểm bài gốc: chưa có điểm");
    }

    @Test
    void aiFailureOrEmptyIs8403() {
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("timeout"));
        assertThatThrownBy(() -> explainer.explain(CTX)).isInstanceOfSatisfying(AppException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SELF_STUDY_AI_UNAVAILABLE));
    }

    @Test
    void blankSummaryIs8403() {
        reply("{\"summary\": \"\", \"gaps\": [], \"suggestions\": []}");
        assertThatThrownBy(() -> explainer.explain(CTX)).isInstanceOfSatisfying(AppException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SELF_STUDY_AI_UNAVAILABLE));
    }
}
