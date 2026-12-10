package vn.elearning.backend_elearing.admin.controller;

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
import vn.elearning.backend_elearing.admin.dto.response.AdminCourseApprovalResponse;
import vn.elearning.backend_elearing.admin.service.AdminCourseReviewService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.course.dto.response.CourseReviewResponse;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.ReviewAction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminCourseControllerTest {

    private static final String BASE = "/api/v1/admin/courses";
    private static final long ADMIN_ID = 99L;
    private static final Instant AT = Instant.parse("2026-12-09T03:00:00Z");

    private AdminCourseReviewService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(AdminCourseReviewService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminCourseController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS512").subject(String.valueOf(ADMIN_ID)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private static CourseReviewResponse review(CourseStaus status, ReviewAction action, String reason) {
        return new CourseReviewResponse(3L, 10L, status, action, reason, ADMIN_ID, "Quan Tri", AT);
    }

    @Test
    void approvals_usesDefaults() throws Exception {
        AdminCourseApprovalResponse row = new AdminCourseApprovalResponse(10L, "Java", "java-1", null,
                BigDecimal.ZERO, CourseLevel.BEGINNER, CourseStaus.PENDING, "Lap trinh", 5L, "Giang Vien A",
                "gv@x.vn", 4L, AT, AT);
        when(service.getApprovals(null, 1, 10)).thenReturn(new PageResponse<>(List.of(row), 1, 10, 1, 1));

        mockMvc.perform(get(BASE + "/approvals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Lấy danh sách khóa học cần duyệt thành công"))
                .andExpect(jsonPath("$.data.content[0].id").value(10))
                .andExpect(jsonPath("$.data.content[0].status").value("PENDING"))
                .andExpect(jsonPath("$.data.content[0].teacherName").value("Giang Vien A"))
                .andExpect(jsonPath("$.data.content[0].lessonCount").value(4))
                .andExpect(jsonPath("$.data.content[0].submittedAt").exists())
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void approvals_passesStatusAndPaging() throws Exception {
        when(service.getApprovals(CourseStaus.PUBLISHED, 2, 20)).thenReturn(new PageResponse<>(List.of(), 2, 20, 0, 0));

        mockMvc.perform(get(BASE + "/approvals").param("status", "PUBLISHED").param("page", "2").param("size", "20"))
                .andExpect(status().isOk());
        verify(service).getApprovals(CourseStaus.PUBLISHED, 2, 20);
    }

    @Test
    void approvals_invalidStatusIs400() throws Exception {
        mockMvc.perform(get(BASE + "/approvals").param("status", "OPEN"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void approve_passesAdminId() throws Exception {
        when(service.approve(ADMIN_ID, 10L)).thenReturn(review(CourseStaus.PUBLISHED, ReviewAction.APPROVE, null));

        mockMvc.perform(post(BASE + "/10/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Duyệt khóa học thành công"))
                .andExpect(jsonPath("$.data.courseStatus").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.action").value("APPROVE"));
    }

    @Test
    void approve_notPendingIs409() throws Exception {
        when(service.approve(ADMIN_ID, 10L)).thenThrow(new AppException(ErrorCode.ADMIN_COURSE_NOT_PENDING));

        mockMvc.perform(post(BASE + "/10/approve"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(9002));
    }

    @Test
    void reject_passesReason() throws Exception {
        when(service.reject(ADMIN_ID, 10L, "Thiếu mô tả"))
                .thenReturn(review(CourseStaus.DRAFT, ReviewAction.REJECT, "Thiếu mô tả"));

        mockMvc.perform(post(BASE + "/10/reject").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Thiếu mô tả\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Từ chối khóa học thành công"))
                .andExpect(jsonPath("$.data.courseStatus").value("DRAFT"))
                .andExpect(jsonPath("$.data.reason").value("Thiếu mô tả"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"reason\":\"   \"}"})
    void reject_requiresReason(String body) throws Exception {
        mockMvc.perform(post(BASE + "/10/reject").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verify(service, never()).reject(any(), any(), any());
    }

    @Test
    void reject_tooLongReasonIs400() throws Exception {
        String body = "{\"reason\":\"" + "a".repeat(1001) + "\"}";
        mockMvc.perform(post(BASE + "/10/reject").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verify(service, never()).reject(any(), any(), any());
    }

    @Test
    void reviews_returnsHistory() throws Exception {
        when(service.getReviews(10L)).thenReturn(List.of(
                review(CourseStaus.DRAFT, ReviewAction.REJECT, "Thiếu mô tả"),
                review(CourseStaus.DRAFT, ReviewAction.SUBMIT, null)));

        mockMvc.perform(get(BASE + "/10/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Lấy lịch sử duyệt khóa học thành công"))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].action").value("REJECT"))
                .andExpect(jsonPath("$.data[1].action").value("SUBMIT"));
    }

    @Test
    void reviews_courseNotFoundIs404() throws Exception {
        when(service.getReviews(10L)).thenThrow(new AppException(ErrorCode.COURSE_NOT_FOUND));

        mockMvc.perform(get(BASE + "/10/reviews"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(2002));
    }
}
