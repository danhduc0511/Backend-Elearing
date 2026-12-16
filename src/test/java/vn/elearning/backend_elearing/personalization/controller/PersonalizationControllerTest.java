package vn.elearning.backend_elearing.personalization.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.personalization.enums.JourneyEventType;
import vn.elearning.backend_elearing.personalization.dto.response.JourneyResponse;
import vn.elearning.backend_elearing.document.enums.DocumentFileType;
import vn.elearning.backend_elearing.course.enums.LessonType;
import vn.elearning.backend_elearing.personalization.dto.response.LessonResourcesResponse;
import vn.elearning.backend_elearing.personalization.service.CourseJourneyService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.personalization.dto.request.UpdateLearningProfileRequest;
import vn.elearning.backend_elearing.personalization.dto.response.AdviceResponse;
import vn.elearning.backend_elearing.personalization.dto.response.LearningProfileResponse;
import vn.elearning.backend_elearing.personalization.dto.response.LearningProfileResponse.CategoryItem;
import vn.elearning.backend_elearing.personalization.dto.response.OverviewResponse;
import vn.elearning.backend_elearing.personalization.dto.response.OverviewResponse.WeeklyGoal;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse.ChapterItem;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse.LessonItem;
import vn.elearning.backend_elearing.personalization.dto.response.WeakTopicsResponse;
import vn.elearning.backend_elearing.personalization.entity.AdviceContent;
import vn.elearning.backend_elearing.personalization.enums.ExerciseState;
import vn.elearning.backend_elearing.personalization.enums.LessonStatus;
import vn.elearning.backend_elearing.personalization.enums.MasteryLevel;
import vn.elearning.backend_elearing.personalization.enums.NextStepType;
import vn.elearning.backend_elearing.personalization.service.LearningAdviceService;
import vn.elearning.backend_elearing.personalization.service.LearningProfileService;
import vn.elearning.backend_elearing.personalization.service.MasteryCalculator.TopicMastery;
import vn.elearning.backend_elearing.personalization.service.NextStepPlanner.NextStep;
import vn.elearning.backend_elearing.personalization.service.PersonalizationService;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PersonalizationControllerTest {

    private static final String BASE = "/api/v1/personalization";

    private LearningProfileService profileService;
    private PersonalizationService personalizationService;
    private LearningAdviceService adviceService;
    private CourseJourneyService journeyService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        profileService = mock(LearningProfileService.class);
        personalizationService = mock(PersonalizationService.class);
        adviceService = mock(LearningAdviceService.class);
        journeyService = mock(CourseJourneyService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new PersonalizationController(profileService, personalizationService, adviceService,
                                journeyService))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        authenticate("42");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getsProfileOfJwtSubject() throws Exception {
        when(profileService.getProfile(42L)).thenReturn(new LearningProfileResponse(
                CourseLevel.BEGINNER, 5, List.of(), true));

        mockMvc.perform(get(BASE + "/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Lấy hồ sơ học tập thành công"))
                .andExpect(jsonPath("$.data.targetLevel").value("BEGINNER"))
                .andExpect(jsonPath("$.data.weeklyLessonGoal").value(5))
                .andExpect(jsonPath("$.data.isDefault").value(true));
    }

    @Test
    void updatesProfileOfJwtSubject() throws Exception {
        UpdateLearningProfileRequest request = new UpdateLearningProfileRequest(
                CourseLevel.INTERMEDIATE, 4, Set.of(2L));
        when(profileService.updateProfile(42L, request)).thenReturn(new LearningProfileResponse(
                CourseLevel.INTERMEDIATE, 4, List.of(new CategoryItem(2L, "CSDL")), false));

        mockMvc.perform(put(BASE + "/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"targetLevel":"INTERMEDIATE","weeklyLessonGoal":4,"categoryIds":[2]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categories[0].title").value("CSDL"));

        verify(profileService).updateProfile(42L, request);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"targetLevel\":\"BEGINNER\",\"weeklyLessonGoal\":0,\"categoryIds\":[]}",
            "{\"targetLevel\":\"BEGINNER\",\"weeklyLessonGoal\":51,\"categoryIds\":[]}",
            "{\"targetLevel\":\"BEGINNER\",\"weeklyLessonGoal\":5}",
            "{\"targetLevel\":\"BEGINNER\",\"weeklyLessonGoal\":5,\"categoryIds\":[-1]}",
            "{\"targetLevel\":\"EXPERT\",\"weeklyLessonGoal\":5,\"categoryIds\":[]}"
    })
    void rejectsInvalidProfile(String body) throws Exception {
        mockMvc.perform(put(BASE + "/profile").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(profileService);
    }

    @Test
    void propagatesInvalidCategoryError() throws Exception {
        when(profileService.updateProfile(eq(42L), any()))
                .thenThrow(new AppException(ErrorCode.PROFILE_CATEGORY_INVALID));

        mockMvc.perform(put(BASE + "/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetLevel\":\"BEGINNER\",\"weeklyLessonGoal\":5,\"categoryIds\":[99]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(8000));
    }

    @Test
    void getsWeakTopicsWithOptionalCourse() throws Exception {
        when(personalizationService.getWeakTopics(42L, 1L)).thenReturn(new WeakTopicsResponse(
                List.of(new TopicMastery(1L, "Khóa SQL", "SQL", 0.25, MasteryLevel.WEAK, 2)), List.of()));

        mockMvc.perform(get(BASE + "/weak-topics").param("courseId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.topics[0].tag").value("SQL"))
                .andExpect(jsonPath("$.data.topics[0].level").value("WEAK"));

        mockMvc.perform(get(BASE + "/weak-topics")).andExpect(status().isOk());
        verify(personalizationService).getWeakTopics(42L, null);
    }

    @Test
    void getsOverview() throws Exception {
        NextStep step = new NextStep(NextStepType.REVIEW, 100, 1L, "Khóa SQL", 11L, "Truy vấn",
                null, null, "Lý do");
        when(personalizationService.getOverview(42L)).thenReturn(
                new OverviewResponse(new WeeklyGoal(1, 4, 25), List.of(step), List.of()));

        mockMvc.perform(get(BASE + "/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.weeklyGoal.percent").value(25))
                .andExpect(jsonPath("$.data.nextSteps[0].type").value("REVIEW"))
                .andExpect(jsonPath("$.data.nextSteps[0].priority").value(100));
    }

    @Test
    void getsLessonResources() throws Exception {
        when(journeyService.getLessonResources(42L, 1L, 11L)).thenReturn(LessonResourcesResponse.builder()
                .lessonId(11L).lessonName("Truy vấn").chapterId(100L).chapterName("Chương 1")
                .status(LessonStatus.IN_PROGRESS)
                .content(new LessonResourcesResponse.Content(LessonType.VIDEO, 1200, 540, 45, false, null))
                .skipTest(new LessonResourcesResponse.SkipTestInfo(true, false, null, null, null))
                .documents(List.of(new LessonResourcesResponse.DocumentItem(5L, "Tóm tắt",
                        DocumentFileType.PDF, 419840L)))
                .exercises(List.of())
                .build());

        mockMvc.perform(get(BASE + "/courses/1/roadmap/lessons/11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Lấy tài nguyên bài học thành công"))
                .andExpect(jsonPath("$.data.content.watchedPercent").value(45))
                .andExpect(jsonPath("$.data.skipTest.available").value(true))
                .andExpect(jsonPath("$.data.documents[0].fileType").value("PDF"))
                .andExpect(jsonPath("$.data.documents[0].fileUrl").doesNotExist());
    }

    @Test
    void lessonResources_lessonOutsideCourse_returns404() throws Exception {
        when(journeyService.getLessonResources(42L, 1L, 99L))
                .thenThrow(new AppException(ErrorCode.LESSON_NOT_FOUND));

        mockMvc.perform(get(BASE + "/courses/1/roadmap/lessons/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(2004));
    }

    @Test
    void getsJourneyWithDefaultLimit() throws Exception {
        when(journeyService.getJourney(42L, 1L, 20)).thenReturn(new JourneyResponse(
                new JourneyResponse.Summary(1, 0, 0, 0),
                List.of(new JourneyResponse.Event(JourneyEventType.LESSON_COMPLETED,
                        java.time.Instant.parse("2026-12-02T00:00:00Z"), 100L, 11L, null, "Truy vấn", null, null))));

        mockMvc.perform(get(BASE + "/courses/1/journey"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Lấy hành trình học tập thành công"))
                .andExpect(jsonPath("$.data.summary.lessonsCompleted").value(1))
                .andExpect(jsonPath("$.data.events[0].type").value("LESSON_COMPLETED"))
                .andExpect(jsonPath("$.data.events[0].lessonId").value(11));
    }

    @Test
    void getsRoadmap() throws Exception {
        when(personalizationService.getRoadmap(42L, 1L)).thenReturn(RoadmapResponse.builder()
                .courseId(1L).courseTitle("Khóa SQL").totalLessons(1).completedLessons(0).progressPercent(0)
                .nextLessonId(11L)
                .chapters(List.of(new ChapterItem(100L, "Chương 1", 1, 0, 0,
                        List.of(new LessonItem(11L, "Truy vấn", LessonStatus.NEXT, true, 45, 1, 0,
                                ExerciseState.PENDING)))))
                .build());

        mockMvc.perform(get(BASE + "/courses/1/roadmap"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.chapters[0].lessons[0].status").value("NEXT"))
                .andExpect(jsonPath("$.data.chapters[0].lessons[0].skipTestAvailable").value(true))
                .andExpect(jsonPath("$.data.nextLessonId").value(11))
                .andExpect(jsonPath("$.data.chapters[0].totalLessons").value(1))
                .andExpect(jsonPath("$.data.chapters[0].lessons[0].watchedPercent").value(45))
                .andExpect(jsonPath("$.data.chapters[0].lessons[0].exerciseState").value("PENDING"));
    }

    @Test
    void roadmapNotEnrolled_returns403() throws Exception {
        when(personalizationService.getRoadmap(42L, 3L))
                .thenThrow(new AppException(ErrorCode.PERSONALIZATION_NOT_ENROLLED));

        mockMvc.perform(get(BASE + "/courses/3/roadmap"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(8001));
    }

    @Test
    void postsAdviceWithCourseAndRefresh() throws Exception {
        when(adviceService.getAdvice(42L, 1L, true)).thenReturn(new AdviceResponse(1L,
                new AdviceContent("Tóm tắt", List.of(), List.of("SQL"), List.of("Ôn bài 1"), List.of()),
                Instant.parse("2026-12-04T03:00:00Z"), false));

        mockMvc.perform(post(BASE + "/advice").param("courseId", "1").param("refresh", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.advice.summary").value("Tóm tắt"))
                .andExpect(jsonPath("$.data.advice.weakTopics[0]").value("SQL"))
                .andExpect(jsonPath("$.data.cached").value(false));
    }

    @Test
    void adviceDefaultsToGeneralWithoutRefresh() throws Exception {
        when(adviceService.getAdvice(42L, null, false)).thenReturn(new AdviceResponse(null,
                new AdviceContent("Tóm tắt", List.of(), List.of(), List.of(), List.of()),
                Instant.parse("2026-12-04T03:00:00Z"), true));

        mockMvc.perform(post(BASE + "/advice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cached").value(true));

        verify(adviceService).getAdvice(42L, null, false);
    }

    @Test
    void adviceAiFailure_returns503() throws Exception {
        when(adviceService.getAdvice(42L, null, false))
                .thenThrow(new AppException(ErrorCode.ADVICE_AI_UNAVAILABLE));

        mockMvc.perform(post(BASE + "/advice"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value(8002));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "abc"})
    void rejectsInvalidCourseId(String courseId) throws Exception {
        mockMvc.perform(get(BASE + "/courses/{courseId}/roadmap", courseId)).andExpect(status().isBadRequest());
        mockMvc.perform(get(BASE + "/weak-topics").param("courseId", courseId)).andExpect(status().isBadRequest());
        mockMvc.perform(post(BASE + "/advice").param("courseId", courseId)).andExpect(status().isBadRequest());

        verifyNoInteractions(personalizationService, adviceService);
    }

    @Test
    void rejectsRequestsWithoutJwt() throws Exception {
        SecurityContextHolder.clearContext();

        mockMvc.perform(get(BASE + "/overview")).andExpect(status().isUnauthorized());
        mockMvc.perform(post(BASE + "/advice")).andExpect(status().isUnauthorized());

        verifyNoInteractions(personalizationService, adviceService);
    }

    private void authenticate(String subject) {
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "HS512").subject(subject).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
