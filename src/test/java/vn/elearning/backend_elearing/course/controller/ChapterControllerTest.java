package vn.elearning.backend_elearing.course.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.course.dto.request.UpdateChapterRequest;
import vn.elearning.backend_elearing.course.dto.response.UpdateChapterResponse;
import vn.elearning.backend_elearing.course.service.ChapterService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ChapterControllerTest {

    private ChapterService chapterService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        chapterService = mock(ChapterService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ChapterController(chapterService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void updatesChapterUsingOnlyRequest() throws Exception {
        when(chapterService.updateChapter(any()))
                .thenReturn(UpdateChapterResponse.builder()
                        .id(11L).title("New title").description("Old description").build());

        mockMvc.perform(patch("/api/v1/chapters")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"chapterId": 11, "title": "New title"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(11))
                .andExpect(jsonPath("$.data.title").value("New title"));

        verify(chapterService).updateChapter(new UpdateChapterRequest(11L, "New title", null));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"chapterId\": 0}",
            "{\"chapterId\": -1}",
            "{\"chapterId\": 11, \"title\": \"\"}",
            "{\"chapterId\": 11, \"title\": \"   \"}"
    })
    void rejectsInvalidRequestBeforeCallingService(String body) throws Exception {
        mockMvc.perform(patch("/api/v1/chapters")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(chapterService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"title", "description"})
    void rejectsFieldsLongerThan255Characters(String field) throws Exception {
        String body = "{\"chapterId\":11,\"" + field + "\":\"" + "a".repeat(256) + "\"}";

        mockMvc.perform(patch("/api/v1/chapters")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(chapterService);
    }

    @Test
    void returnsNotFoundForMissingChapter() throws Exception {
        when(chapterService.updateChapter(any()))
                .thenThrow(new AppException(ErrorCode.CHAPTER_NOT_FOUND));

        mockMvc.perform(patch("/api/v1/chapters")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"chapterId\":11}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(2003));
    }

    @Test
    void returnsUnauthorizedWhenServiceRejectsCaller() throws Exception {
        when(chapterService.updateChapter(any()))
                .thenThrow(new AppException(ErrorCode.UNAUTHENTICATED));

        mockMvc.perform(patch("/api/v1/chapters")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"chapterId\":11}"))
                .andExpect(status().isUnauthorized());
    }
}
