package vn.elearning.backend_elearing.comon.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportError;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void includesErrorsWhenExceptionHasDetails() throws Exception {
        mockMvc.perform(get("/with-details"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(5016))
                .andExpect(jsonPath("$.errors[0].row").value(37))
                .andExpect(jsonPath("$.errors[0].column").value("Đáp án đúng"))
                .andExpect(jsonPath("$.errors[0].message").value("Câu chọn một phải có đúng 1 đáp án"));
    }

    @Test
    void omitsErrorsWhenExceptionHasNoDetails() throws Exception {
        mockMvc.perform(get("/without-details"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(5012))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @RestController
    static class ThrowingController {
        @GetMapping("/with-details")
        void withDetails() {
            throw new AppException(ErrorCode.QUESTION_IMPORT_INVALID,
                    List.of(new QuestionImportError(37, "Đáp án đúng", "Câu chọn một phải có đúng 1 đáp án")));
        }

        @GetMapping("/without-details")
        void withoutDetails() {
            throw new AppException(ErrorCode.QUESTION_NOT_FOUND);
        }
    }
}
