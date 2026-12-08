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
import vn.elearning.backend_elearing.admin.dto.response.AdminUserResponse;
import vn.elearning.backend_elearing.admin.service.AdminUserService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminUserControllerTest {

    private static final String BASE = "/api/v1/admin/users";
    private static final long ADMIN_ID = 99L;

    private AdminUserService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(AdminUserService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminUserController(service))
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

    private static AdminUserResponse user(UserRole role, UserStatus status, long courses) {
        return new AdminUserResponse(7L, "Nguyen Van A", "a@x.vn", null, null, role, status, courses,
                Instant.parse("2026-12-05T14:15:07Z"));
    }

    @Test
    void getUsers_usesDefaultsWhenNoParams() throws Exception {
        when(service.getUsers(null, null, null, 1, 10))
                .thenReturn(new PageResponse<>(List.of(user(UserRole.STUDENT, UserStatus.ACTIVE, 2)), 1, 10, 1, 1));

        mockMvc.perform(get(BASE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Lấy danh sách tài khoản thành công"))
                .andExpect(jsonPath("$.data.content[0].id").value(7))
                .andExpect(jsonPath("$.data.content[0].role").value("STUDENT"))
                .andExpect(jsonPath("$.data.content[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.content[0].coursesCount").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void getUsers_passesFilters() throws Exception {
        when(service.getUsers("an", UserRole.TEACHER, UserStatus.INACTIVE, 2, 20))
                .thenReturn(new PageResponse<>(List.of(), 2, 20, 0, 0));

        mockMvc.perform(get(BASE).param("keyword", "an").param("role", "TEACHER")
                        .param("status", "INACTIVE").param("page", "2").param("size", "20"))
                .andExpect(status().isOk());

        verify(service).getUsers("an", UserRole.TEACHER, UserStatus.INACTIVE, 2, 20);
    }

    @Test
    void getUsers_rejectsUnknownRole() throws Exception {
        mockMvc.perform(get(BASE).param("role", "SUPERADMIN"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void updateStatus_passesAdminIdFromJwt() throws Exception {
        when(service.updateStatus(ADMIN_ID, 7L, UserStatus.INACTIVE))
                .thenReturn(user(UserRole.STUDENT, UserStatus.INACTIVE, 0));

        mockMvc.perform(patch(BASE + "/7/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Cập nhật trạng thái tài khoản thành công"))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"status\":null}", "{\"status\":\"BANNED\"}"})
    void updateStatus_rejectsInvalidBody(String body) throws Exception {
        mockMvc.perform(patch(BASE + "/7/status").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void updateStatus_selfReturns9000() throws Exception {
        when(service.updateStatus(ADMIN_ID, ADMIN_ID, UserStatus.INACTIVE))
                .thenThrow(new AppException(ErrorCode.ADMIN_CANNOT_MODIFY_SELF));

        mockMvc.perform(patch(BASE + "/" + ADMIN_ID + "/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(9000));
    }

    @Test
    void updateStatus_userNotFoundReturns404() throws Exception {
        when(service.updateStatus(ADMIN_ID, 404L, UserStatus.ACTIVE))
                .thenThrow(new AppException(ErrorCode.USER_NOT_FOUND));

        mockMvc.perform(patch(BASE + "/404/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(1000));
    }

    @Test
    void updateRole_passesAdminIdFromJwt() throws Exception {
        when(service.updateRole(ADMIN_ID, 7L, UserRole.TEACHER))
                .thenReturn(user(UserRole.TEACHER, UserStatus.ACTIVE, 0));

        mockMvc.perform(patch(BASE + "/7/role").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"TEACHER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Cập nhật vai trò tài khoản thành công"))
                .andExpect(jsonPath("$.data.role").value("TEACHER"));
    }

    @Test
    void updateRole_teacherWithCoursesReturns409() throws Exception {
        when(service.updateRole(ADMIN_ID, 7L, UserRole.STUDENT))
                .thenThrow(new AppException(ErrorCode.ADMIN_TEACHER_HAS_COURSES));

        mockMvc.perform(patch(BASE + "/7/role").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"STUDENT\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(9001));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"role\":\"OWNER\"}"})
    void updateRole_rejectsInvalidBody(String body) throws Exception {
        mockMvc.perform(patch(BASE + "/7/role").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verify(service, never()).updateRole(any(), any(), any());
    }
}
