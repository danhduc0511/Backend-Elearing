package vn.elearning.backend_elearing.ai.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.core.io.ClassPathResource;
import vn.elearning.backend_elearing.ai.config.AiConfig;
import vn.elearning.backend_elearing.ai.dto.response.AnomalyVerdict;
import vn.elearning.backend_elearing.audit.anomaly.AnomalyGroup;
import vn.elearning.backend_elearing.audit.anomaly.AnomalySeverity;
import vn.elearning.backend_elearing.audit.anomaly.AnomalyType;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AnomalyExplainerTest {

    private static final Instant AT = Instant.parse("2026-12-30T19:11:04Z");
    private static final List<AnomalyGroup> GROUPS = List.of(
            new AnomalyGroup(AnomalyType.BRUTE_FORCE, "victim@x.vn", 7L, "STUDENT", "203.0.113.45",
                    AT, AT.plusSeconds(84), 12, 1, 1, true, true, false, List.of()),
            new AnomalyGroup(AnomalyType.CREDENTIAL_STUFFING, "198.51.100.23", null, null, "198.51.100.23",
                    AT, AT.plusSeconds(24), 6, 6, 1, false, false, false, List.of()));

    private ChatModel chatModel;
    private AnomalyExplainer explainer;

    @BeforeEach
    void setUp() {
        AiConfig config = new AiConfig();
        chatModel = mock(ChatModel.class);
        when(chatModel.getOptions()).thenReturn(OpenAiChatOptions.builder().build());
        ChatClient chatClient = config.chatClient(ChatClient.builder(chatModel),
                new ClassPathResource("prompts/default-system.st"), config.templateRenderer());
        explainer = new AnomalyExplainer(chatClient, new ClassPathResource("prompts/anomaly-system.st"),
                new ClassPathResource("prompts/anomaly-user.st"));
    }

    private static String verdict(String id, String severity, String reason) {
        return "{\"candidateId\":\"" + id + "\",\"severity\":\"" + severity + "\",\"reason\":\"" + reason
                + "\",\"recommendation\":\"Theo dõi thêm\"}";
    }

    private void replies(String... contents) {
        ChatResponse[] all = Arrays.stream(contents)
                .map(c -> new ChatResponse(List.of(new Generation(new AssistantMessage("{\"verdicts\":[" + c + "]}")))))
                .toArray(ChatResponse[]::new);
        when(chatModel.call(any(Prompt.class))).thenReturn(all[0], Arrays.copyOfRange(all, 1, all.length));
    }

    @Test
    void ordersByCandidateAndDropsUnknownIds() {
        replies(verdict("C9", "HIGH", "Bịa") + "," + verdict("C2", "MEDIUM", "Hai") + "," + verdict("C1", "HIGH", " Một "));

        List<AnomalyVerdict> result = explainer.explain(GROUPS);

        assertEquals(List.of("Một", "Hai"), result.stream().map(AnomalyVerdict::reason).toList());
        assertEquals(AnomalySeverity.HIGH, result.get(0).severity());
        verify(chatModel, times(1)).call(any(Prompt.class));
    }

    @Test
    void retriesOnceWhenGroupIsMissing() {
        replies(verdict("C1", "HIGH", "Một"),
                verdict("C1", "HIGH", "Một") + "," + verdict("C2", "MEDIUM", "Hai"));

        assertEquals(2, explainer.explain(GROUPS).size());
        verify(chatModel, times(2)).call(any(Prompt.class));
    }

    @Test
    void failsAfterTwoUnusableAnswers() {
        replies(verdict("C1", "HIGH", "Một") + "," + verdict("C2", "MEDIUM", " "));
        assertUnavailable();
        verify(chatModel, times(2)).call(any(Prompt.class));
    }

    @Test
    void failsWhenModelThrows() {
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("timeout"));
        assertUnavailable();
    }

    @Test
    void promptHasNumbersButNoEmailOrIp() {
        replies(verdict("C1", "HIGH", "Một") + "," + verdict("C2", "MEDIUM", "Hai"));
        explainer.explain(GROUPS);

        ArgumentCaptor<Prompt> captor = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(captor.capture());
        String sent = captor.getValue().getContents();
        assertTrue(sent.contains("12 lần đăng nhập sai"));
        assertTrue(sent.contains("bắt đầu lúc 02:11"));
        assertTrue(sent.contains("6 tài khoản khác nhau"));
        assertFalse(sent.contains("victim@x.vn"));
        assertFalse(sent.contains("203.0.113.45"));
        assertFalse(sent.contains("198.51.100.23"));
    }

    private void assertUnavailable() {
        AppException ex = assertThrows(AppException.class, () -> explainer.explain(GROUPS));
        assertEquals(ErrorCode.ANOMALY_AI_UNAVAILABLE, ex.getErrorCode());
    }
}
