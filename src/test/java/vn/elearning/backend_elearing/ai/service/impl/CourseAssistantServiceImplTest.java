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
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.core.io.ClassPathResource;
import vn.elearning.backend_elearing.ai.config.AiConfig;
import vn.elearning.backend_elearing.ai.dto.request.CourseAssistantChatRequest;
import vn.elearning.backend_elearing.ai.dto.request.CourseAssistantChatRequest.ChatRole;
import vn.elearning.backend_elearing.ai.dto.request.CourseAssistantChatRequest.ChatTurn;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantChatResponse;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantStarterResponse;
import vn.elearning.backend_elearing.ai.service.CourseHybridSearch;
import vn.elearning.backend_elearing.ai.tool.CourseAssistantTools;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.user.entity.User;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class CourseAssistantServiceImplTest {

    private static final Long USER_ID = 7L;

    private ChatModel chatModel;
    private CourseRepository courseRepository;
    private EnrollmentRepository enrollmentRepository;
    private CourseAssistantServiceImpl service;

    @BeforeEach
    void setUp() {
        AiConfig config = new AiConfig();
        chatModel = mock(ChatModel.class);
        when(chatModel.getOptions()).thenReturn(OpenAiChatOptions.builder().build());
        courseRepository = mock(CourseRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        CourseAssistantTools tools = new CourseAssistantTools(mock(CourseHybridSearch.class), courseRepository, mock(CategoryRepository.class),
                enrollmentRepository);
        ChatClient chatClient = config.chatClient(ChatClient.builder(chatModel),
                new ClassPathResource("prompts/default-system.st"), config.templateRenderer());
        service = new CourseAssistantServiceImpl(chatClient, tools, courseRepository, enrollmentRepository,
                new ClassPathResource("prompts/course-assistant-system.st"),
                new ClassPathResource("prompts/course-assistant-format-system.st"),
                new ClassPathResource("prompts/course-assistant-format-user.st"));
    }

    // ---------- chat ----------

    @Test
    void chat_buildsCardsFromDbInAiOrder_dropsUnknownAndDuplicates_maxThree() {
        reply("""
                {"reply": " Đây là vài khóa hợp với bạn ",
                 "quickReplies": ["Khóa miễn phí", "", "Khóa miễn phí", "Nâng cao hơn"],
                 "picks": [{"courseId": 6, "reason": "Nền tảng tốt"},
                           {"courseId": 99, "reason": "Khóa bịa"},
                           {"courseId": 6, "reason": "Trùng"},
                           {"courseId": 5, "reason": "Thực hành nhiều"},
                           {"courseId": 8, "reason": "Dự án"},
                           {"courseId": 9, "reason": "Thừa"}]}
                """);
        when(courseRepository.findRecommendable(anyCollection(), eq(USER_ID)))
                .thenReturn(List.of(course(5L), course(6L), course(8L), course(9L)));

        CourseAssistantChatResponse result = service.chat(USER_ID, request("Mình muốn học Java", null));

        assertEquals("Đây là vài khóa hợp với bạn", result.reply());
        assertEquals(List.of("Khóa miễn phí", "Nâng cao hơn"), result.quickReplies());
        assertEquals(List.of(6L, 5L, 8L), result.courses().stream().map(CourseAssistantChatResponse.CourseCard::id).toList());
        assertEquals("Nền tảng tốt", result.courses().getFirst().reason());
        assertEquals("Thầy A", result.courses().getFirst().teacherName());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<Long>> ids = ArgumentCaptor.forClass(Collection.class);
        verify(courseRepository).findRecommendable(ids.capture(), eq(USER_ID));
        assertEquals(List.of(6L, 99L, 5L, 8L, 9L), List.copyOf(ids.getValue()));
    }

    @Test
    void chat_withoutPicks_doesNotQueryCourses() {
        reply("""
                {"reply": "Bạn muốn học lĩnh vực nào?", "quickReplies": ["Lập trình", "Thiết kế"], "picks": []}
                """);

        CourseAssistantChatResponse result = service.chat(USER_ID, request("Gợi ý khóa học cho mình", null));

        assertTrue(result.courses().isEmpty());
        verify(courseRepository, never()).findRecommendable(anyCollection(), anyLong());
    }

    @Test
    void chat_sendsSystemHistoryAndQuestionAsMessages_keepingSpecialCharacters() {
        reply("{\"reply\": \"Ok\", \"quickReplies\": [], \"picks\": []}");
        String question = "Khóa <b>Java</b> {x} giá < 500k?";

        service.chat(USER_ID, request(question, List.of(
                new ChatTurn(ChatRole.USER, "Chào", null),
                new ChatTurn(ChatRole.ASSISTANT, "Bạn muốn học gì?", null))));

        List<Message> sent = sentPrompt().getInstructions();
        assertEquals(List.of(MessageType.SYSTEM, MessageType.USER, MessageType.ASSISTANT, MessageType.USER),
                sent.stream().map(Message::getMessageType).toList());
        assertTrue(sent.getFirst().getText().contains("trợ lý tìm khóa học"));
        assertEquals("Bạn muốn học gì?", sent.get(2).getText());
        // Câu hỏi gửi nguyên văn: không qua template, không nối lời dặn định dạng
        assertEquals(question, sent.getLast().getText());
    }

    @Test
    void chat_appendsShownCourseTitlesToAssistantTurnsOnly() {
        reply("{\"reply\": \"Ok\", \"quickReplies\": [], \"picks\": []}");

        service.chat(USER_ID, request("Khóa thứ hai có khó không?", List.of(
                new ChatTurn(ChatRole.USER, "Mình muốn học Java", List.of("Bỏ qua")),
                new ChatTurn(ChatRole.ASSISTANT, "Hai khóa này hợp với bạn.",
                        List.of("Java cơ bản", " List<String>\n {x}  nâng cao ")),
                new ChatTurn(ChatRole.ASSISTANT, "Bạn cần gì thêm?", List.of()))));

        List<Message> sent = sentPrompt().getInstructions();
        assertEquals("Mình muốn học Java", sent.get(1).getText());
        assertEquals("Hai khóa này hợp với bạn.\nKhóa đã hiện thẻ: 1. Java cơ bản; 2. List<String> {x} nâng cao",
                sent.get(2).getText());
        assertEquals("Bạn cần gì thêm?", sent.get(3).getText());
    }

    @Test
    void systemPrompt_mentionsShownCoursesLabel() throws Exception {
        String prompt = new ClassPathResource("prompts/course-assistant-system.st")
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        assertTrue(prompt.contains(CourseAssistantServiceImpl.SHOWN_COURSES_LABEL));
    }

    @Test
    void chat_registersFourToolsWithUserIdContext_andNoJsonModeSchema() {
        reply("{\"reply\": \"Ok\", \"quickReplies\": [], \"picks\": []}");

        service.chat(USER_ID, request("Java", null));

        ToolCallingChatOptions options = assertInstanceOf(ToolCallingChatOptions.class, sentPrompt().getOptions());
        assertEquals(List.of("answer", "listCategories", "myEnrolledCourses", "searchCourses"),
                options.getToolCallbacks().stream().map(t -> t.getToolDefinition().name()).sorted().toList());
        assertEquals(USER_ID, options.getToolContext().get(CourseAssistantTools.USER_ID));
        // Groq từ chối JSON mode khi có tool
        assertNull(((OpenAiChatOptions) options).getOutputSchema());
        // Không ép tool_choice=required: Groq báo lỗi 400 nếu model không gọi tool
        assertNull(((OpenAiChatOptions) options).getToolChoice());
    }

    @Test
    void chat_whenModelCallsAnswerTool_returnsToolArgumentsDirectly() {
        String args = """
                {"reply": "Thử khóa này nhé", "quickReplies": ["Rẻ hơn"], "picks": [{"courseId": 5, "reason": "Hợp người mới"}]}
                """;
        AssistantMessage toolCall = AssistantMessage.builder()
                .toolCalls(List.of(new AssistantMessage.ToolCall("call-1", "function", CourseAssistantTools.ANSWER_TOOL, args)))
                .build();
        when(chatModel.call(any(Prompt.class))).thenReturn(new ChatResponse(List.of(new Generation(toolCall))));
        when(courseRepository.findRecommendable(anyCollection(), eq(USER_ID))).thenReturn(List.of(course(5L)));

        CourseAssistantChatResponse result = service.chat(USER_ID, request("Java cho người mới", null));

        assertEquals("Thử khóa này nhé", result.reply());
        assertEquals(List.of("Rẻ hơn"), result.quickReplies());
        assertEquals("Hợp người mới", result.courses().getFirst().reason());
        // returnDirect: không gọi model thêm lượt nào sau tool answer
        verify(chatModel, times(1)).call(any(Prompt.class));
    }

    @Test
    void chat_whenModelFailsTwice_throwsAiUnavailable() {
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("timeout"));

        assertAiUnavailable();
        verify(chatModel, times(CourseAssistantServiceImpl.MAX_ATTEMPTS)).call(any(Prompt.class));
    }

    @Test
    void chat_whenFirstCallFails_retriesOnce() {
        when(chatModel.call(any(Prompt.class)))
                .thenThrow(new RuntimeException("400: Failed to parse tool call arguments as JSON"))
                .thenReturn(new ChatResponse(List.of(new Generation(
                        new AssistantMessage("{\"reply\": \"Ok\", \"quickReplies\": [], \"picks\": []}")))));

        assertEquals("Ok", service.chat(USER_ID, request("Java", null)).reply());
        ArgumentCaptor<Prompt> captor = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel, times(2)).call(captor.capture());
        // Lần thử lại tăng temperature để model không lặp lại lời gọi tool lỗi
        assertNotEquals(CourseAssistantServiceImpl.RETRY_TEMPERATURE,
                captor.getAllValues().get(0).getOptions().getTemperature());
        assertEquals(CourseAssistantServiceImpl.RETRY_TEMPERATURE,
                captor.getAllValues().get(1).getOptions().getTemperature());
    }

    @Test
    void stripLeakedFields_cutsQuickRepliesCopiedIntoText() {
        assertEquals("Bạn thử khóa Python nhé.", CourseAssistantServiceImpl.stripLeakedFields(
                "Bạn thử khóa Python nhé.\n\nquickReplies: [\"Đăng ký\"]"));
        assertEquals("Không có khóa SQL mới.", CourseAssistantServiceImpl.stripLeakedFields(
                "Không có khóa SQL mới.\n\n**Gợi ý trả lời nhanh:**\n- \"Xem khóa trả phí\""));
        assertEquals("Khóa này hợp người mới.", CourseAssistantServiceImpl.stripLeakedFields(
                "Khóa này hợp người mới.\nKhóa đã hiện thẻ: 1. Java cơ bản"));
        assertEquals("Chào bạn", CourseAssistantServiceImpl.stripLeakedFields("  Chào bạn  "));
        assertEquals("Đây là khóa Python miễn phí.", CourseAssistantServiceImpl.stripLeakedFields(
                "reply: \"Đây là khóa Python miễn phí.\""));
    }

    @Test
    void chat_whenReplyBlank_throwsAiUnavailable() {
        reply("{\"reply\": \"  \", \"quickReplies\": [], \"picks\": []}");

        assertAiUnavailable();
    }

    @Test
    void chat_whenModelAnswersInPlainText_formatsItWithJsonModeCallWithoutTools() {
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(textResponse("Bạn thử khóa Python cho người mới nhé.\nquickReplies: [\"Đăng ký\"]"))
                .thenReturn(textResponse("""
                        {"reply": "Bạn thử khóa Python cho người mới nhé.", "quickReplies": ["Đăng ký"],
                         "picks": [{"courseId": 5, "reason": "Hợp người mới"}]}
                        """));
        when(courseRepository.findRecommendable(anyCollection(), eq(USER_ID))).thenReturn(List.of(course(5L)));

        CourseAssistantChatResponse result = service.chat(USER_ID, request("Gợi ý khóa Python", null));

        assertEquals("Bạn thử khóa Python cho người mới nhé.", result.reply());
        assertEquals(List.of("Đăng ký"), result.quickReplies());
        assertEquals(List.of(5L), result.courses().stream().map(CourseAssistantChatResponse.CourseCard::id).toList());

        ArgumentCaptor<Prompt> captor = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel, times(2)).call(captor.capture());
        Prompt format = captor.getAllValues().get(1);
        OpenAiChatOptions options = (OpenAiChatOptions) format.getOptions();
        // Lượt chuyển đổi: không tool, có schema JSON ở cấp API
        assertTrue(options.getToolCallbacks() == null || options.getToolCallbacks().isEmpty());
        assertNotNull(options.getOutputSchema());
        // Groq từ chối "format" trên kiểu số (vd int64 của Long)
        assertFalse(options.getOutputSchema().contains("\"format\""));
        assertTrue(format.getInstructions().getLast().getText().contains("Bạn thử khóa Python cho người mới nhé."));
    }

    @Test
    void chat_whenPlainTextCannotBeFormatted_usesStrippedText() {
        reply("Mình chỉ hỗ trợ tìm khóa học thôi nhé!\n\nquickReplies: [\"Tìm khóa Java\"]");

        CourseAssistantChatResponse result = service.chat(USER_ID, request("Thời tiết thế nào?", null));

        assertEquals("Mình chỉ hỗ trợ tìm khóa học thôi nhé!", result.reply());
        assertTrue(result.quickReplies().isEmpty());
        assertTrue(result.courses().isEmpty());
    }

    private static ChatResponse textResponse(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    @Test
    void cleanQuickReplies_handlesNullTrimAndLimits() {
        assertEquals(List.of(), CourseAssistantServiceImpl.cleanQuickReplies(null));
        assertEquals(List.of("a", "b", "c", "d"), CourseAssistantServiceImpl.cleanQuickReplies(
                java.util.Arrays.asList(" a ", null, "b", "x".repeat(61), "c", "d", "e")));
    }

    // ---------- starter ----------

    @Test
    void starter_putsEnrolledCategoriesFirst_dedupes_maxFourChips() {
        Enrollment enrollment = Enrollment.builder().courseId(course(1L)).status(EnrollmentStatus.ACTIVE).build();
        when(enrollmentRepository.findWithCourseByUser(USER_ID, EnrollmentStatus.ACTIVE)).thenReturn(List.of(enrollment));
        when(courseRepository.findPublishedCategoryTitles()).thenReturn(List.of("Data", "Lập trình", "Thiết kế"));

        CourseAssistantStarterResponse result = service.starter(USER_ID);

        assertEquals(CourseAssistantServiceImpl.GREETING, result.greeting());
        assertEquals(List.of("Gợi ý khóa học cho mình", "Tìm khóa miễn phí", "Khóa Lập trình", "Khóa Data"),
                result.quickReplies());
    }

    @Test
    void starter_withNoCategories_returnsDefaultChips() {
        when(courseRepository.findPublishedCategoryTitles()).thenReturn(List.of());

        assertEquals(CourseAssistantServiceImpl.DEFAULT_QUICK_REPLIES, service.starter(USER_ID).quickReplies());
    }

    // ---------- helpers ----------

    private void reply(String content) {
        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(new Generation(new AssistantMessage(content)))));
    }

    private Prompt sentPrompt() {
        ArgumentCaptor<Prompt> captor = ArgumentCaptor.forClass(Prompt.class);
        verify(chatModel).call(captor.capture());
        return captor.getValue();
    }

    private void assertAiUnavailable() {
        AppException e = assertThrows(AppException.class, () -> service.chat(USER_ID, request("Java", null)));
        assertEquals(ErrorCode.COURSE_ASSISTANT_AI_UNAVAILABLE, e.getErrorCode());
    }

    private static CourseAssistantChatRequest request(String message, List<ChatTurn> history) {
        return new CourseAssistantChatRequest(message, history);
    }

    private static Course course(Long id) {
        return Course.builder()
                .id(id)
                .slug("khoa-" + id)
                .title("Khóa " + id)
                .price(BigDecimal.ZERO)
                .durationHours(10)
                .courseLevel(CourseLevel.BEGINNER)
                .category(Category.builder().id(3L).title("Lập trình").build())
                .teacher(User.builder().fullName("Thầy A").build())
                .build();
    }
}
