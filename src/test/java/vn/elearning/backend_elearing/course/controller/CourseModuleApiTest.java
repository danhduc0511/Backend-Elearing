package vn.elearning.backend_elearing.course.controller;

import vn.elearning.backend_elearing.course.service.CourseRatingService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import vn.elearning.backend_elearing.comon.service.FileService;
import vn.elearning.backend_elearing.auth.service.impl.JwtServiceImpl;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.service.CourseReviewService;
import vn.elearning.backend_elearing.course.entity.*;
import vn.elearning.backend_elearing.course.enums.*;
import vn.elearning.backend_elearing.course.repository.*;
import vn.elearning.backend_elearing.course.service.impl.*;
import vn.elearning.backend_elearing.security.CustomAccessDeniedHandler;
import vn.elearning.backend_elearing.security.AllowAllUserAccessChecker;
import vn.elearning.backend_elearing.security.CustomAuthenticationEntryPoint;
import vn.elearning.backend_elearing.security.SecurityConfig;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import vn.elearning.backend_elearing.notification.event.NotificationPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Exercises real MVC, JWT security and services; only database repositories are mocked. */
class CourseModuleApiTest {
    private static final String COURSE_BODY = """
            {"title":"  Java cơ bản  ","price":199000,"courseLevel":"BEGINNER",
             "courseType":"VIDEO","categoryId":1}
            """;
    private static final String LESSON_BODY = """
            {"title":"Introduction","lessonType":"VIDEO","chapterId":11,
             "videoKey":"course/intro","durationSecond":120}
            """;
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private CourseRepository courses;
    private ChapterRepository chapters;
    private LessonRepository lessons;
    private CategoryRepository categories;
    private EnrollmentRepository enrollments;
    private LessonProgressRepository progress;
    private UserRepository users;
    private User teacher;
    private Course course;
    private Chapter chapter;
    private Lesson lesson;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("testJwt", Map.of(
                "jwt.secret", "test-only-secret-".repeat(4),
                "jwt.access-token-expiration", "3600", "jwt.refresh-token-expiration", "14")));
        context.register(TestConfiguration.class, SecurityConfig.class, CustomAccessDeniedHandler.class,
                CustomAuthenticationEntryPoint.class, AllowAllUserAccessChecker.class, JwtServiceImpl.class,
                GlobalExceptionHandler.class, CourseController.class, ChapterController.class,
                LessonController.class, CategoryController.class, EnrollmentController.class,
                LessonProgressController.class, CourseServiceImpl.class, ChapterServiceImpl.class,
                LessonServiceImpl.class, CategoryServiceImpl.class, EnrollServiceImpl.class,
                LessonProgressServiceImpl.class, NotificationPublisher.class);
        context.refresh();
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
        courses = context.getBean(CourseRepository.class);
        chapters = context.getBean(ChapterRepository.class);
        lessons = context.getBean(LessonRepository.class);
        categories = context.getBean(CategoryRepository.class);
        enrollments = context.getBean(EnrollmentRepository.class);
        progress = context.getBean(LessonProgressRepository.class);
        users = context.getBean(UserRepository.class);
        teacher = User.builder().id(42L).email("teacher@example.com")
                .role(UserRole.TEACHER).status(UserStatus.ACTIVE).build();
        Category category = Category.builder().id(1L).title("Programming").build();
        course = Course.builder().id(7L).title("Java").slug("java-basic")
                .price(new BigDecimal("199000.00")).durationHours(0)
                .courseLevel(CourseLevel.BEGINNER).courseType(CourseType.VIDEO)
                .courseStaus(CourseStaus.PUBLISHED).teacher(teacher).category(category).build();
        chapter = Chapter.builder().id(11L).chapterName("Introduction").course(course).orderIndex(1).build();
        lesson = Lesson.builder().id(21L).lessonName("Introduction").chapter(chapter)
                .videoKey("paid/video-key").isFree(false).build();
        when(users.findById(42L)).thenReturn(Optional.of(teacher));
        when(courses.findById(7L)).thenReturn(Optional.of(course));
        when(categories.findById(1L)).thenReturn(Optional.of(category));
        when(chapters.findById(11L)).thenReturn(Optional.of(chapter));
        when(lessons.findById(21L)).thenReturn(Optional.of(lesson));
        when(lessons.findWithCourseById(21L)).thenReturn(Optional.of(lesson));
        when(courses.save(any())).thenAnswer(i -> { Course c = i.getArgument(0); c.setId(7L); return c; });
        when(categories.save(any())).thenAnswer(i -> { Category c = i.getArgument(0); c.setId(1L); return c; });
        when(chapters.save(any())).thenAnswer(i -> { Chapter c = i.getArgument(0); c.setId(11L); return c; });
        when(lessons.save(any())).thenAnswer(i -> { Lesson l = i.getArgument(0); l.setId(21L); return l; });
        when(enrollments.save(any())).thenAnswer(i -> { Enrollment e = i.getArgument(0); e.setId(31L); return e; });
    }

    @AfterEach
    void close() {
        if (context != null) context.close();
    }

    @Test
    void createsDraftCourseWithJwtTeacherAndNormalizedTitle() throws Exception {
        mvc.perform(authorized(post("/api/v1/courses")).content(COURSE_BODY))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.data.title").value("Java cơ bản"))
                .andExpect(jsonPath("$.data.teacherId").value(42))
                .andExpect(jsonPath("$.data.courseStaus").value("DRAFT"))
                .andExpect(jsonPath("$.data.durationHours").value("0"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"title\":\"Java\",\"price\":-1}",
            "{\"title\":\"Java\",\"price\":0,\"courseLevel\":\"UNKNOWN\"}"})
    void rejectsInvalidCreateCourse(String body) throws Exception {
        mvc.perform(authorized(post("/api/v1/courses")).content(body)).andExpect(status().isBadRequest());
        verify(courses, never()).save(any());
    }

    @Test
    void returns404ForMissingCategory() throws Exception {
        mvc.perform(authorized(post("/api/v1/courses")).content(COURSE_BODY.replace("\"categoryId\":1", "\"categoryId\":999")))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value(2000));
    }

    @ParameterizedTest
    @ValueSource(strings = {"STUDENT", "INACTIVE_TEACHER"})
    void rejectsCourseCreationByUnauthorizedAccount(String account) throws Exception {
        if (account.equals("STUDENT")) teacher.setRole(UserRole.STUDENT);
        else teacher.setStatus(UserStatus.INACTIVE);
        mvc.perform(authorized(post("/api/v1/courses")).content(COURSE_BODY)).andExpect(status().isForbidden());
        verify(courses, never()).save(any());
    }

    @Test
    void listsOnlyPublishedCoursesAndReadsSlug() throws Exception {
        when(courses.findByCourseStaus(eq(CourseStaus.PUBLISHED), any(Pageable.class)))
                .thenAnswer(i -> new PageImpl<>(List.of(course), i.getArgument(1), 1));
        when(courses.findBySlugAndCourseStaus("java-basic", CourseStaus.PUBLISHED)).thenReturn(Optional.of(course));
        mvc.perform(authorized(get("/api/v1/courses"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));
        mvc.perform(authorized(get("/api/v1/courses/slug/java-basic"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(7));
        mvc.perform(authorized(get("/api/v1/courses/slug/missing"))).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=0", "page=-1", "size=0", "sortBy=password", "direction=invalid"})
    void rejectsInvalidPaginationAndSort(String query) throws Exception {
        mvc.perform(authorized(get("/api/v1/courses?" + query))).andExpect(status().isBadRequest());
        verify(courses, never()).findByCourseStaus(any(), any());
    }

    @Test
    void listsCurrentTeachersCoursesOfAllStatusesWithCounts() throws Exception {
        Course draft = Course.builder().id(8L).title("Spring").slug("spring")
                .courseStaus(CourseStaus.DRAFT).teacher(teacher).category(course.getCategory()).build();
        when(courses.findByTeacherId(eq(42L), any(Pageable.class)))
                .thenAnswer(i -> new PageImpl<>(List.of(course, draft), i.getArgument(1), 2));
        when(chapters.countGroupByCourseIds(List.of(7L, 8L))).thenReturn(List.<Object[]>of(new Object[]{7L, 2L}));
        when(lessons.countGroupByCourseIds(List.of(7L, 8L))).thenReturn(List.<Object[]>of(new Object[]{7L, 5L}));
        when(enrollments.countGroupByCourseIds(List.of(7L, 8L))).thenReturn(List.<Object[]>of(new Object[]{7L, 3L}));
        when(context.getBean(CourseRatingService.class).getStats(List.of(7L, 8L)))
                .thenReturn(Map.of(7L, new CourseRatingService.Stats(4.5, 12)));

        mvc.perform(authorized(get("/api/v1/courses/me"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.content[0].category").value("Programming"))
                .andExpect(jsonPath("$.data.content[0].chaptersCount").value(2))
                .andExpect(jsonPath("$.data.content[0].lessonCount").value(5))
                .andExpect(jsonPath("$.data.content[0].studentCount").value(3))
                .andExpect(jsonPath("$.data.content[0].rating").value(4.5))
                .andExpect(jsonPath("$.data.content[0].ratingCount").value(12))
                .andExpect(jsonPath("$.data.content[1].rating").doesNotExist())
                .andExpect(jsonPath("$.data.content[1].ratingCount").value(0))
                .andExpect(jsonPath("$.data.content[0].chapters").doesNotExist())
                .andExpect(jsonPath("$.data.content[1].status").value("DRAFT"))
                .andExpect(jsonPath("$.data.content[1].chaptersCount").value(0))
                .andExpect(jsonPath("$.data.content[1].lessonCount").value(0))
                .andExpect(jsonPath("$.data.content[1].studentCount").value(0));
    }

    @Test
    void rejectsMyCoursesWithoutTokenOrWithInvalidSort() throws Exception {
        mvc.perform(get("/api/v1/courses/me")).andExpect(status().isUnauthorized());
        mvc.perform(authorized(get("/api/v1/courses/me?sortBy=password"))).andExpect(status().isBadRequest());
        verify(courses, never()).findByTeacherId(any(), any());
    }

    @Test
    void ownerUpdatesAndUnpublishesCourse() throws Exception {
        mvc.perform(authorized(put("/api/v1/courses/7")).content("{\"title\":\" Updated \"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value("Updated"))
                .andExpect(jsonPath("$.data.slug").value("java-basic"));
        mvc.perform(authorized(delete("/api/v1/courses/7"))).andExpect(status().isOk());
        assertEquals(CourseStaus.UNPUBLISHED, course.getCourseStaus());
    }

    @Test
    void rejectsCourseUpdateAndDeleteByAnotherTeacher() throws Exception {
        course.setTeacher(User.builder().id(99L).build());
        mvc.perform(authorized(put("/api/v1/courses/7")).content("{\"title\":\"Updated\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(authorized(delete("/api/v1/courses/7"))).andExpect(status().isForbidden());
        verify(courses, never()).save(any());
    }

    @Test
    void createsAndUpdatesAndDeletesChapter() throws Exception {
        mvc.perform(authorized(post("/api/v1/chapters")).content("{\"title\":\"Introduction\",\"courseId\":7}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.orderIndex").value(1));
        mvc.perform(authorized(patch("/api/v1/chapters")).content("{\"chapterId\":11,\"title\":\"Updated\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value("Updated"));
        mvc.perform(authorized(delete("/api/v1/chapters/11"))).andExpect(status().isOk());
        verify(chapters).delete(chapter);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CREATE_CHAPTER", "UPDATE_CHAPTER", "DELETE_CHAPTER", "CREATE_LESSON",
            "UPDATE_LESSON", "DELETE_LESSON", "CREATE_CATEGORY"})
    void rejectsAnonymousContentWrites(String operation) throws Exception {
        MockHttpServletRequestBuilder request = switch (operation) {
            case "CREATE_CHAPTER" -> post("/api/v1/chapters").content("{\"title\":\"Intro\",\"courseId\":7}");
            case "UPDATE_CHAPTER" -> patch("/api/v1/chapters").content("{\"chapterId\":11,\"title\":\"Changed\"}");
            case "DELETE_CHAPTER" -> delete("/api/v1/chapters/11");
            case "CREATE_LESSON" -> post("/api/v1/lessons").content(LESSON_BODY);
            case "UPDATE_LESSON" -> patch("/api/v1/lessons").content("{\"lessonId\":21,\"title\":\"Changed\"}");
            case "DELETE_LESSON" -> delete("/api/v1/lessons/21");
            case "CREATE_CATEGORY" -> post("/api/v1/categories").content("{\"title\":\"Programming\",\"categoryType\":\"COURSE\"}");
            default -> throw new IllegalArgumentException(operation);
        };
        mvc.perform(request.contentType(MediaType.APPLICATION_JSON)).andExpect(status().isUnauthorized());
    }

    @Test
    void createsLessonAndPreservesRequestedDuration() throws Exception {
        mvc.perform(authorized(post("/api/v1/lessons")).content(LESSON_BODY))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.id").value("21"));
        verify(lessons).save(argThat(l -> Integer.valueOf(120).equals(l.getDurationSeconds())));
    }

    @Test
    void rejectsLessonCreateByTeacherWhoDoesNotOwnCourse() throws Exception {
        course.setTeacher(User.builder().id(99L).build());
        mvc.perform(authorized(post("/api/v1/lessons")).content(LESSON_BODY))
                .andExpect(status().isForbidden());
        verify(lessons, never()).save(any());
    }

    @Test
    void rejectsBlankVideoKeyWhenUpdatingLesson() throws Exception {
        mvc.perform(authorized(patch("/api/v1/lessons")).content("{\"lessonId\":21,\"videoKey\":\"   \"}"))
                .andExpect(status().isBadRequest());
        verify(lessons, never()).save(any());
    }

    @Test
    void rejectsLessonUpdateByTeacherWhoDoesNotOwnCourse() throws Exception {
        course.setTeacher(User.builder().id(99L).build());

        mvc.perform(authorized(patch("/api/v1/lessons")).content("{\"lessonId\":21,\"title\":\"Changed\"}"))
                .andExpect(status().isForbidden());
        verify(lessons, never()).save(any());
    }

    @Test
    void readsUpdatesAndDeletesLesson() throws Exception {
        lesson.setIsFree(true);
        when(lessons.findByChapterId(11L)).thenReturn(List.of(lesson));
        mvc.perform(authorized(get("/api/v1/lessons?chapterId=11"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value("21"));
        mvc.perform(authorized(get("/api/v1/lessons/21"))).andExpect(status().isOk());
        mvc.perform(authorized(patch("/api/v1/lessons")).content("{\"lessonId\":21,\"title\":\"Changed\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("Changed"));
        mvc.perform(authorized(delete("/api/v1/lessons/21"))).andExpect(status().isOk());
        verify(lessons).delete(lesson);
    }

    @Test
    void doesNotExposePaidVideoKeyToAnonymousCaller() throws Exception {
        mvc.perform(get("/api/v1/lessons/21")).andExpect(status().isUnauthorized());
    }

    @Test
    void createsCategoryWithRequestedType() throws Exception {
        mvc.perform(authorized(post("/api/v1/categories")).content("{\"title\":\"Notes\",\"categoryType\":\"NOTE\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.categoryType").value("NOTE"));
    }

    @Test
    void rejectsCategoryWithoutTitle() throws Exception {
        mvc.perform(authorized(post("/api/v1/categories")).content("{}"))
                .andExpect(status().isBadRequest());
        verify(categories, never()).save(any());
    }

    @Test
    void enrollsFreeCourseUsingJwtIdentityAndReturnsConsistentCreatedCode() throws Exception {
        course.setPrice(BigDecimal.ZERO);
        mvc.perform(authorized(post("/api/v1/enrollments")).content("{\"courseId\":7,\"userId\":99}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.userId").value(42))
                .andExpect(jsonPath("$.data.pricePaid").value(0))
                .andExpect(jsonPath("$.code").value(201));
    }

    @Test
    void paidCourseCannotBeEnrolledWithoutPayment() throws Exception {
        mvc.perform(authorized(post("/api/v1/enrollments")).content("{\"courseId\":7}"))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.code").value(9601));
        verify(enrollments, never()).save(any());
    }

    @Test
    void listsOnlyCurrentUsersEnrollments() throws Exception {
        when(enrollments.findAllByUserId_IdOrderByCreatedAtDesc(42L)).thenReturn(List.of());
        mvc.perform(authorized(get("/api/v1/enrollments/my-enrollments")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        verify(enrollments).findAllByUserId_IdOrderByCreatedAtDesc(42L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"POST", "GET"})
    void rejectsAnonymousEnrollmentRequests(String method) throws Exception {
        String path = method.equals("POST") ? "/api/v1/enrollments" : "/api/v1/enrollments/my-enrollments";
        mvc.perform(request(HttpMethod.valueOf(method), path).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseId\":7}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void readsCourseProgress() throws Exception {
        when(lessons.countByChapter_Course_Id(7L)).thenReturn(4L);
        when(progress.countCompletedLessons(42L, 7L)).thenReturn(1L);
        mvc.perform(authorized(get("/api/v1/courses/7/progress"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.progress").value(25.0));
    }

    @Test
    void updatesProgressForAnEnrolledUser() throws Exception {
        when(enrollments.findByUserIdAndCourseId(42L, 7L)).thenReturn(Optional.of(
                Enrollment.builder().userId(teacher).courseId(course).status(EnrollmentStatus.ACTIVE).build()));
        mvc.perform(authorized(put("/api/v1/lessons/21/progress"))
                        .content("{\"watchedSeconds\":60,\"isCompleted\":false}"))
                .andExpect(status().isOk());
        verify(progress).save(argThat(p -> p.getUser().getId().equals(42L) && p.getWatchedSeconds() == 60));
    }

    @Test
    void rejectsProgressUpdateWithoutEnrollment() throws Exception {
        mvc.perform(authorized(put("/api/v1/lessons/21/progress"))
                        .content("{\"watchedSeconds\":60,\"isCompleted\":false}"))
                .andExpect(status().isForbidden());
        verify(progress, never()).save(any());
    }

    @Test
    void returns404ForProgressOfMissingLesson() throws Exception {
        mvc.perform(authorized(put("/api/v1/lessons/999/progress"))
                        .content("{\"watchedSeconds\":0,\"isCompleted\":false}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.LESSON_NOT_FOUND.getCode()));
    }

    @Test
    void returns404ForProgressOfMissingUser() throws Exception {
        when(users.findById(42L)).thenReturn(Optional.empty());

        mvc.perform(authorized(put("/api/v1/lessons/21/progress"))
                        .content("{\"watchedSeconds\":0,\"isCompleted\":false}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.USER_NOT_FOUND.getCode()));
        verify(progress, never()).save(any());
    }

    private MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + context.getBean(JwtServiceImpl.class)
                        .generateAccessToken(42L, "TEACHER"))
                .contentType(MediaType.APPLICATION_JSON);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    static class TestConfiguration {
        @Bean CourseRepository courses() { return mock(CourseRepository.class); }
        @Bean ChapterRepository chapters() { return mock(ChapterRepository.class); }
        @Bean LessonRepository lessons() { return mock(LessonRepository.class); }
        @Bean CategoryRepository categories() { return mock(CategoryRepository.class); }
        @Bean EnrollmentRepository enrollments() { return mock(EnrollmentRepository.class); }
        @Bean LessonProgressRepository progress() { return mock(LessonProgressRepository.class); }
        @Bean UserRepository users() { return mock(UserRepository.class); }
        @Bean UserDetailsService userDetailsService() { return mock(UserDetailsService.class); }
        @Bean FileService fileService() { return mock(FileService.class); }
        @Bean CourseReviewService courseReviewService() { return mock(CourseReviewService.class); }
        @Bean CourseRatingService courseRatingService() { return mock(CourseRatingService.class); }
    }
}
