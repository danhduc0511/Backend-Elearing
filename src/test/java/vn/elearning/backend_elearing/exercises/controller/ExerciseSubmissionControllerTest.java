package vn.elearning.backend_elearing.exercises.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.coderunner.service.CodeRunService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.exercises.dto.request.ExerciseSubmissionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.PreviewExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UserAnswer;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionStatisticsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.SubmissionCourseResponse;
import vn.elearning.backend_elearing.exercises.dto.response.QuestionResultResponse;
import vn.elearning.backend_elearing.exercises.dto.response.RunCaseResult;
import vn.elearning.backend_elearing.exercises.dto.response.RunCodeResponse;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseDetail;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseOption;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseQuestion;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.GradingStatus;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.RunStatus;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.service.ExerciseSubmissionService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExerciseSubmissionControllerTest {
    private ExerciseSubmissionService service;
    private CodeRunService codeRunService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(ExerciseSubmissionService.class);
        codeRunService = mock(CodeRunService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new ExerciseSubmissionController(service, codeRunService))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "HS512").subject("7").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void runsCodeInSubmission() throws Exception {
        when(codeRunService.runInSubmission(eq(50L), any(), eq(7L))).thenReturn(new RunCodeResponse(List.of(
                new RunCaseResult(1, RunStatus.ACCEPTED, "2", "4", "4\n", "", 12L))));

        mockMvc.perform(post("/api/v1/exercise-submission/50/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":\"9\",\"language\":\"PYTHON\",\"sourceCode\":\"print(4)\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.results[0].status").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.results[0].stdout").value("4\n"));
    }

    @Test
    void runRejectsBlankCodeAndRateLimit() throws Exception {
        mockMvc.perform(post("/api/v1/exercise-submission/50/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":\"9\",\"language\":\"PYTHON\",\"sourceCode\":\" \"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(codeRunService);

        when(codeRunService.runInPreview(eq(3L), any(), eq(7L)))
                .thenThrow(new AppException(ErrorCode.CODE_RUN_RATE_LIMITED));
        mockMvc.perform(post("/api/v1/exercise-submission/3/preview/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"questionId\":\"9\",\"language\":\"PYTHON\",\"sourceCode\":\"print(4)\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(5018));
    }

    @Test
    void startsExerciseUsingJwtSubject() throws Exception {
        when(service.startExercise(10L, 7L)).thenReturn(response());

        mockMvc.perform(post("/api/v1/exercise-submission/10/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.submissionId").value("101"))
                .andExpect(jsonPath("$.data.submissionStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.resumed").value(false))
                .andExpect(jsonPath("$.data.remainingSeconds").value(1800))
                .andExpect(jsonPath("$.data.exercise.id").value("10"))
                .andExpect(jsonPath("$.data.exercise.questions[0].options[0].id").value("30"))
                .andExpect(jsonPath("$.data.exercise.questions[0].options[0].isCorrect").doesNotExist())
                .andExpect(jsonPath("$.data.exercise.questions[0].explanation").doesNotExist());

        verify(service).startExercise(10L, 7L);
    }

    @Test
    void mapsServiceErrorToStatus() throws Exception {
        when(service.startExercise(10L, 7L)).thenThrow(new AppException(ErrorCode.EXERCISE_NOT_ENROLLED));

        mockMvc.perform(post("/api/v1/exercise-submission/10/start"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(5003));
    }

    @Test
    void rejectsAnonymousCaller() throws Exception {
        SecurityContextHolder.clearContext();

        mockMvc.perform(post("/api/v1/exercise-submission/10/start"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(service);
    }

    @Test
    void submitsAnswersUsingJwtSubject() throws Exception {
        ExerciseSubmissionRequest request = new ExerciseSubmissionRequest("101",
                List.of(new UserAnswer("12", List.of("30"), null)));
        when(service.submitExercise(request, 7L)).thenReturn(ExerciseSubmissionResponse.builder()
                .submissionId("101").submissionStatus(SubmissionStatus.COMPLETED)
                .gradingStatus(GradingStatus.GRADED).totalScore(new BigDecimal("2"))
                .results(List.of(QuestionResultResponse.builder()
                        .questionId("12").orderIndex(1).isCorrect(true)
                        .userSelectedOptionIds(List.of("30")).build()))
                .build());

        // FE gửi id dạng chuỗi vẫn đọc được
        mockMvc.perform(post("/api/v1/exercise-submission/submit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"submissionId\":\"101\",\"answers\":[{\"questionId\":\"12\",\"selectedOptionIds\":[\"30\"]}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.submissionId").value("101"))
                .andExpect(jsonPath("$.data.gradingStatus").value("GRADED"))
                .andExpect(jsonPath("$.data.results[0].isCorrect").value(true))
                .andExpect(jsonPath("$.data.failureMessage").doesNotExist());

        verify(service).submitExercise(request, 7L);
    }

    @Test
    void acceptsEmptyAnswers() throws Exception {
        ExerciseSubmissionRequest request = new ExerciseSubmissionRequest("101", List.of());
        when(service.submitExercise(request, 7L)).thenReturn(ExerciseSubmissionResponse.builder()
                .submissionId("101").build());

        mockMvc.perform(post("/api/v1/exercise-submission/submit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"submissionId\":101,\"answers\":[]}"))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsMissingSubmissionId() throws Exception {
        mockMvc.perform(post("/api/v1/exercise-submission/submit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[]}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void previewsExerciseUsingJwtSubject() throws Exception {
        PreviewExerciseRequest request = new PreviewExerciseRequest(
                List.of(new UserAnswer("12", List.of("30"), null)));
        when(service.previewExercise(10L, request, 7L)).thenReturn(ExerciseSubmissionResponse.builder()
                .exerciseId("10").gradingStatus(GradingStatus.GRADED).totalScore(new BigDecimal("2"))
                .results(List.of(QuestionResultResponse.builder()
                        .questionId("12").orderIndex(1).isCorrect(true)
                        .userSelectedOptionIds(List.of("30")).build()))
                .build());

        mockMvc.perform(post("/api/v1/exercise-submission/10/preview").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[{\"questionId\":\"12\",\"selectedOptionIds\":[\"30\"]}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.gradingStatus").value("GRADED"))
                .andExpect(jsonPath("$.data.results[0].isCorrect").value(true))
                .andExpect(jsonPath("$.data.submissionId").doesNotExist());

        verify(service).previewExercise(10L, request, 7L);
    }

    @Test
    void rejectsPreviewWithoutAnswers() throws Exception {
        mockMvc.perform(post("/api/v1/exercise-submission/10/preview").contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void rejectsNonNumericIds() throws Exception {
        // Id phải là chuỗi số
        mockMvc.perform(post("/api/v1/exercise-submission/submit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"submissionId\":\"abc\",\"answers\":[{\"questionId\":\"12\",\"selectedOptionIds\":[\"x\"]}]}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void listsMySubmissionsWithFilterAndPaging() throws Exception {
        when(service.getMySubmissions(7L, 10L, 99L, 2, 5)).thenReturn(new PageResponse<>(
                List.of(ExerciseSubmissionSummaryResponse.builder()
                        .submissionId("101").submissionStatus(SubmissionStatus.COMPLETED)
                        .gradingStatus(GradingStatus.GRADED).exerciseId("10").exerciseTitle("Java cơ bản").build()),
                2, 5, 6, 2));

        mockMvc.perform(get("/api/v1/exercise-submission/me")
                        .param("exerciseId", "10").param("courseId", "99").param("page", "2").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(6))
                .andExpect(jsonPath("$.data.content[0].submissionId").value("101"))
                .andExpect(jsonPath("$.data.content[0].exerciseTitle").value("Java cơ bản"));
    }

    @Test
    void listsMySubmissionsWithDefaultPaging() throws Exception {
        when(service.getMySubmissions(7L, null, null, 1, 10)).thenReturn(new PageResponse<>(List.of(), 1, 10, 0, 0));

        mockMvc.perform(get("/api/v1/exercise-submission/me"))
                .andExpect(status().isOk());

        verify(service).getMySubmissions(7L, null, null, 1, 10);
    }

    @Test
    void listsMySubmissionCourses() throws Exception {
        when(service.getMySubmissionCourses(7L)).thenReturn(List.of(SubmissionCourseResponse.builder()
                .courseId("99").courseTitle("Java OOP").submissionCount(4).build()));

        // /me/courses không bị hiểu nhầm thành /{submissionId}
        mockMvc.perform(get("/api/v1/exercise-submission/me/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].courseId").value("99"))
                .andExpect(jsonPath("$.data[0].submissionCount").value(4));
    }

    @Test
    void returnsMyStatistics() throws Exception {
        when(service.getMyStatistics(7L)).thenReturn(ExerciseSubmissionStatisticsResponse.builder()
                .totalSubmissions(5).totalQuestions(30).totalCorrect(20).totalWrong(10)
                .avgScore(new BigDecimal("7.46")).accuracy(new BigDecimal("66.67")).perfectScores(2).build());

        // /me/statistics không bị hiểu nhầm thành /{submissionId}
        mockMvc.perform(get("/api/v1/exercise-submission/me/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalSubmissions").value(5))
                .andExpect(jsonPath("$.data.accuracy").value(66.67));
    }

    @Test
    void returnsSubmissionResult() throws Exception {
        when(service.getSubmission(101L, 7L)).thenReturn(ExerciseSubmissionResponse.builder()
                .submissionId("101").gradingStatus(GradingStatus.GRADED).build());

        mockMvc.perform(get("/api/v1/exercise-submission/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.submissionId").value("101"));
    }

    @Test
    void rejectsViewingUnsubmittedAttempt() throws Exception {
        when(service.getSubmission(101L, 7L)).thenThrow(new AppException(ErrorCode.SUBMISSION_NOT_SUBMITTED));

        mockMvc.perform(get("/api/v1/exercise-submission/101"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(5010));
    }

    private StartExerciseSubmissionResponse response() {
        Instant startedAt = Instant.parse("2026-11-24T08:00:00Z");
        StartExerciseQuestion question = StartExerciseQuestion.builder()
                .id("12").content("1 + 1 = ?").questionType(QuestionType.SINGLE_CHOICE)
                .score(new BigDecimal("2")).orderIndex(1)
                .options(List.of(StartExerciseOption.builder().id("30").content("2").orderIndex(1).build()))
                .build();
        return StartExerciseSubmissionResponse.builder()
                .submissionId("101").submissionStatus(SubmissionStatus.IN_PROGRESS)
                .startedAt(startedAt).expiresAt(startedAt.plusSeconds(1800)).remainingSeconds(1800)
                .exercise(StartExerciseDetail.builder()
                        .id("10").title("Java cơ bản").exerciseType(ExerciseType.MULTIPLE_CHOICE)
                        .difficulty(Difficulty.EASY).timeLimit(30).maxScore(new BigDecimal("2"))
                        .questions(List.of(question)).build())
                .build();
    }
}
