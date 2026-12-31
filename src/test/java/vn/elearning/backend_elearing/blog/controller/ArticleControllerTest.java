package vn.elearning.backend_elearing.blog.controller;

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
import vn.elearning.backend_elearing.blog.dto.request.CreateArticleRequest;
import vn.elearning.backend_elearing.blog.dto.request.UpdateArticleStatusRequest;
import vn.elearning.backend_elearing.blog.dto.response.ArticleResponse;
import vn.elearning.backend_elearing.blog.dto.response.ArticleStatsResponse;
import vn.elearning.backend_elearing.blog.enums.ArticleStatus;
import vn.elearning.backend_elearing.blog.enums.ArticleType;
import vn.elearning.backend_elearing.blog.service.ArticleService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ArticleControllerTest {
    private ArticleService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(ArticleService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ArticleController(service))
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
    void createsArticleUsingJwtSubject() throws Exception {
        when(service.createArticle(any(CreateArticleRequest.class), eq(5L))).thenReturn(ArticleResponse.builder()
                .id(100L).title("Kafka là gì?").status(ArticleStatus.PUBLISHED).tags(List.of("kafka")).build());

        mockMvc.perform(post("/api/v1/articles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Kafka là gì?","content":"Nội dung","articleType":"GUIDE",
                                 "categoryId":12,"tags":["kafka"],"publish":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.data.id").value(100))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        verify(service).createArticle(CreateArticleRequest.builder()
                .title("Kafka là gì?").content("Nội dung").articleType(ArticleType.GUIDE).categoryId(12L)
                .tags(List.of("kafka")).publish(true).build(), 5L);
    }

    @Test
    void rejectsArticleWithoutRequiredFields() throws Exception {
        mockMvc.perform(post("/api/v1/articles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void updatesStatus() throws Exception {
        UpdateArticleStatusRequest request = new UpdateArticleStatusRequest(ArticleStatus.ARCHIVED);
        when(service.updateStatus(100L, request, 5L))
                .thenReturn(ArticleResponse.builder().id(100L).status(ArticleStatus.ARCHIVED).build());

        mockMvc.perform(patch("/api/v1/articles/100/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ARCHIVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"));
    }

    @Test
    void mapsInvalidTransitionToConflict() throws Exception {
        when(service.updateStatus(eq(100L), any(), eq(5L)))
                .thenThrow(new AppException(ErrorCode.ARTICLE_INVALID_STATUS_TRANSITION));

        mockMvc.perform(patch("/api/v1/articles/100/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ARCHIVED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(6001));
    }

    @Test
    void getsMyArticlesWithFilters() throws Exception {
        when(service.getMyArticles(5L, ArticleStatus.DRAFT, "kafka", 1, 10))
                .thenReturn(PageResponse.<ArticleResponse>builder().content(List.of()).page(1).size(10).build());

        mockMvc.perform(get("/api/v1/articles/me")
                        .param("status", "DRAFT")
                        .param("keyword", "kafka"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1));

        verify(service).getMyArticles(5L, ArticleStatus.DRAFT, "kafka", 1, 10);
    }

    @Test
    void getsMyStats() throws Exception {
        when(service.getMyStats(5L)).thenReturn(new ArticleStatsResponse(6, 4, 1, 1));

        mockMvc.perform(get("/api/v1/articles/me/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(6))
                .andExpect(jsonPath("$.data.draft").value(1));
    }

    @Test
    void getsPublishedArticlesWithFilters() throws Exception {
        when(service.getPublishedArticles(null, 12L, ArticleType.GUIDE, "kafka", 2, 5))
                .thenReturn(PageResponse.<ArticleResponse>builder().content(List.of()).page(2).size(5).build());

        mockMvc.perform(get("/api/v1/articles")
                        .param("categoryId", "12")
                        .param("type", "GUIDE")
                        .param("tag", "kafka")
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(2));
    }

    @Test
    void acceptsMaxPageSize() throws Exception {
        mockMvc.perform(get("/api/v1/articles").param("size", "100")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/articles/me").param("size", "100")).andExpect(status().isOk());
    }

    @Test
    void rejectsPageSizeOverMax() throws Exception {
        mockMvc.perform(get("/api/v1/articles").param("size", "101")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/articles/me").param("size", "101")).andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void mapsMissingArticleToNotFound() throws Exception {
        when(service.getArticle(100L, 5L)).thenThrow(new AppException(ErrorCode.ARTICLE_NOT_FOUND));

        mockMvc.perform(get("/api/v1/articles/100"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(6000));
    }
}
