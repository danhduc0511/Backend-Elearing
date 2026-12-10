package vn.elearning.backend_elearing.course.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.course.dto.response.CourseReviewResponse;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.ReviewAction;
import vn.elearning.backend_elearing.course.service.CourseReviewService;
import vn.elearning.backend_elearing.course.service.CourseService;

import java.time.Instant;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CourseReviewEndpointsTest {

    private static final long TEACHER_ID = 5L;

    private CourseReviewService reviewService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        reviewService = mock(CourseReviewService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new CourseController(mock(CourseService.class), reviewService))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS512").subject(String.valueOf(TEACHER_ID)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void submit_returnsSubmitStep() throws Exception {
        when(reviewService.submitForReview(10L, TEACHER_ID)).thenReturn(new CourseReviewResponse(
                1L, 10L, CourseStaus.PENDING, ReviewAction.SUBMIT, null, TEACHER_ID, "Giang Vien A",
                Instant.parse("2026-12-09T02:00:00Z")));

        mockMvc.perform(post("/api/v1/courses/10/submit-review"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Gửi duyệt khóa học thành công"))
                .andExpect(jsonPath("$.data.courseId").value(10))
                .andExpect(jsonPath("$.data.courseStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.action").value("SUBMIT"))
                .andExpect(jsonPath("$.data.actorName").value("Giang Vien A"));
    }

    @Test
    void submit_mapsWrongStatusTo409() throws Exception {
        when(reviewService.submitForReview(10L, TEACHER_ID))
                .thenThrow(new AppException(ErrorCode.COURSE_REVIEW_INVALID_STATUS));

        mockMvc.perform(post("/api/v1/courses/10/submit-review"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(2007));
    }

    @Test
    void submit_mapsNoLessonTo400() throws Exception {
        when(reviewService.submitForReview(10L, TEACHER_ID))
                .thenThrow(new AppException(ErrorCode.COURSE_REVIEW_NO_LESSON));

        mockMvc.perform(post("/api/v1/courses/10/submit-review"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(2008));
    }

    @Test
    void submit_mapsNotOwnerTo403() throws Exception {
        when(reviewService.submitForReview(10L, TEACHER_ID)).thenThrow(new AppException(ErrorCode.FORBIDDEN));

        mockMvc.perform(post("/api/v1/courses/10/submit-review"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1004));
    }

    @Test
    void latest_returnsRejectReason() throws Exception {
        when(reviewService.getLatestReview(10L, TEACHER_ID)).thenReturn(new CourseReviewResponse(
                3L, 10L, CourseStaus.DRAFT, ReviewAction.REJECT, "Thiếu mô tả", 1L, "Quan Tri",
                Instant.parse("2026-12-09T03:00:00Z")));

        mockMvc.perform(get("/api/v1/courses/10/reviews/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Lấy kết quả duyệt gần nhất thành công"))
                .andExpect(jsonPath("$.data.action").value("REJECT"))
                .andExpect(jsonPath("$.data.reason").value("Thiếu mô tả"))
                .andExpect(jsonPath("$.data.courseStatus").value("DRAFT"));
    }

    @Test
    void latest_returnsNullDataWhenNeverSubmitted() throws Exception {
        when(reviewService.getLatestReview(10L, TEACHER_ID)).thenReturn(null);

        mockMvc.perform(get("/api/v1/courses/10/reviews/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void latest_courseNotFound() throws Exception {
        when(reviewService.getLatestReview(10L, TEACHER_ID)).thenThrow(new AppException(ErrorCode.COURSE_NOT_FOUND));

        mockMvc.perform(get("/api/v1/courses/10/reviews/latest"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(2002));
    }
}
