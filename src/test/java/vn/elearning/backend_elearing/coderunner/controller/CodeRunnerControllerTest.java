package vn.elearning.backend_elearing.coderunner.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.coderunner.service.CodeRunService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.exercises.dto.response.CodeLanguageResponse;
import vn.elearning.backend_elearing.exercises.enums.CodeLanguage;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CodeRunnerControllerTest {

    private final CodeRunService service = mock(CodeRunService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new CodeRunnerController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS512").subject("7").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listsLanguages() throws Exception {
        when(service.getLanguages(7L)).thenReturn(List.of(
                new CodeLanguageResponse(CodeLanguage.PYTHON, "Python 3.12", "3.12.0")));

        mockMvc.perform(get("/api/v1/code-runner/languages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value("PYTHON"))
                .andExpect(jsonPath("$.data[0].name").value("Python 3.12"));
    }

    @Test
    void otherRolesAreForbidden() throws Exception {
        when(service.getLanguages(7L)).thenThrow(new AppException(ErrorCode.FORBIDDEN));

        mockMvc.perform(get("/api/v1/code-runner/languages"))
                .andExpect(status().isForbidden());
    }
}
