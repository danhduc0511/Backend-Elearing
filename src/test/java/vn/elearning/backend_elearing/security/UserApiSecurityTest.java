package vn.elearning.backend_elearing.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.elearning.backend_elearing.auth.enums.TokenType;
import vn.elearning.backend_elearing.user.controller.UserController;
import vn.elearning.backend_elearing.user.service.UserService;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Kiểm tra @PreAuthorize("hasRole('ADMIN')") trên API xem danh sách và xóa user,
 * bằng access token thật (HS512) đi qua SecurityConfig.
 */
@WebMvcTest(controllers = UserController.class)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class, AllowAllUserAccessChecker.class})
@TestPropertySource(properties = "jwt.secret=" + UserApiSecurityTest.SECRET)
class UserApiSecurityTest {

    static final String SECRET =
            "test-secret-key-for-user-api-security-test-must-be-at-least-64-bytes-long-0123456789";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    // Lớp main có @EnableJpaAuditing nên slice web cần bean này.
    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @Test
    void admin_canListUsers() throws Exception {
        mockMvc.perform(get("/api/v1/users").header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk());
        verify(userService).getAllUser(anyInt(), anyInt(), anyString(), anyString());
    }

    @Test
    void admin_canDeleteUser() throws Exception {
        mockMvc.perform(delete("/api/v1/users/5").header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk());
        verify(userService).deleteUser(5L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"STUDENT", "TEACHER"})
    void nonAdmin_cannotListUsers(String role) throws Exception {
        mockMvc.perform(get("/api/v1/users").header("Authorization", bearer(role)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1004))
                .andExpect(jsonPath("$.path").value("/api/v1/users"));
        verify(userService, never()).getAllUser(anyInt(), anyInt(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"STUDENT", "TEACHER"})
    void nonAdmin_cannotDeleteUser(String role) throws Exception {
        mockMvc.perform(delete("/api/v1/users/5").header("Authorization", bearer(role)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1004));
        verify(userService, never()).deleteUser(anyLong());
    }

    @Test
    void anonymous_getsUnauthorized() throws Exception {
        mockMvc.perform(delete("/api/v1/users/5"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1005));
        verify(userService, never()).deleteUser(anyLong());
    }

    @ParameterizedTest
    @ValueSource(strings = {"STUDENT", "TEACHER", "ADMIN"})
    void everyRole_canGetOwnProfile(String role) throws Exception {
        mockMvc.perform(get("/api/v1/users/me").header("Authorization", bearer(role)))
                .andExpect(status().isOk());
        verify(userService).getMe(1L);
    }

    @Test
    void anonymous_cannotGetOwnProfile() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());
        verify(userService, never()).getMe(anyLong());
    }

    @Test
    void student_canStillGetUserById() throws Exception {
        mockMvc.perform(get("/api/v1/users/5").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isOk());
        verify(userService).getUserById(5L);
    }

    private static String bearer(String role) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("1")
                .issueTime(new Date())
                .expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .jwtID(UUID.randomUUID().toString())
                .claim("tokenType", TokenType.ACCESS_TOKEN.name())
                .claim("authorities", role)
                .build();
        JWSObject jws = new JWSObject(new JWSHeader(JWSAlgorithm.HS512), new Payload(claims.toJSONObject()));
        jws.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
        return "Bearer " + jws.serialize();
    }
}
