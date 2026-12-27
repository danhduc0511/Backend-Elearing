package vn.elearning.backend_elearing.community.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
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
import vn.elearning.backend_elearing.community.dto.request.CreatePostRequest;
import vn.elearning.backend_elearing.community.dto.request.UpdatePostRequest;
import vn.elearning.backend_elearing.community.dto.response.PostResponse;
import vn.elearning.backend_elearing.community.service.PostService;

import java.util.List;

import static org.mockito.Mockito.doThrow;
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

class PostControllerTest {
    private PostService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(PostService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new PostController(service))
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
    void createsPostUsingJwtSubjectAndReturnsCreated() throws Exception {
        CreatePostRequest request = new CreatePostRequest(
                "Java", "Post content", null, false, List.of(2L), List.of(7L));
        when(service.createPost(request, 42L)).thenReturn(postResponse());

        mockMvc.perform(post("/api/v1/posts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Java","content":"Post content","isPinned":false,
                                 "hashtags":[2],"courses":[7],"userId":99}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.message").value("Tạo bài viết thành công"))
                .andExpect(jsonPath("$.data.id").value(11))
                .andExpect(jsonPath("$.data.userId").value(42));

        verify(service).createPost(request, 42L);
    }

    @Test
    void listsCoursePostsWithDefaultPagination() throws Exception {
        SecurityContextHolder.clearContext();
        when(service.getPostsByCourseId(7L, null, 1, 10, "createdAt", "desc"))
                .thenReturn(new PageResponse<>(List.of(postResponse()), 1, 10, 1, 1));

        mockMvc.perform(get("/api/v1/posts/courses/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.content[0].id").value(11))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(10))
                .andExpect(jsonPath("$.data.totalElements").value(1));

        verify(service).getPostsByCourseId(7L, null, 1, 10, "createdAt", "desc");
    }

