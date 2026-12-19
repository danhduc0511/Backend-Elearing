package vn.elearning.backend_elearing.exercises.controller;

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
import vn.elearning.backend_elearing.coderunner.service.CodeRunService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.dto.response.CourseExerciseStatsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseStatsDetailResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseStatsRowResponse;
import vn.elearning.backend_elearing.exercises.dto.response.TeacherSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.enums.QuestionType;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.service.ExerciseStatisticsService;
import vn.elearning.backend_elearing.exercises.service.ExerciseSubmissionService;
import vn.elearning.backend_elearing.security.AllowAllUserAccessChecker;
import vn.elearning.backend_elearing.security.CustomAccessDeniedHandler;
import vn.elearning.backend_elearing.security.CustomAuthenticationEntryPoint;
import vn.elearning.backend_elearing.security.SecurityConfig;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * API thống kê và xem bài nộp của giảng viên qua bộ lọc bảo mật thật.
 */
@WebMvcTest(controllers = {ExerciseStatisticsController.class, ExerciseSubmissionController.class})
@Import({SecurityConfig.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class, AllowAllUserAccessChecker.class})
@TestPropertySource(properties = "jwt.secret=" + ExerciseStatisticsControllerTest.SECRET)
class ExerciseStatisticsControllerTest {

    static final String SECRET =
            "test-secret-key-for-exercise-statistics-controller-test-at-least-64-bytes-0123456789";
    private static final long USER_ID = 42L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ExerciseStatisticsService statisticsService;
    @MockitoBean
    private ExerciseSubmissionService submissionService;
    @MockitoBean
    private CodeRunService codeRunService;
    @MockitoBean
    private UserDetailsService userDetailsService;
    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/v1/exercise-statistics/courses/99",
            "/api/v1/exercise-statistics/courses/99/exercises",
            "/api/v1/exercise-statistics/exercises/10",
            "/api/v1/exercise-submission/teacher",
            "/api/v1/exercise-submission/teacher/101"
    })
    void anonymousIsUnauthorized(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1005));
        verifyNoInteractions(statisticsService, submissionService);
    }

    @Test
    void studentGetsForbiddenFromService() throws Exception {
        when(statisticsService.getCourseStats(99L, USER_ID)).thenThrow(new AppException(ErrorCode.FORBIDDEN));

        mockMvc.perform(get("/api/v1/exercise-statistics/courses/99").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1004));
    }

    @Test
    void returnsCourseStatsWithUserFromToken() throws Exception {
        Map<QuestionType, Long> byType = new EnumMap<>(QuestionType.class);
        byType.put(QuestionType.ESSAY, 2L);
        when(statisticsService.getCourseStats(99L, USER_ID)).thenReturn(CourseExerciseStatsResponse.builder()
                .courseId("99").courseTitle("Java OOP")
                .questions(new CourseExerciseStatsResponse.QuestionStats(2, byType, Map.of(Difficulty.EASY, 2L)))
                .exercises(new CourseExerciseStatsResponse.ExerciseStats(1, Map.of(ExerciseStatus.PUBLISHED, 1L)))
                .submissions(CourseExerciseStatsResponse.SubmissionStats.builder()
                        .attempts(3).students(2).avgScore(new BigDecimal("6.67")).passRate(new BigDecimal("66.67"))
                        .build())
                .build());

        mockMvc.perform(get("/api/v1/exercise-statistics/courses/99").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.courseId").value("99"))
                .andExpect(jsonPath("$.data.questions.byType.ESSAY").value(2))
                .andExpect(jsonPath("$.data.submissions.avgScore").value(6.67))
                .andExpect(jsonPath("$.data.submissions.passRate").value(66.67));
    }

    @Test
    void passesFiltersOfExerciseRows() throws Exception {
        when(statisticsService.getExerciseRows(eq(99L), eq(ExerciseStatus.PUBLISHED), eq(11L), eq(2), eq(5), eq(USER_ID)))
                .thenReturn(new PageResponse<>(List.of(ExerciseStatsRowResponse.builder()
                        .exerciseId("10").title("Đề").status(ExerciseStatus.PUBLISHED)
                        .exerciseType(ExerciseType.MULTIPLE_CHOICE).attempts(0).build()), 2, 5, 6, 2));

        mockMvc.perform(get("/api/v1/exercise-statistics/courses/99/exercises")
                        .param("status", "PUBLISHED").param("lessonId", "11").param("page", "2").param("size", "5")
                        .header("Authorization", bearer("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].exerciseId").value("10"))
                .andExpect(jsonPath("$.data.content[0].avgScore").doesNotExist())
                .andExpect(jsonPath("$.data.page").value(2));
    }

    @Test
    void invalidStatusOrIdIsBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/exercise-statistics/courses/99/exercises").param("status", "OPEN")
                        .header("Authorization", bearer("TEACHER")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/exercise-statistics/exercises/0").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/exercise-submission/teacher").param("status", "DONE")
                        .header("Authorization", bearer("TEACHER")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(statisticsService, submissionService);
    }

    @Test
    void returnsExerciseDetailWithoutOptionsForEssay() throws Exception {
        when(statisticsService.getExerciseDetail(10L, USER_ID)).thenReturn(ExerciseStatsDetailResponse.builder()
                .exercise(ExerciseStatsRowResponse.builder().exerciseId("10").build())
                .distribution(List.of(new ExerciseStatsDetailResponse.ScoreBucket(9, 10, 1)))
                .questions(List.of(ExerciseStatsDetailResponse.QuestionStats.builder()
                        .questionId("20").questionType(QuestionType.ESSAY).answered(1)
                        .avgScoreRate(new BigDecimal("50.00")).build()))
                .build());

        mockMvc.perform(get("/api/v1/exercise-statistics/exercises/10").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.distribution[0].count").value(1))
                .andExpect(jsonPath("$.data.questions[0].options").doesNotExist())
                .andExpect(jsonPath("$.data.questions[0].correctRate").doesNotExist());
    }

    @Test
    void teacherListsAndViewsSubmissions() throws Exception {
        when(submissionService.getTeacherSubmissions(USER_ID, 99L, 10L, SubmissionStatus.COMPLETED, "an", 1, 10))
                .thenReturn(new PageResponse<>(List.of(TeacherSubmissionSummaryResponse.builder()
                        .submissionId("101").studentName("Nguyễn An").submittedAt(Instant.parse("2026-12-18T08:12:00Z"))
                        .build()), 1, 10, 1, 1));

        mockMvc.perform(get("/api/v1/exercise-submission/teacher")
                        .param("courseId", "99").param("exerciseId", "10").param("status", "COMPLETED")
                        .param("keyword", "an").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].studentName").value("Nguyễn An"))
                .andExpect(jsonPath("$.data.content[0].score").doesNotExist());

        when(submissionService.getTeacherSubmission(101L, USER_ID))
                .thenThrow(new AppException(ErrorCode.SUBMISSION_NOT_SUBMITTED));
        mockMvc.perform(get("/api/v1/exercise-submission/teacher/101").header("Authorization", bearer("TEACHER")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(5010));
        verify(submissionService, never()).getSubmission(anyLong(), anyLong());
        verify(submissionService, never()).getMySubmissions(any(), any(), any(), anyInt(), anyInt());
    }

    private static String bearer(String role) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(String.valueOf(USER_ID))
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
