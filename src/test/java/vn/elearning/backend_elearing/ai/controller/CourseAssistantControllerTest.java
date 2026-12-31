package vn.elearning.backend_elearing.ai.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.ai.dto.request.CourseAssistantChatRequest;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantChatResponse;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantChatResponse.CourseCard;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantStarterResponse;
import vn.elearning.backend_elearing.ai.service.CourseAssistantService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.course.enums.CourseLevel;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CourseAssistantControllerTest {

    private static final String BASE = "/api/v1/ai/course-assistant";

    private CourseAssistantService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(CourseAssistantService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new CourseAssistantController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "HS512").subject("42").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void starter_returnsGreetingAndChipsOfJwtSubject() throws Exception {
        when(service.starter(42L)).thenReturn(new CourseAssistantStarterResponse("Chào bạn", List.of("Tìm khóa miễn phí")));

        mockMvc.perform(get(BASE + "/starter"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.greeting").value("Chào bạn"))
                .andExpect(jsonPath("$.data.quickReplies[0]").value("Tìm khóa miễn phí"));
    }

    @Test
    void chat_passesRequestAndReturnsReplyChipsCards() throws Exception {
        CourseCard card = new CourseCard(5L, "java-co-ban", "Java cơ bản", null, BigDecimal.ZERO,
                CourseLevel.BEGINNER, "Lập trình", "Thầy A", 10, "Hợp người mới");
        when(service.chat(eq(42L), any())).thenReturn(
                new CourseAssistantChatResponse("Bạn thử khóa này nhé", List.of("Nâng cao hơn"), List.of(card)));

        mockMvc.perform(post(BASE + "/chat").contentType(MediaType.APPLICATION_JSON).content("""
                        {"message": "Mình muốn học Java",
                         "history": [{"role": "ASSISTANT", "content": "Hai khóa này nhé",
                                      "courseTitles": ["Java cơ bản", "Spring Boot"]}]}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reply").value("Bạn thử khóa này nhé"))
                .andExpect(jsonPath("$.data.quickReplies[0]").value("Nâng cao hơn"))
                .andExpect(jsonPath("$.data.courses[0].id").value(5))
                .andExpect(jsonPath("$.data.courses[0].level").value("BEGINNER"))
                .andExpect(jsonPath("$.data.courses[0].reason").value("Hợp người mới"));

        verify(service).chat(eq(42L), eq(new CourseAssistantChatRequest("Mình muốn học Java", List.of(
                new CourseAssistantChatRequest.ChatTurn(CourseAssistantChatRequest.ChatRole.ASSISTANT,
                        "Hai khóa này nhé", List.of("Java cơ bản", "Spring Boot"))))));
    }

    static Stream<String> invalidBodies() {
        String turn = "{\"role\":\"USER\",\"content\":\"a\"}";
        return Stream.of(
                "{}",
                "{\"message\": \"   \"}",
                "{\"message\": \"" + "a".repeat(501) + "\"}",
                "{\"message\": \"Java\", \"history\": [" + String.join(",", java.util.Collections.nCopies(11, turn)) + "]}",
                "{\"message\": \"Java\", \"history\": [{\"content\": \"thiếu vai trò\"}]}",
                "{\"message\": \"Java\", \"history\": [{\"role\": \"USER\", \"content\": \"\"}]}",
                "{\"message\": \"Java\", \"history\": [null]}",
                withCourseTitles("\"a\",\"b\",\"c\",\"d\""),
                withCourseTitles("\" \""),
                withCourseTitles("null"),
                withCourseTitles("\"" + "a".repeat(256) + "\""));
    }

    private static String withCourseTitles(String titles) {
        return "{\"message\": \"Java\", \"history\": [{\"role\": \"ASSISTANT\", \"content\": \"a\", \"courseTitles\": ["
                + titles + "]}]}";
    }

    @ParameterizedTest
    @MethodSource("invalidBodies")
    void chat_rejectsInvalidRequest(String body) throws Exception {
        mockMvc.perform(post(BASE + "/chat").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void chat_whenAiUnavailable_returns503() throws Exception {
        when(service.chat(eq(42L), any())).thenThrow(new AppException(ErrorCode.COURSE_ASSISTANT_AI_UNAVAILABLE));

        mockMvc.perform(post(BASE + "/chat").contentType(MediaType.APPLICATION_JSON).content("{\"message\": \"Java\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value(8300));
    }
}
