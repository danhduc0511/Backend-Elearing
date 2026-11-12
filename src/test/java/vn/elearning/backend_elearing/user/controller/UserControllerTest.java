package vn.elearning.backend_elearing.user.controller;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;
import vn.elearning.backend_elearing.user.service.impl.UserServiceImpl;

import java.util.List;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserControllerTest {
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
        UserServiceImpl service = new UserServiceImpl(mock(PasswordEncoder.class), repository);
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
