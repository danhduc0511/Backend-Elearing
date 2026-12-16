package vn.elearning.backend_elearing.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.auth.enums.TokenType;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Khóa / đổi vai trò có hiệu lực ngay: access token cũ bị từ chối ở request kế tiếp.
 * Dùng JWT HS512 thật và UserAccessCache thật, chỉ giả lập UserRepository.
 */
@WebMvcTest(controllers = ActiveUserTokenSecurityTest.PingController.class)
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class,
        UserAccessCache.class, ActiveUserTokenSecurityTest.PingController.class})
@TestPropertySource(properties = "jwt.secret=" + ActiveUserTokenSecurityTest.SECRET)
class ActiveUserTokenSecurityTest {

    static final String SECRET =
            "test-secret-key-for-active-user-token-test-must-be-at-least-64-bytes-long-0123456789";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccessCache userAccessCache;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private UserDetailsService userDetailsService;

    // Lớp main có @EnableJpaAuditing nên slice web cần bean này.
    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @RestController
    static class PingController {
        @GetMapping("/api/v1/other/ping")
        String ping() {
            return "ok";
        }
    }

    @Test
    void activeUser_isAllowed() throws Exception {
        givenUser(11L, UserStatus.ACTIVE, UserRole.STUDENT);

        mockMvc.perform(get("/api/v1/other/ping").header("Authorization", bearer(11L, "STUDENT")))
                .andExpect(status().isOk());
    }

    @Test
    void lockedUser_isRejectedOnNextRequest() throws Exception {
        givenUser(12L, UserStatus.ACTIVE, UserRole.STUDENT);
        String token = bearer(12L, "STUDENT");
        mockMvc.perform(get("/api/v1/other/ping").header("Authorization", token))
                .andExpect(status().isOk());

        // Admin khóa: DB đổi trạng thái và cache bị xóa (ngoài transaction nên xóa ngay)
        givenUser(12L, UserStatus.INACTIVE, UserRole.STUDENT);
        userAccessCache.evict(12L);

        mockMvc.perform(get("/api/v1/other/ping").header("Authorization", token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1005));
    }

    @Test
    void tokenWithOldRole_isRejected() throws Exception {
        givenUser(13L, UserStatus.ACTIVE, UserRole.TEACHER);

        mockMvc.perform(get("/api/v1/other/ping").header("Authorization", bearer(13L, "STUDENT")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1005));
    }

    @Test
    void deletedUser_isRejected() throws Exception {
        when(userRepository.findById(14L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/other/ping").header("Authorization", bearer(14L, "STUDENT")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1005));
    }

    private void givenUser(Long id, UserStatus status, UserRole role) {
        when(userRepository.findById(id))
                .thenReturn(Optional.of(User.builder().id(id).status(status).role(role).build()));
    }

    private static String bearer(Long userId, String role) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(userId.toString())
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
