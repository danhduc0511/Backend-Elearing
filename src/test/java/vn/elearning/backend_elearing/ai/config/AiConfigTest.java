package vn.elearning.backend_elearing.ai.config;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.core.io.ClassPathResource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AiConfigTest {

    @Test
    void chatClientSendsDefaultSystemFromResource() {
        // Model giả, không gọi Gemini thật
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(new Generation(new AssistantMessage("Xin chào")))));

        AiConfig config = new AiConfig();
        ChatClient chatClient = config.chatClient(ChatClient.builder(chatModel),
                new ClassPathResource("prompts/default-system.st"), config.templateRenderer());
        String answer = chatClient.prompt().user("Chào bạn").call().content();

        assertEquals("Xin chào", answer);

        // System lấy từ default-system.st, user giữ nguyên
        ArgumentCaptor<Prompt> captor = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(captor.capture());
        Prompt prompt = captor.getValue();
        assertTrue(prompt.getInstructions().stream().anyMatch(message ->
                message.getMessageType() == MessageType.SYSTEM
                        && message.getText().strip().equals(
                        "Bạn là trợ lý AI của nền tảng eLearning. Luôn trả lời bằng tiếng Việt.")));
        assertTrue(prompt.getInstructions().stream().anyMatch(message ->
                message.getMessageType() == MessageType.USER
                        && "Chào bạn".equals(message.getText())));
    }
}
