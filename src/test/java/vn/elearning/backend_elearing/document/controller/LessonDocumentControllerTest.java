package vn.elearning.backend_elearing.document.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.document.dto.request.UpdateLessonDocumentRequest;
import vn.elearning.backend_elearing.document.dto.response.DocumentDownloadResponse;
import vn.elearning.backend_elearing.document.dto.response.LessonDocumentResponse;
import vn.elearning.backend_elearing.document.enums.DocumentFileType;
import vn.elearning.backend_elearing.document.service.LessonDocumentService;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LessonDocumentControllerTest {
    private LessonDocumentService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(LessonDocumentService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new LessonDocumentController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "HS512").subject("5").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void uploadsMultipartDocument() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[]{1});
        when(service.uploadDocument(eq(7L), any(), eq("Slide"), eq("Mô tả"), eq(5L)))
                .thenReturn(LessonDocumentResponse.builder().id(100L).title("Slide").fileType(DocumentFileType.PDF).build());

        mockMvc.perform(multipart("/api/v1/lessons/7/documents")
                        .file(file)
                        .param("title", "Slide")
                        .param("description", "Mô tả"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.data.id").value(100))
                .andExpect(jsonPath("$.data.fileType").value("PDF"));
    }

    @Test
    void getsLessonDocuments() throws Exception {
        when(service.getLessonDocuments(7L, 5L))
                .thenReturn(List.of(LessonDocumentResponse.builder().id(1L).title("A").build()));

        mockMvc.perform(get("/api/v1/lessons/7/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("A"));
    }

    @Test
    void mapsAccessDeniedToForbidden() throws Exception {
        when(service.getLessonDocuments(7L, 5L)).thenThrow(new AppException(ErrorCode.LESSON_DOCUMENT_ACCESS_DENIED));

        mockMvc.perform(get("/api/v1/lessons/7/documents"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(7001));
    }

    @Test
    void updatesDocument() throws Exception {
        when(service.updateDocument(100L, new UpdateLessonDocumentRequest("Mới", null), 5L))
                .thenReturn(LessonDocumentResponse.builder().id(100L).title("Mới").build());

        mockMvc.perform(patch("/api/v1/lesson-documents/100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Mới\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Mới"));
    }

    @Test
    void rejectsBlankTitleOnUpdate() throws Exception {
        mockMvc.perform(patch("/api/v1/lesson-documents/100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void getsMyDocumentsWithFilters() throws Exception {
        when(service.getMyDocuments(5L, 3L, null, DocumentFileType.ZIP, "src", 1, 10))
                .thenReturn(PageResponse.<LessonDocumentResponse>builder().content(List.of()).page(1).size(10).build());

        mockMvc.perform(get("/api/v1/lesson-documents/me")
                        .param("courseId", "3")
                        .param("fileType", "ZIP")
                        .param("keyword", "src"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1));

        verify(service).getMyDocuments(5L, 3L, null, DocumentFileType.ZIP, "src", 1, 10);
    }

    @Test
    void downloadsDocument() throws Exception {
        when(service.downloadDocument(100L, 5L)).thenReturn(new DocumentDownloadResponse("https://x/a.pdf", "a.pdf"));

        mockMvc.perform(post("/api/v1/lesson-documents/100/download"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fileName").value("a.pdf"));
    }

    @Test
    void deletesDocument() throws Exception {
        mockMvc.perform(delete("/api/v1/lesson-documents/100"))
                .andExpect(status().isOk());

        verify(service).deleteDocument(100L, 5L);
    }
}
