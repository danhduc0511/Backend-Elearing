package vn.elearning.backend_elearing.user.controller;

import vn.elearning.backend_elearing.audit.service.AuditLogService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.comon.service.FileService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;
import vn.elearning.backend_elearing.auth.repository.TokenRepository;
import vn.elearning.backend_elearing.security.UserAccessChecker;
import vn.elearning.backend_elearing.user.service.impl.UserServiceImpl;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserControllerTest {
    private static final String AVATAR = "https://res.cloudinary.com/demo/image/upload/elearing/images/a.jpg";

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // Controller + service thật, repository giả, user 7 đăng nhập
    private MockMvc updateMockMvc(UserRepository repository) {
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "HS512").subject("7").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        UserServiceImpl service = new UserServiceImpl(mock(PasswordEncoder.class), repository, mock(FileService.class),
                mock(TokenRepository.class), mock(UserAccessChecker.class), mock(AuditLogService.class));
        return MockMvcBuilders.standaloneSetup(new UserController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void updatesAvatarOfCurrentUser() throws Exception {
        UserRepository repository = mock(UserRepository.class);
        User user = User.builder().id(7L).email("me@example.com").fullName("Me").build();
        when(repository.findById(7L)).thenReturn(Optional.of(user));
        when(repository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        updateMockMvc(repository).perform(put("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"avatarUrl\": \"" + AVATAR + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(7))
                .andExpect(jsonPath("$.data.avatarUrl").value(AVATAR));
    }

    @Test
    void getMeReturnsProfileOfTokenOwner() throws Exception {
        UserRepository repository = mock(UserRepository.class);
        User user = User.builder().id(7L).email("me@example.com").fullName("Nguyễn Minh Anh")
                .birthDate(LocalDate.of(2005, 1, 31)).build();
        when(repository.findById(7L)).thenReturn(Optional.of(user));

        updateMockMvc(repository).perform(get("/api/v1/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(7))
                .andExpect(jsonPath("$.data.fullName").value("Nguyễn Minh Anh"))
                .andExpect(jsonPath("$.data.birthDate").value("2005-01-31"))
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    void rejectsInvalidAvatarUrl() throws Exception {
        UserRepository repository = mock(UserRepository.class);

        updateMockMvc(repository).perform(put("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"avatarUrl\": \"not a url\"}"))
                .andExpect(status().isBadRequest());

        verify(repository, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({
            "1, 0, 10, 10",
            "2, 1, 5, 5",
            "3, 2, 5, 0",
            "0, 0, 5, 5"
    })
    void getAllUsersReturnsPageResponseWithOneBasedPage(
            int requestedPage, int pageIndex, int size, int contentSize) throws Exception {
        UserRepository repository = mock(UserRepository.class);
        UserServiceImpl service = new UserServiceImpl(mock(PasswordEncoder.class), repository, mock(FileService.class),
                mock(TokenRepository.class), mock(UserAccessChecker.class), mock(AuditLogService.class));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new UserController(service)).build();
        PageRequest pageable = PageRequest.of(pageIndex, size, Sort.by("id").ascending());
        List<User> users = IntStream.range(0, contentSize)
                .mapToObj(index -> User.builder()
                        .id((long) pageIndex * size + index + 1)
                        .email("student" + (pageIndex * size + index + 1) + "@example.com")
                        .fullName("Test Student")
                        .build())
                .toList();
        when(repository.findAll(pageable)).thenReturn(new PageImpl<>(users, pageable, 10));

        var result = mockMvc.perform(get("/api/v1/users")
                        .param("page", String.valueOf(requestedPage))
                        .param("size", String.valueOf(size))
                        .param("sortBy", "id")
                        .param("direction", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data", aMapWithSize(5)))
                .andExpect(jsonPath("$.data.content", hasSize(contentSize)))
                .andExpect(jsonPath("$.data.page").value(pageIndex + 1))
                .andExpect(jsonPath("$.data.size").value(size))
                .andExpect(jsonPath("$.data.totalElements").value(10))
                .andExpect(jsonPath("$.data.totalPages").value(10 / size));

        if (contentSize > 0) {
            result.andExpect(jsonPath("$.data.content[0].id").value(pageIndex * size + 1))
                    .andExpect(jsonPath("$.data.content[0].role").value("STUDENT"))
                    .andExpect(jsonPath("$.data.content[0].userStatus").value("ACTIVE"));
        }
        verify(repository).findAll(pageable);
    }
}
