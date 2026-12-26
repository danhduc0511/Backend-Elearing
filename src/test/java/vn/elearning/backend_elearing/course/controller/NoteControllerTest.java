package vn.elearning.backend_elearing.course.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.course.dto.request.CreateNoteRequest;
import vn.elearning.backend_elearing.course.dto.request.UpdateNoteRequest;
import vn.elearning.backend_elearing.course.dto.response.NoteResponse;
import vn.elearning.backend_elearing.course.enums.NoteTag;
import vn.elearning.backend_elearing.course.service.NoteService;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NoteControllerTest {
    private static final long USER_ID = 21L;
    private static final String URL = "/api/v1/notes";

    private NoteService service;
    private MockMvc mockMvc;

    private final NoteResponse note = new NoteResponse(5L, 13L, "Spring Boot", 77L, "Dependency Injection",
            90, "Nhớ kỹ", NoteTag.TRICKY, Instant.parse("2026-12-26T02:00:00Z"));

    @BeforeEach
    void setUp() {
        service = mock(NoteService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new NoteController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS512").subject(String.valueOf(USER_ID)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void list_passesFiltersForCurrentUser() throws Exception {
        when(service.getMine(USER_ID, 13L, 2)).thenReturn(List.of(note));

        mockMvc.perform(get(URL + "?courseId=13&limit=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].lessonTitle").value("Dependency Injection"))
                .andExpect(jsonPath("$.data[0].tag").value("TRICKY"));
    }

    @Test
    void list_filtersAreOptional() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isOk());
        verify(service).getMine(USER_ID, null, null);
    }

    @Test
    void list_invalidFilters_returns400() throws Exception {
        for (String query : List.of("limit=0", "limit=101", "courseId=0", "courseId=abc")) {
            mockMvc.perform(get(URL + "?" + query)).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void create_returns201() throws Exception {
        when(service.create(USER_ID, new CreateNoteRequest(77L, 90, "Nhớ kỹ", NoteTag.TRICKY))).thenReturn(note);

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lessonId\":77,\"videoTimestamp\":90,\"content\":\"Nhớ kỹ\",\"tag\":\"TRICKY\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.data.id").value(5));
    }

    @Test
    void create_invalidBody_returns400() throws Exception {
        for (String body : List.of(
                "{\"videoTimestamp\":0,\"content\":\"a\",\"tag\":\"TRICKY\"}",
                "{\"lessonId\":77,\"content\":\"a\",\"tag\":\"TRICKY\"}",
                "{\"lessonId\":77,\"videoTimestamp\":-1,\"content\":\"a\",\"tag\":\"TRICKY\"}",
                "{\"lessonId\":77,\"videoTimestamp\":0,\"content\":\"  \",\"tag\":\"TRICKY\"}",
                "{\"lessonId\":77,\"videoTimestamp\":0,\"content\":\"" + "a".repeat(2001) + "\",\"tag\":\"TRICKY\"}",
                "{\"lessonId\":77,\"videoTimestamp\":0,\"content\":\"a\"}",
                "{\"lessonId\":77,\"videoTimestamp\":0,\"content\":\"a\",\"tag\":\"KHAC\"}")) {
            mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void update_noteOfAnotherUser_returns404() throws Exception {
        when(service.update(eq(USER_ID), eq(5L), any(UpdateNoteRequest.class)))
                .thenThrow(new AppException(ErrorCode.NOTE_NOT_FOUND));

        mockMvc.perform(put(URL + "/5").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"a\",\"tag\":\"TRICKY\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(8600));
    }

    @Test
    void delete_callsServiceForCurrentUser() throws Exception {
        mockMvc.perform(delete(URL + "/5")).andExpect(status().isOk());
        verify(service).delete(USER_ID, 5L);
    }
}
