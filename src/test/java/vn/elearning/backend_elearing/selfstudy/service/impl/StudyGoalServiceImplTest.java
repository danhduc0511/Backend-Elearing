package vn.elearning.backend_elearing.selfstudy.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.repository.LessonProgressRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.selfstudy.dto.request.UpdateGoalRequest;
import vn.elearning.backend_elearing.selfstudy.dto.response.GoalResponse;
import vn.elearning.backend_elearing.selfstudy.entity.StudyGoal;
import vn.elearning.backend_elearing.selfstudy.entity.StudyGoalCourse;
import vn.elearning.backend_elearing.selfstudy.repository.StudyGoalRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StudyGoalServiceImplTest {

    private static final Long USER = 42L;
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    // 21/12/2026 theo giờ Việt Nam
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T03:00:00Z"), ZONE);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);

    private StudyGoalRepository goalRepository;
    private EnrollmentRepository enrollmentRepository;
    private LessonRepository lessonRepository;
    private LessonProgressRepository progressRepository;
    private StudyGoalServiceImpl service;

    @BeforeEach
    void setUp() {
        goalRepository = mock(StudyGoalRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        lessonRepository = mock(LessonRepository.class);
        progressRepository = mock(LessonProgressRepository.class);
        service = new StudyGoalServiceImpl(goalRepository, enrollmentRepository, lessonRepository,
                progressRepository, CLOCK);
        when(goalRepository.save(any(StudyGoal.class))).thenAnswer(inv -> inv.getArgument(0));
        // Đã đăng ký Java OOP (183, 20 bài, xong 8) và SQL (190, 20 bài, xong 10)
        when(enrollmentRepository.findWithCourseByUserAndStatusIn(eq(USER), anyCollection()))
                .thenReturn(List.of(enrollment(183L, "Java OOP"), enrollment(190L, "SQL")));
        when(lessonRepository.countGroupByCourseIds(anyCollection()))
                .thenReturn(List.of(new Object[]{183L, 20L}, new Object[]{190L, 20L}));
        when(progressRepository.countCompletedLessons(USER, 183L)).thenReturn(8L);
        when(progressRepository.countCompletedLessons(USER, 190L)).thenReturn(10L);
    }

    @Test
    void returnsDefaultWhenNoGoal() {
        when(goalRepository.findByUserId(USER)).thenReturn(Optional.empty());

        GoalResponse response = service.getGoal(USER);

        assertThat(response.skillName()).isNull();
        assertThat(response.dailyLimit()).isEqualTo(5);
        assertThat(response.courses()).isEmpty();
        assertThat(response.totalLessons()).isZero();
        assertThat(response.expectedLessons()).isNull();
    }

    @Test
    void getsProgressInGoalOrderAndSkipsCancelledCourses() {
        StudyGoal goal = goal(List.of(190L, 183L, 999L), LocalDate.of(2027, 1, 20),
                LocalDate.of(2026, 12, 1), 10);
        when(goalRepository.findByUserId(USER)).thenReturn(Optional.of(goal));

        GoalResponse response = service.getGoal(USER);

        assertThat(response.courses()).extracting(GoalResponse.CourseProgress::id).containsExactly(190L, 183L);
        assertThat(response.completedLessons()).isEqualTo(18);
        assertThat(response.totalLessons()).isEqualTo(40);
        assertThat(response.progressPercent()).isEqualTo(45);
        // 50 ngày, qua 20: 10 + 30*20/50 = 22
        assertThat(response.expectedLessons()).isEqualTo(22);
    }

    @Test
    void newGoalStartsPlanTodayFromLessonsAlreadyDone() {
        when(goalRepository.findByUserId(USER)).thenReturn(Optional.empty());

        GoalResponse response = service.updateGoal(USER, request(List.of(183L, 190L), LocalDate.of(2027, 3, 1)));

        StudyGoal saved = savedGoal();
        assertThat(saved.getUserId()).isEqualTo(USER);
        assertThat(saved.getPlanStartDate()).isEqualTo(TODAY);
        assertThat(saved.getPlanStartCompleted()).isEqualTo(18);
        assertThat(saved.getCourses()).containsExactly(new StudyGoalCourse(183L, 0), new StudyGoalCourse(190L, 1));
        assertThat(saved.getSkillName()).isEqualTo("Backend Java");
        assertThat(response.expectedLessons()).isEqualTo(18);
    }

    @Test
    void reorderingCoursesKeepsPlanStart() {
        LocalDate target = LocalDate.of(2027, 3, 1);
        StudyGoal goal = goal(List.of(183L, 190L), target, LocalDate.of(2026, 12, 1), 5);
        when(goalRepository.findByUserId(USER)).thenReturn(Optional.of(goal));

        service.updateGoal(USER, request(List.of(190L, 183L), target));

        assertThat(goal.getPlanStartDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(goal.getPlanStartCompleted()).isEqualTo(5);
        assertThat(goal.getCourses()).containsExactly(new StudyGoalCourse(190L, 0), new StudyGoalCourse(183L, 1));
    }

    @Test
    void changingTargetDateResetsPlanStart() {
        StudyGoal goal = goal(List.of(183L, 190L), LocalDate.of(2027, 3, 1), LocalDate.of(2026, 12, 1), 5);
        when(goalRepository.findByUserId(USER)).thenReturn(Optional.of(goal));

        service.updateGoal(USER, request(List.of(183L, 190L), LocalDate.of(2027, 4, 1)));

        assertThat(goal.getPlanStartDate()).isEqualTo(TODAY);
        assertThat(goal.getPlanStartCompleted()).isEqualTo(18);
    }

    @Test
    void rejectsCourseNotEnrolled() {
        assertThatThrownBy(() -> service.updateGoal(USER, request(List.of(183L, 555L), null)))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.GOAL_COURSE_INVALID));
        verify(goalRepository, never()).save(any());
    }

    @Test
    void rejectsDuplicateCourses() {
        assertThatThrownBy(() -> service.updateGoal(USER, request(List.of(183L, 183L), null)))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.GOAL_COURSE_INVALID));
    }

    private StudyGoal savedGoal() {
        var captor = org.mockito.ArgumentCaptor.forClass(StudyGoal.class);
        verify(goalRepository).save(captor.capture());
        return captor.getValue();
    }

    private static UpdateGoalRequest request(List<Long> courseIds, LocalDate target) {
        return new UpdateGoalRequest("  Backend Java ", target, courseIds, 5);
    }

    private static StudyGoal goal(List<Long> courseIds, LocalDate target, LocalDate planStart, int planCompleted) {
        List<StudyGoalCourse> courses = new ArrayList<>();
        for (int i = 0; i < courseIds.size(); i++) {
            courses.add(new StudyGoalCourse(courseIds.get(i), i));
        }
        return StudyGoal.builder().id(1L).userId(USER).skillName("Backend Java").targetDate(target)
                .planStartDate(planStart).planStartCompleted(planCompleted).courses(courses).build();
    }

    private static Enrollment enrollment(Long courseId, String title) {
        Course course = new Course();
        course.setId(courseId);
        course.setTitle(title);
        Enrollment enrollment = new Enrollment();
        enrollment.setCourseId(course);
        return enrollment;
    }
}
