package vn.elearning.backend_elearing.comon.exception;

import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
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

    @Test
    void methodValidationFailureReturnsStandardBody() throws Exception {
        mockMvc.perform(get("/positive/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("id phải lớn hơn 0"))
                .andExpect(jsonPath("$.path").value("/positive/0"));
    }

    @Test
    void typeMismatchReturnsInvalidRequest() throws Exception {
        mockMvc.perform(get("/enum").param("status", "OPEN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1002))
                .andExpect(jsonPath("$.path").value("/enum"));
    }

    @RestController
    static class ThrowingController {
        @GetMapping("/positive/{id}")
        void positive(@PathVariable("id") @Positive(message = "id phải lớn hơn 0") Long id) {
        }

        @GetMapping("/enum")
        void byEnum(@RequestParam("status") CourseStaus status) {
        }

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