    @Test
    void forwardsExplicitPaginationAndSorting() throws Exception {
        when(service.getPostsByCourseId(7L, 42L, 2, 5, "isPinned", "asc"))
                .thenReturn(new PageResponse<>(List.of(), 2, 5, 5, 1));

        mockMvc.perform(get("/api/v1/posts/courses/7")
                        .param("page", "2").param("size", "5")
                        .param("sortBy", "isPinned").param("direction", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.content").isEmpty());

        verify(service).getPostsByCourseId(7L, 42L, 2, 5, "isPinned", "asc");
    }

    @Test
    void updatesPostUsingPathId() throws Exception {
        UpdatePostRequest request = new UpdatePostRequest(
                "Java", "Post content", null, false, List.of(2L), List.of(7L));
        when(service.updatePost(42L, 11L, request)).thenReturn(postResponse());

        mockMvc.perform(put("/api/v1/posts/11")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Java","content":"Post content","pinned":false,
                                 "hashtags":[2],"courses":[7]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Cập nhật bài viết thành công"))
                .andExpect(jsonPath("$.data.id").value(11))
                .andExpect(jsonPath("$.data.isPinned").value(false));

        verify(service).updatePost(42L, 11L, request);
    }

    @Test
    void deletesPostAndReturnsSuccessWithoutData() throws Exception {
        mockMvc.perform(delete("/api/v1/posts/11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Xóa bài viết thành công"))
                .andExpect(jsonPath("$.data").doesNotExist());

        verify(service).deletePost(42L, 11L);
    }

    @Test
    void listsMyPostsUsingJwtSubject() throws Exception {
        when(service.getMyPosts(42L, 1, 10, "createdAt", "desc"))
                .thenReturn(new PageResponse<>(List.of(postResponse()), 1, 10, 1, 1));

        mockMvc.perform(get("/api/v1/posts/me").param("userId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].userId").value(42))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(10));

        verify(service).getMyPosts(42L, 1, 10, "createdAt", "desc");
    }

    @Test
    void listsSavedPostsOfJwtUser() throws Exception {
        when(service.getSavedPosts(42L, 2, 5))
                .thenReturn(new PageResponse<>(List.of(postResponse()), 2, 5, 6, 2));

        mockMvc.perform(get("/api/v1/posts/saved")
                        .param("page", "2").param("size", "5").param("userId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(11))
                .andExpect(jsonPath("$.data.totalElements").value(6));

        verify(service).getSavedPosts(42L, 2, 5);
    }

    @ParameterizedTest
    @CsvSource({"0,10", "1,0", "1,51"})
    void rejectsInvalidSavedPostsPaging(String page, String size) throws Exception {
        mockMvc.perform(get("/api/v1/posts/saved").param("page", page).param("size", size))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void listsMyPostsWithRequestedPageAndSort() throws Exception {
        when(service.getMyPosts(42L, 2, 5, "id", "asc"))
                .thenReturn(new PageResponse<>(List.of(postResponse()), 2, 5, 6, 2));

        mockMvc.perform(get("/api/v1/posts/me")
                        .param("page", "2").param("size", "5")
                        .param("sortBy", "id").param("direction", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].userId").value(42))
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.totalPages").value(2));

        verify(service).getMyPosts(42L, 2, 5, "id", "asc");
    }

    @Test
    void listsPostsByUserFromPath() throws Exception {
        SecurityContextHolder.clearContext();
        when(service.getPostsByUserId(42L, null, 1, 10, "createdAt", "desc"))
                .thenReturn(new PageResponse<>(List.of(postResponse()), 1, 10, 1, 1));

        mockMvc.perform(get("/api/v1/posts/users/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(11));

        verify(service).getPostsByUserId(42L, null, 1, 10, "createdAt", "desc");
    }

    @Test
    void listsPostsByUserWithRequestedPageAndSort() throws Exception {
        when(service.getPostsByUserId(42L, 42L, 2, 5, "id", "asc"))
                .thenReturn(new PageResponse<>(List.of(postResponse()), 2, 5, 6, 2));

        mockMvc.perform(get("/api/v1/posts/users/42")
                        .param("page", "2").param("size", "5")
                        .param("sortBy", "id").param("direction", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(11));

        verify(service).getPostsByUserId(42L, 42L, 2, 5, "id", "asc");
    }

    @Test
    void rejectsWritesAndMyPostsWithoutJwt() throws Exception {
        SecurityContextHolder.clearContext();

        mockMvc.perform(post("/api/v1/posts")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/v1/posts/11")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/posts/11"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/posts/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHENTICATED.getCode()));
        mockMvc.perform(get("/api/v1/posts/saved"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "9223372036854775808", "0", "-1"})
    void rejectsInvalidJwtSubject(String subject) throws Exception {
        authenticate(subject);

        mockMvc.perform(get("/api/v1/posts/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHENTICATED.getCode()));

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "null"})
    void rejectsMissingOrMalformedRequestBody(String body) throws Exception {
        mockMvc.perform(post("/api/v1/posts")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/posts/11")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "invalid"})
    void rejectsInvalidIdsBeforeCallingService(String id) throws Exception {
        mockMvc.perform(put("/api/v1/posts/{postId}", id)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/v1/posts/{postId}", id))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/posts/courses/{courseId}", id))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/posts/users/{userId}", id))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @CsvSource({"0,10", "-1,10", "1,0", "1,-1", "invalid,10"})
    void rejectsInvalidPagination(String page, String size) throws Exception {
        mockMvc.perform(get("/api/v1/posts/courses/7")
                        .param("page", page).param("size", size))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void propagatesPostNotFoundFromService() throws Exception {
        UpdatePostRequest request = new UpdatePostRequest(null, null, null, null, null, null);
        when(service.updatePost(42L, 11L, request)).thenThrow(new AppException(ErrorCode.POST_NOT_FOUND));
        doThrow(new AppException(ErrorCode.POST_NOT_FOUND)).when(service).deletePost(42L, 11L);

        mockMvc.perform(put("/api/v1/posts/11")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.POST_NOT_FOUND.getCode()));
        mockMvc.perform(delete("/api/v1/posts/11"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.POST_NOT_FOUND.getCode()));
    }

    private PostResponse postResponse() {
        return PostResponse.builder().id(11L).userId(42L).fullName("Student")
                .title("Java").content("Post content").isPinned(false)
                .hashtags(List.of()).courseId(List.of(7L)).build();
    }

    private void authenticate(String subject) {
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "HS512").subject(subject).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
