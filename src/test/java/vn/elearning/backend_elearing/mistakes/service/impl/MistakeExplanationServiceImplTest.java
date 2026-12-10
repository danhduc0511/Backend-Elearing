package vn.elearning.backend_elearing.mistakes.service.impl;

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
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.core.io.ClassPathResource;
import vn.elearning.backend_elearing.ai.config.AiConfig;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.entity.Question;
import vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotAnswer;
import vn.elearning.backend_elearing.exercises.repository.QuestionRepository;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeExplanationResponse;
import vn.elearning.backend_elearing.mistakes.entity.ExplanationContent;
import vn.elearning.backend_elearing.mistakes.entity.MistakeExplanation;
import vn.elearning.backend_elearing.mistakes.enums.MistakeStatus;
import vn.elearning.backend_elearing.mistakes.repository.MistakeExplanationRepository;
import vn.elearning.backend_elearing.mistakes.service.MistakeCollector.Mistake;
import vn.elearning.backend_elearing.mistakes.service.MistakeFinder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static vn.elearning.backend_elearing.mistakes.MistakeFixtures.choice;
import static vn.elearning.backend_elearing.mistakes.MistakeFixtures.essay;

class MistakeExplanationServiceImplTest {

    private static final Long USER_ID = 42L;
    private static final Instant NOW = Instant.parse("2026-12-10T03:00:00Z");
    private static final String JSON = """
            {"whyWrong": "B là cú pháp sai", "correctReasoning": "A dùng JOIN đúng", "keyTakeaway": "Nhớ ON"}""";

    private ChatModel chatModel;
    private MistakeFinder finder;
    private MistakeExplanationRepository repository;
    private MistakeExplanationServiceImpl service;

    @BeforeEach
    void setUp() {
        chatModel = mock(ChatModel.class);
        when(chatModel.getOptions()).thenReturn(OpenAiChatOptions.builder().build());
        reply(JSON);
        AiConfig config = new AiConfig();
        ChatClient chatClient = config.chatClient(ChatClient.builder(chatModel),
                new ClassPathResource("prompts/default-system.st"), config.templateRenderer());

        finder = mock(MistakeFinder.class);
        repository = mock(MistakeExplanationRepository.class);
        QuestionRepository questionRepository = mock(QuestionRepository.class);
        when(questionRepository.getReferenceById(any())).thenReturn(new Question());
        when(repository.findByQuestion_IdAndAnswerKey(any(), any())).thenReturn(Optional.empty());
        when(repository.save(any(MistakeExplanation.class))).thenAnswer(inv -> {
            MistakeExplanation e = inv.getArgument(0);
            e.setCreatedAt(NOW);
            return e;
        });

        service = new MistakeExplanationServiceImpl(finder, repository, questionRepository, chatClient,
                new ClassPathResource("prompts/mistake-explain-system.st"),
                new ClassPathResource("prompts/mistake-explain-user.st"),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void questionNeverWrongIsNotFound() {
        when(finder.find(USER_ID, null)).thenReturn(List.of(mistake(choice(2, false))));

        assertThatThrownBy(() -> service.explain(USER_ID, 1L))
                .extracting("errorCode").isEqualTo(ErrorCode.MISTAKE_NOT_FOUND);
        verify(chatModel, never()).call(any(Prompt.class));
    }

    @Test
    void essayIsNotSupported() {
        when(finder.find(USER_ID, null)).thenReturn(List.of(mistake(essay(1, "1", "10"))));

        assertThatThrownBy(() -> service.explain(USER_ID, 1L))
                .extracting("errorCode").isEqualTo(ErrorCode.MISTAKE_EXPLAIN_UNSUPPORTED);
    }

    @Test
    void cachedExplanationSkipsAi() {
        when(finder.find(USER_ID, null)).thenReturn(List.of(mistake(choice(1, false))));
        MistakeExplanation stored = MistakeExplanation.builder()
                .answerKey("12")
                .content(new ExplanationContent("cũ", "cũ", "cũ"))
                .build();
        stored.setCreatedAt(NOW.minusSeconds(3600));
        when(repository.findByQuestion_IdAndAnswerKey(1L, "12")).thenReturn(Optional.of(stored));

        MistakeExplanationResponse response = service.explain(USER_ID, 1L);

        assertThat(response.cached()).isTrue();
        assertThat(response.whyWrong()).isEqualTo("cũ");
        verify(chatModel, never()).call(any(Prompt.class));
    }

    @Test
    void newExplanationIsGeneratedAndSavedUnderAnswerKey() {
        when(finder.find(USER_ID, null)).thenReturn(List.of(mistake(choice(1, false))));

        MistakeExplanationResponse response = service.explain(USER_ID, 1L);

        assertThat(response.cached()).isFalse();
        assertThat(response.whyWrong()).isEqualTo("B là cú pháp sai");
        assertThat(response.generatedAt()).isEqualTo(NOW);
        ArgumentCaptor<MistakeExplanation> saved = ArgumentCaptor.forClass(MistakeExplanation.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getAnswerKey()).isEqualTo("12");

        String user = sent(MessageType.USER);
        assertThat(user).contains("Câu 1", "A. Đúng", "B. Sai", "Người học đã chọn: B", "Đáp án đúng: A",
                "Giải thích 1");
        assertThat(user).doesNotContain("42", "@");
    }

    @Test
    void aiFailureMapsToUnavailable() {
        when(finder.find(USER_ID, null)).thenReturn(List.of(mistake(choice(1, false))));
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("timeout"));

        assertThatThrownBy(() -> service.explain(USER_ID, 1L))
                .extracting("errorCode").isEqualTo(ErrorCode.MISTAKE_AI_UNAVAILABLE);
        verify(repository, never()).save(any());
    }

    @Test
    void answerKeyIsSortedAndBlankIsNone() {
        assertThat(MistakeExplanationServiceImpl.answerKey(null)).isEqualTo("none");
        assertThat(MistakeExplanationServiceImpl.answerKey(SnapshotAnswer.builder().optionIds(List.of()).build()))
                .isEqualTo("none");
        assertThat(MistakeExplanationServiceImpl.answerKey(
                SnapshotAnswer.builder().optionIds(List.of(9L, 3L, 9L)).build())).isEqualTo("3-9");
    }

    private static Mistake mistake(vn.elearning.backend_elearing.exercises.entity.SubmissionSnapshot.SnapshotQuestion q) {
        return new Mistake(q.questionId(), 1L, "Khóa SQL", 5L, "Bài JOIN", "JOIN", q, NOW, 1, 1, MistakeStatus.OPEN);
    }

    private void reply(String content) {
        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(new Generation(new AssistantMessage(content)))));
    }

    private String sent(MessageType type) {
        ArgumentCaptor<Prompt> captor = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(captor.capture());
        List<Message> matched = captor.getValue().getInstructions().stream()
                .filter(m -> m.getMessageType() == type).toList();
        assertThat(matched).hasSize(1);
        return matched.get(0).getText().replace("\r\n", "\n");
    }
}
