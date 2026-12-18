package vn.elearning.backend_elearing.exercises.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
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
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionCountsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportError;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionImportResponse;
import vn.elearning.backend_elearing.exercises.dto.response.RunCaseResult;
import vn.elearning.backend_elearing.exercises.dto.response.RunCodeResponse;
import vn.elearning.backend_elearing.exercises.enums.RunStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionImportType;
import vn.elearning.backend_elearing.exercises.excel.QuestionExcelFormat;
import vn.elearning.backend_elearing.exercises.service.QuestionBankService;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Tầng HTTP của ngân hàng câu hỏi: mã trạng thái, body lỗi, multipart, tải file
class QuestionBankControllerTest {

    private QuestionBankService service;
    private CodeRunService codeRunService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(QuestionBankService.class);
        codeRunService = mock(CodeRunService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new QuestionBankController(service, codeRunService))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "HS512").subject("5").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsNotFoundForQuestionOfAnotherTeacher() throws Exception {
        when(service.getQuestion(100L, 5L)).thenThrow(new AppException(ErrorCode.QUESTION_NOT_FOUND));

        mockMvc.perform(get("/api/v1/question-bank/100"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(5012))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void returnsConflictWhenEditingQuestionInPublishedExercise() throws Exception {
        when(service.updateQuestion(eq(100L), any(), eq(5L))).thenThrow(new AppException(ErrorCode.QUESTION_IN_USE));

        mockMvc.perform(put("/api/v1/question-bank/100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"difficulty":"EASY","question":{"content":"x","questionType":"SINGLE_CHOICE","score":1,
                                 "options":[{"content":"A","isCorrect":true},{"content":"B","isCorrect":false}]}}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(5013));
    }

    @Test
    void rejectsCreateWithoutCourse() throws Exception {
        mockMvc.perform(post("/api/v1/question-bank")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"difficulty\":\"EASY\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void importReturnsRowErrorsWithBadRequest() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "cau-hoi.xlsx", QuestionExcelFormat.CONTENT_TYPE, new byte[]{1});
        when(service.importQuestions(eq(3L), any(), eq(QuestionImportType.CHOICE), any(), eq(5L))).thenThrow(new AppException(ErrorCode.QUESTION_IMPORT_INVALID,
                List.of(new QuestionImportError(38, "Đáp án đúng", "Đáp án 'G' không hợp lệ, chỉ dùng chữ A–F"))));

        mockMvc.perform(multipart("/api/v1/question-bank/import").file(file).param("courseId", "3").param("type", "CHOICE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(5016))
                .andExpect(jsonPath("$.errors[0].row").value(38))
                .andExpect(jsonPath("$.errors[0].column").value("Đáp án đúng"))
                .andExpect(jsonPath("$.errors[0].message").value("Đáp án 'G' không hợp lệ, chỉ dùng chữ A–F"))
                .andExpect(jsonPath("$.errors[0].sheet").doesNotExist());
    }

    @Test
    void importCodeErrorsCarrySheetName() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "code.xlsx", QuestionExcelFormat.CONTENT_TYPE, new byte[]{1});
        when(service.importQuestions(eq(3L), any(), eq(QuestionImportType.CODE), any(), eq(5L))).thenThrow(
                new AppException(ErrorCode.QUESTION_IMPORT_INVALID,
                        List.of(new QuestionImportError("Test", 4, "Mẫu", "Mẫu phải là Có hoặc Không"))));

        mockMvc.perform(multipart("/api/v1/question-bank/import").file(file).param("courseId", "3").param("type", "CODE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].sheet").value("Test"))
                .andExpect(jsonPath("$.errors[0].row").value(4));
    }

    @Test
    void importRejectsUnknownType() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "cau-hoi.xlsx", QuestionExcelFormat.CONTENT_TYPE, new byte[]{1});

        mockMvc.perform(multipart("/api/v1/question-bank/import").file(file).param("courseId", "3").param("type", "MIXED"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void importReturnsCreatedWithIds() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "cau-hoi.xlsx", QuestionExcelFormat.CONTENT_TYPE, new byte[]{1});
        when(service.importQuestions(eq(3L), any(), eq(QuestionImportType.ESSAY), any(), eq(5L))).thenReturn(new QuestionImportResponse(2, List.of("7", "8")));

        mockMvc.perform(multipart("/api/v1/question-bank/import").file(file).param("courseId", "3").param("type", "ESSAY"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.importedCount").value(2))
                .andExpect(jsonPath("$.data.questionIds[1]").value("8"));
    }

    @Test
    void importPassesLessonId() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "cau-hoi.xlsx", QuestionExcelFormat.CONTENT_TYPE, new byte[]{1});
        when(service.importQuestions(eq(3L), eq(40L), eq(QuestionImportType.CODE), any(), eq(5L))).thenReturn(new QuestionImportResponse(1, List.of("9")));

        mockMvc.perform(multipart("/api/v1/question-bank/import").file(file).param("courseId", "3").param("lessonId", "40").param("type", "CODE"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.questionIds[0]").value("9"));
    }

    @Test
    void listPassesChapterLessonAndUnassignedFilters() throws Exception {
        when(service.getQuestions(eq(5L), eq(3L), eq(20L), eq(40L), eq(true), any(), any(), any(), any(),
                eq(1), eq(10), eq("createdAt"), eq("desc")))
                .thenReturn(new PageResponse<>(List.of(), 1, 10, 0, 0));

        mockMvc.perform(get("/api/v1/question-bank").param("courseId", "3").param("chapterId", "20")
                        .param("lessonId", "40").param("unassigned", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test
    void countsReturnsPerLessonCounts() throws Exception {
        when(service.countQuestions(3L, 5L)).thenReturn(new QuestionCountsResponse("3", 7, 2,
                List.of(new QuestionCountsResponse.LessonCount("40", 5))));

        mockMvc.perform(get("/api/v1/question-bank/counts").param("courseId", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(7))
                .andExpect(jsonPath("$.data.unassigned").value(2))
                .andExpect(jsonPath("$.data.lessons[0].lessonId").value("40"))
                .andExpect(jsonPath("$.data.lessons[0].count").value(5));
    }

    @Test
    void countsReturnsNotFoundForCourseOfAnotherTeacher() throws Exception {
        when(service.countQuestions(3L, 5L)).thenThrow(new AppException(ErrorCode.COURSE_NOT_FOUND));

        mockMvc.perform(get("/api/v1/question-bank/counts").param("courseId", "3"))
                .andExpect(status().isNotFound());
    }

    @Test
    void downloadsTemplateAsAttachment() throws Exception {
        when(service.getImportTemplate(QuestionImportType.CODE)).thenReturn(new byte[]{1, 2, 3});

        mockMvc.perform(get("/api/v1/question-bank/import/template").param("type", "CODE"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", QuestionExcelFormat.CONTENT_TYPE))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.startsWith("attachment; filename=\"mau-lap-trinh.xlsx\"")))
                .andExpect(content().bytes(new byte[]{1, 2, 3}));
    }

    private static final String VERIFY_BODY = """
            {"code": {"languages": ["PYTHON"], "solutionLanguage": "PYTHON", "solutionCode": "print(input())",
              "testCases": [{"input": "1", "expectedOutput": "1", "sample": true},
                            {"input": "2", "expectedOutput": "2", "sample": false}]}}
            """;

    @Test
    void verifyCode_returnsRunResults() throws Exception {
        when(codeRunService.verify(any(), eq(5L))).thenReturn(new RunCodeResponse(List.of(
                new RunCaseResult(1, RunStatus.ACCEPTED, "1", "1", "1\n", "", 20L))));

        mockMvc.perform(post("/api/v1/question-bank/code/verify")
                        .contentType(MediaType.APPLICATION_JSON).content(VERIFY_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.results[0].status").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.results[0].timeMs").value(20));
    }

    @Test
    void verifyCode_rejectsMissingTestCases() throws Exception {
        mockMvc.perform(post("/api/v1/question-bank/code/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": {\"languages\": [\"PYTHON\"], \"testCases\": []}}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(codeRunService);
    }

    @Test
    void verifyCode_mapsRunnerErrors() throws Exception {
        when(codeRunService.verify(any(), eq(5L)))
                .thenThrow(new AppException(ErrorCode.CODE_RUNNER_UNAVAILABLE))
                .thenThrow(new AppException(ErrorCode.CODE_RUN_RATE_LIMITED));

        mockMvc.perform(post("/api/v1/question-bank/code/verify")
                        .contentType(MediaType.APPLICATION_JSON).content(VERIFY_BODY))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value(5017));
        mockMvc.perform(post("/api/v1/question-bank/code/verify")
                        .contentType(MediaType.APPLICATION_JSON).content(VERIFY_BODY))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(5018));
    }
}
