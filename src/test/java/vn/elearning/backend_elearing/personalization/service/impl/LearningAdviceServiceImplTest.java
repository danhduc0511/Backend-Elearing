package vn.elearning.backend_elearing.personalization.service.impl;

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
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.personalization.config.PersonalizationConfig;
import vn.elearning.backend_elearing.personalization.dto.response.AdviceResponse;
import vn.elearning.backend_elearing.personalization.dto.response.OverviewResponse.WeeklyGoal;
import vn.elearning.backend_elearing.personalization.entity.AdviceContent;
import vn.elearning.backend_elearing.personalization.entity.LearningAdvice;
import vn.elearning.backend_elearing.personalization.enums.MasteryLevel;
import vn.elearning.backend_elearing.personalization.enums.NextStepType;
import vn.elearning.backend_elearing.personalization.repository.LearningAdviceRepository;
import vn.elearning.backend_elearing.personalization.service.LearningSnapshot;
import vn.elearning.backend_elearing.personalization.service.LearningSnapshot.CourseProgress;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.LessonMastery;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.TopicMastery;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.NextStep;
import vn.elearning.backend_elearing.personalization.service.PersonalizationService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LearningAdviceServiceImplTest {

    private static final Long USER_ID = 42L;
    private static final Instant NOW = Instant.parse("2026-12-04T03:00:00Z");
    private static final String ADVICE_JSON = """
            {"summary": "Bạn đang tiến bộ", "strengths": ["Index"], "weakTopics": ["SQL"],
             "weeklyPlan": ["Ôn lại bài 1"], "tips": ["Học đều mỗi ngày"]}""";

    private ChatModel chatModel;
    private PersonalizationService personalizationService;
    private LearningAdviceRepository adviceRepository;
    private CourseRepository courseRepository;
    private LearningAdviceServiceImpl service;

    @BeforeEach
    void setUp() {
        chatModel = mock(ChatModel.class);
        when(chatModel.getOptions()).thenReturn(OpenAiChatOptions.builder().build());
        reply(ADVICE_JSON);
        AiConfig config = new AiConfig();
        ChatClient chatClient = config.chatClient(ChatClient.builder(chatModel),
                new ClassPathResource("prompts/default-system.st"), config.templateRenderer());

        personalizationService = mock(PersonalizationService.class);
        adviceRepository = mock(LearningAdviceRepository.class);
        courseRepository = mock(CourseRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.getReferenceById(USER_ID)).thenReturn(new User());
        when(adviceRepository.save(any(LearningAdvice.class))).thenAnswer(inv -> {
            LearningAdvice advice = inv.getArgument(0);
            advice.setCreatedAt(NOW);
            return advice;
        });

        service = new LearningAdviceServiceImpl(personalizationService, adviceRepository, userRepository,
                courseRepository, chatClient,
                new ClassPathResource("prompts/learning-advice-system.st"),
                new ClassPathResource("prompts/learning-advice-user.st"),
                Clock.fixed(NOW, PersonalizationConfig.ZONE));
    }

    @Test
    void returnsCachedAdviceYoungerThan24h() {
        givenSnapshot(null, activeSnapshot(null));
        LearningAdvice stored = stored(NOW.minus(Duration.ofHours(23)));
        when(adviceRepository.findFirstByUser_IdAndCourseIsNullOrderByCreatedAtDesc(USER_ID))
                .thenReturn(Optional.of(stored));

        AdviceResponse response = service.getAdvice(USER_ID, null, false);

        assertThat(response.cached()).isTrue();
        assertThat(response.advice()).isEqualTo(stored.getContent());
        assertThat(response.generatedAt()).isEqualTo(stored.getCreatedAt());
        verify(chatModel, never()).call(any(Prompt.class));
        verify(adviceRepository, never()).save(any());
    }

    @Test
    void callsAiWhenCacheExpired() {
        givenSnapshot(null, activeSnapshot(null));
        when(adviceRepository.findFirstByUser_IdAndCourseIsNullOrderByCreatedAtDesc(USER_ID))
                .thenReturn(Optional.of(stored(NOW.minus(Duration.ofHours(25)))));

        AdviceResponse response = service.getAdvice(USER_ID, null, false);

        assertThat(response.cached()).isFalse();
        assertThat(response.advice().summary()).isEqualTo("Bạn đang tiến bộ");
        assertThat(response.advice().weakTopics()).containsExactly("SQL");
        assertThat(response.generatedAt()).isEqualTo(NOW);
        verify(adviceRepository).save(any(LearningAdvice.class));
    }

    @Test
    void refreshIgnoresCache() {
        givenSnapshot(1L, activeSnapshot(1L));
        when(courseRepository.getReferenceById(1L)).thenReturn(new Course());

        AdviceResponse response = service.getAdvice(USER_ID, 1L, true);

        assertThat(response.cached()).isFalse();
        assertThat(response.courseId()).isEqualTo(1L);
        verify(adviceRepository, never()).findFirstByUser_IdAndCourse_IdOrderByCreatedAtDesc(any(), any());
        ArgumentCaptor<LearningAdvice> saved = ArgumentCaptor.forClass(LearningAdvice.class);
        verify(adviceRepository).save(saved.capture());
        assertThat(saved.getValue().getCourse()).isNotNull();
    }

    @Test
    void noActivity_returnsStarterAdviceWithoutAi() {
        givenSnapshot(null, new LearningSnapshot(null, CourseLevel.BEGINNER, new WeeklyGoal(0, 5, 0),
                List.of(new CourseProgress(1L, "Khóa SQL", 3, 0, 0)), List.of(), List.of(),
                List.of(step(NextStepType.NEXT_LESSON, "Bài 1"))));

        AdviceResponse response = service.getAdvice(USER_ID, null, false);

        assertThat(response.cached()).isFalse();
        assertThat(response.advice().weeklyPlan().get(0)).contains("Bài 1");
        verify(chatModel, never()).call(any(Prompt.class));
        verify(adviceRepository, never()).save(any());
    }

    @Test
    void aiFailure_throws8002AndSavesNothing() {
        givenSnapshot(null, activeSnapshot(null));
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("timeout"));

        assertThatThrownBy(() -> service.getAdvice(USER_ID, null, false))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.ADVICE_AI_UNAVAILABLE);
        verify(adviceRepository, never()).save(any());
    }

    @Test
    void invalidJson_throws8002() {
        givenSnapshot(null, activeSnapshot(null));
        reply("Bạn học tốt lắm!");

        assertThatThrownBy(() -> service.getAdvice(USER_ID, null, false))
                .isInstanceOf(AppException.class);
        verify(adviceRepository, never()).save(any());
    }

    @Test
    void enrollmentErrorPropagatesBeforeCache() {
        when(personalizationService.getLearningSnapshot(USER_ID, 3L))
                .thenThrow(new AppException(ErrorCode.PERSONALIZATION_NOT_ENROLLED));

        assertThatThrownBy(() -> service.getAdvice(USER_ID, 3L, false))
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.PERSONALIZATION_NOT_ENROLLED);
        verifyNoInteractions(adviceRepository);
    }

    @Test
    void promptContainsAggregatedDataOnly() {
        givenSnapshot(null, activeSnapshot(null));

        service.getAdvice(USER_ID, null, false);

        String user = sent(MessageType.USER);
        assertThat(user).contains("Trình độ mục tiêu: INTERMEDIATE")
                .contains("đã xong 1/4 bài trong tuần này")
                .contains("- Khóa SQL: xong 1/3 bài, đang học dở 1")
                .contains("- SQL (khóa Khóa SQL): 25%, 2 câu, mức WEAK")
                .contains("- Ôn lại bài Bài 1 (khóa Khóa SQL)")
                .doesNotContain("<topics>")
                .doesNotContain("@");
        String system = sent(MessageType.SYSTEM);
        assertThat(system).contains("cố vấn học tập").doesNotContain("trợ lý AI của nền tảng eLearning");
    }

    private void givenSnapshot(Long courseId, LearningSnapshot snapshot) {
        when(personalizationService.getLearningSnapshot(USER_ID, courseId)).thenReturn(snapshot);
    }

    private static LearningSnapshot activeSnapshot(Long courseId) {
        return new LearningSnapshot(courseId, CourseLevel.INTERMEDIATE, new WeeklyGoal(1, 4, 25),
                List.of(new CourseProgress(1L, "Khóa SQL", 3, 2, 1)),
                List.of(new TopicMastery(1L, "Khóa SQL", "SQL", 0.25, MasteryLevel.WEAK, 2)),
                List.of(new LessonMastery(1L, "Khóa SQL", 1L, "Bài 1", 0.25, MasteryLevel.WEAK, 2)),
                List.of(step(NextStepType.REVIEW, "Bài 1")));
    }

    private static NextStep step(NextStepType type, String lessonName) {
        return new NextStep(type, type.basePriority(), 1L, "Khóa SQL", 1L, lessonName, null, null, "Lý do");
    }

    private static LearningAdvice stored(Instant createdAt) {
        LearningAdvice advice = LearningAdvice.builder()
                .content(new AdviceContent("Cũ", List.of(), List.of(), List.of(), List.of()))
                .build();
        advice.setCreatedAt(createdAt);
        return advice;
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
