package vn.elearning.backend_elearing.security;

import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;
import vn.elearning.backend_elearing.user.service.impl.UserDetailServiceImpl;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SecurityConfigTests {
    private static final String EMAIL = "student@example.com";
    private static final String PASSWORD = "security-regression-password";
    private static final String MISSING_EMAIL = "missing@example.com";

    private AnnotationConfigWebApplicationContext context;
    private AuthenticationManager authenticationManager;
    private User user;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource(
                "testJwt", Map.of("jwt.secret", "test-only-secret-".repeat(4))));
        context.register(SecurityConfig.class, UserDetailServiceImpl.class, RepositoryConfiguration.class);
        context.refresh();

        PasswordEncoder passwordEncoder = context.getBean(PasswordEncoder.class);
        user = User.builder()
                .email(EMAIL)
                .password(passwordEncoder.encode(PASSWORD))
                .status(UserStatus.ACTIVE)
                .build();
        UserRepository repository = context.getBean(UserRepository.class);
        when(repository.findUserByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(repository.findUserByEmail(MISSING_EMAIL)).thenReturn(Optional.empty());
        authenticationManager = context.getBean(AuthenticationManager.class);
    }

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void securityContextStartsAndPublishesFilterChain() {
        assertTrue(context.isActive());
        assertNotNull(context.getBean("springSecurityFilterChain", Filter.class));
    }

    @Test
    void authenticatesRepositoryUserWithEncodedPassword() {
        Authentication authentication = authenticate(EMAIL, PASSWORD);

        assertTrue(authentication.isAuthenticated());
        assertEquals(EMAIL, authentication.getName());
        assertSame(user, authentication.getPrincipal());
    }

    @Test
    void rejectsWrongPasswordAndMissingUserAsBadCredentials() {
        assertThrows(BadCredentialsException.class, () -> authenticate(EMAIL, "wrong-password"));
        assertThrows(BadCredentialsException.class, () -> authenticate(MISSING_EMAIL, PASSWORD));
    }

    @Test
    void userDetailsServiceUsesUsernameNotFoundContract() {
        UserDetailsService userDetailsService = context.getBean(UserDetailsService.class);

        assertThrows(UsernameNotFoundException.class,
                () -> userDetailsService.loadUserByUsername(MISSING_EMAIL));
    }

    @Test
    void rejectsInactiveUserEvenWithCorrectPassword() {
        user.setStatus(UserStatus.INACTIVE);

        assertThrows(DisabledException.class, () -> authenticate(EMAIL, PASSWORD));
    }

    @Test
    void permitsApiV1AndPublicDocsWhileProtectingOtherPathsWithoutSessions() throws Exception {
        assertRequest("GET", "/api/v1/", true);
        assertRequest("GET", "/swagger-ui.html", true);
        assertRequest("GET", "/swagger-ui/index.html", true);
        assertRequest("GET", "/swagger-ui/swagger-ui.css", true);
        assertRequest("GET", "/api-docs", true);
        assertRequest("GET", "/api-docs/swagger-config", true);
        assertRequest("GET", "/api-docs-private", false);
        assertRequest("POST", "/api/v1/auth/login", true);
        assertRequest("GET", "/api/v1/auth/login", true);
        assertRequest("POST", "/api/v1/auth/register", true);
        assertRequest("GET", "/api/v1/users", true);
        assertRequest("POST", "/api/v1/users/create", true);
        assertRequest("POST", "/api/v1/files/upload/image", true);
        assertRequest("POST", "/api/v1/files/upload/video", true);
        assertRequest("GET", "/api/v1/files/upload/image", true);
        assertRequest("GET", "/api/v1/files/upload/video", true);
        assertRequest("POST", "/api/v1/files/upload/other", true);
        assertRequest("POST", "/api/v1/auth/logout", true);
        assertRequest("POST", "/api/v1/auth/change-password", true);
        assertRequest("GET", "/api/v2/users", false);
    }

    private Authentication authenticate(String email, String password) {
        return authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(email, password));
    }

    private void assertRequest(String method, String path, boolean permitted) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(context.getServletContext(), method, path);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reachedApplication = new AtomicBoolean();

        context.getBean("springSecurityFilterChain", Filter.class)
                .doFilter(request, response, (servletRequest, servletResponse) -> reachedApplication.set(true));

        if (permitted) {
            assertTrue(reachedApplication.get());
            assertEquals(200, response.getStatus());
        } else {
            assertFalse(reachedApplication.get());
            assertEquals(401, response.getStatus());
        }
        assertNull(request.getSession(false));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class RepositoryConfiguration {
        @Bean
        UserRepository userRepository() {
            return mock(UserRepository.class);
        }
    }
}
