package vn.elearning.backend_elearing.community.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.community.dto.request.CreateCommentRequest;
import vn.elearning.backend_elearing.community.dto.request.UpdateCommentRequest;
import vn.elearning.backend_elearing.community.dto.response.CommentResponse;
import vn.elearning.backend_elearing.community.enums.TargetType;
import vn.elearning.backend_elearing.community.service.CommentService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CommentControllerTest {
    private CommentService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(CommentService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new CommentController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        authenticate("42");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createsCommentUsingJwtSubjectInsteadOfClientUserId() throws Exception {
        CreateCommentRequest request = new CreateCommentRequest(11L, TargetType.POST, null, "Comment content");
        when(service.createComment(request, 42L)).thenReturn(commentResponse());

        mockMvc.perform(post("/api/v1/comments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetId\":11,\"targetType\":\"POST\",\"content\":\"Comment content\",\"userId\":99}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.fullName").value("Student"));

        verify(service).createComment(request, 42L);
    }

    @Test
    void createsReplyUsingParentIdFromRequest() throws Exception {
        CreateCommentRequest request = new CreateCommentRequest(11L, TargetType.POST, 5L, "Reply content");
        when(service.createComment(request, 42L)).thenReturn(commentResponse());

        mockMvc.perform(post("/api/v1/comments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetId\":11,\"targetType\":\"POST\",\"parentId\":5,\"content\":\"Reply content\"}"))
                .andExpect(status().isCreated());

        verify(service).createComment(request, 42L);
    }

    @Test
    void listsCommentsForPost() throws Exception {
        SecurityContextHolder.clearContext();
        when(service.getCommentsByPostId(11L)).thenReturn(List.of(commentResponse()));

        mockMvc.perform(get("/api/v1/comments/posts/11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(5));

        verify(service).getCommentsByPostId(11L);
    }

    @Test
    void listsCommentsForLesson() throws Exception {
        SecurityContextHolder.clearContext();
        when(service.getCommentsByLessonId(21L)).thenReturn(List.of(commentResponse()));

        mockMvc.perform(get("/api/v1/comments/lessons/21"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(5));

        verify(service).getCommentsByLessonId(21L);
    }

    @Test
    void listsDirectRepliesForParent() throws Exception {
        SecurityContextHolder.clearContext();
        when(service.getCommentsByParentId(5L)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/comments/5/replies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());

        verify(service).getCommentsByParentId(5L);
    }

    @Test
    void updatesCommentUsingJwtSubjectAndPathId() throws Exception {
        UpdateCommentRequest request = new UpdateCommentRequest("Comment content");
        when(service.updateComment(42L, 5L, request)).thenReturn(commentResponse());

        mockMvc.perform(put("/api/v1/comments/5").param("userId", "99")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"Comment content\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(5));

        verify(service).updateComment(42L, 5L, request);
    }

    @Test
    void deletesCommentUsingCurrentServiceSignature() throws Exception {
        mockMvc.perform(delete("/api/v1/comments/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Xóa bình luận thành công"))
                .andExpect(jsonPath("$.data").doesNotExist());

        verify(service).deleteComment(42L, 5L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "invalid"})
    void rejectsInvalidPathIdsBeforeCallingService(String id) throws Exception {
        mockMvc.perform(get("/api/v1/comments/posts/{id}", id)).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/comments/lessons/{id}", id)).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/comments/{id}/replies", id)).andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/comments/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/v1/comments/{id}", id)).andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "null"})
    void rejectsMissingOrMalformedJsonBody(String body) throws Exception {
        mockMvc.perform(post("/api/v1/comments").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/comments/5").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void propagatesCommentNotFoundAndForbiddenFromService() throws Exception {
        UpdateCommentRequest request = new UpdateCommentRequest("Comment content");
        when(service.updateComment(42L, 5L, request))
                .thenThrow(new AppException(ErrorCode.COMMENT_NOT_FOUND))
                .thenThrow(new AppException(ErrorCode.FORBIDDEN));

        mockMvc.perform(put("/api/v1/comments/5").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Comment content\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.COMMENT_NOT_FOUND.getCode()));

        mockMvc.perform(put("/api/v1/comments/5").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Comment content\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.FORBIDDEN.getCode()));
    }

    private CommentResponse commentResponse() {
        return CommentResponse.builder().id(5L).userId(42L).fullName("Student")
                .content("Comment content").createdAt(Instant.parse("2026-11-18T00:00:00Z"))
                .replies(List.of()).build();
    }

    private void authenticate(String subject) {
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "HS512").subject(subject).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
