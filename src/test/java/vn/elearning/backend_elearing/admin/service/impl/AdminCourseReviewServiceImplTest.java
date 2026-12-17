package vn.elearning.backend_elearing.admin.service.impl;

import java.util.Map;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import vn.elearning.backend_elearing.admin.dto.response.AdminCourseApprovalResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.response.CourseReviewResponse;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.CourseReview;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.ReviewAction;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.CourseReviewRepository;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AdminCourseReviewServiceImplTest {

    private static final long ADMIN_ID = 99L;
    private static final long COURSE_ID = 10L;

    private CourseRepository courseRepository;
    private CourseReviewRepository reviewRepository;
    private LessonRepository lessonRepository;
    private UserRepository userRepository;
    private AdminCourseReviewServiceImpl service;
    private AuditLogService auditLogService;
    private NotificationPublisher notificationPublisher;
    private User admin;
    private User teacher;
    private Category category;

    @BeforeEach
    void setUp() {
        courseRepository = mock(CourseRepository.class);
        reviewRepository = mock(CourseReviewRepository.class);
        lessonRepository = mock(LessonRepository.class);
        userRepository = mock(UserRepository.class);
        auditLogService = mock(AuditLogService.class);
        notificationPublisher = mock(NotificationPublisher.class);
        service = new AdminCourseReviewServiceImpl(courseRepository, reviewRepository, lessonRepository, userRepository,
                auditLogService, notificationPublisher);

        admin = new User();
        admin.setId(ADMIN_ID);
        admin.setFullName("Quan Tri");
        teacher = new User();
        teacher.setId(5L);
        teacher.setFullName("Giang Vien A");
        teacher.setEmail("gv@x.vn");
        category = new Category();
        category.setId(1L);
        category.setTitle("Lap trinh");

        when(userRepository.findById(ADMIN_ID)).thenReturn(Optional.of(admin));
        when(reviewRepository.save(any(CourseReview.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Course course(long id, CourseStaus status) {
        return Course.builder().id(id).title("Khoa " + id).slug("khoa-" + id).courseStaus(status)
                .teacher(teacher).category(category).build();
    }

    private Course lockedCourse(CourseStaus status) {
        Course course = course(COURSE_ID, status);
        when(courseRepository.findForUpdateById(COURSE_ID)).thenReturn(Optional.of(course));
        return course;
    }

    // ---------- getApprovals ----------

    @Test
    void approvals_defaultsToPendingAndFillsCounts() {
        Course a = course(1L, CourseStaus.PENDING);
        Course b = course(2L, CourseStaus.PENDING);
        Instant submitted = Instant.parse("2026-12-09T02:00:00Z");
        when(courseRepository.findWithTeacherByCourseStaus(eq(CourseStaus.PENDING), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(a, b), PageRequest.of(0, 10), 2));
        when(lessonRepository.countGroupByCourseIds(List.of(1L, 2L)))
                .thenReturn(List.<Object[]>of(new Object[]{1L, 4L}));
        when(reviewRepository.findLatestAtGroupByCourseIds(List.of(1L, 2L), ReviewAction.SUBMIT))
                .thenReturn(List.<Object[]>of(new Object[]{1L, submitted}));

        PageResponse<AdminCourseApprovalResponse> page = service.getApprovals(null, 1, 10);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(courseRepository).findWithTeacherByCourseStaus(eq(CourseStaus.PENDING), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id")));

        assertThat(page.content()).hasSize(2);
        AdminCourseApprovalResponse first = page.content().get(0);
        assertThat(first.id()).isEqualTo(1L);
        assertThat(first.categoryName()).isEqualTo("Lap trinh");
        assertThat(first.teacherName()).isEqualTo("Giang Vien A");
        assertThat(first.teacherEmail()).isEqualTo("gv@x.vn");
        assertThat(first.lessonCount()).isEqualTo(4L);
        assertThat(first.submittedAt()).isEqualTo(submitted);
        AdminCourseApprovalResponse second = page.content().get(1);
        assertThat(second.lessonCount()).isZero();
        assertThat(second.submittedAt()).isNull();
    }

    @Test
    void approvals_usesGivenStatusAndSkipsCountsWhenEmpty() {
        when(courseRepository.findWithTeacherByCourseStaus(eq(CourseStaus.PUBLISHED), any(Pageable.class)))
                .thenReturn(Page.empty(PageRequest.of(1, 5)));

        PageResponse<AdminCourseApprovalResponse> page = service.getApprovals(CourseStaus.PUBLISHED, 2, 5);

        assertThat(page.content()).isEmpty();
        verify(lessonRepository, never()).countGroupByCourseIds(anyList());
        verify(reviewRepository, never()).findLatestAtGroupByCourseIds(anyList(), any());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void approvals_rejectsBadPage(int page) {
        assertErrorCode(() -> service.getApprovals(null, page, 10), ErrorCode.INVALID_REQUEST);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 101})
    void approvals_rejectsBadSize(int size) {
        assertErrorCode(() -> service.getApprovals(null, 1, size), ErrorCode.INVALID_REQUEST);
    }

    // ---------- approve / reject ----------

    @Test
    void approve_publishesAndRecordsApprove() {
        Course course = lockedCourse(CourseStaus.PENDING);

        CourseReviewResponse response = service.approve(ADMIN_ID, COURSE_ID);

        assertThat(course.getCourseStaus()).isEqualTo(CourseStaus.PUBLISHED);
        verify(courseRepository).save(course);
        CourseReview saved = capturedReview();
        assertThat(saved.getAction()).isEqualTo(ReviewAction.APPROVE);
        assertThat(saved.getActor()).isSameAs(admin);
        assertThat(saved.getReason()).isNull();
        assertThat(response.courseStatus()).isEqualTo(CourseStaus.PUBLISHED);
        assertThat(response.actorName()).isEqualTo("Quan Tri");
    }

    @Test
    void reject_movesToDraftAndStoresStrippedReason() {
        Course course = lockedCourse(CourseStaus.PENDING);

        CourseReviewResponse response = service.reject(ADMIN_ID, COURSE_ID, "  Thiếu mô tả  ");

        assertThat(course.getCourseStaus()).isEqualTo(CourseStaus.DRAFT);
        CourseReview saved = capturedReview();
        assertThat(saved.getAction()).isEqualTo(ReviewAction.REJECT);
        assertThat(saved.getReason()).isEqualTo("Thiếu mô tả");
        assertThat(response.reason()).isEqualTo("Thiếu mô tả");
        assertThat(response.courseStatus()).isEqualTo(CourseStaus.DRAFT);
        verify(auditLogService).record(eq(admin), eq(AuditAction.COURSE_REJECTED), eq(AuditTargetType.COURSE),
                eq(COURSE_ID), org.mockito.ArgumentMatchers.endsWith("| Lý do: Thiếu mô tả"));
    }

    @ParameterizedTest
    @EnumSource(value = CourseStaus.class, names = {"DRAFT", "PUBLISHED", "UNPUBLISHED"})
    void approve_rejectsNonPending(CourseStaus status) {
        Course course = lockedCourse(status);

        assertErrorCode(() -> service.approve(ADMIN_ID, COURSE_ID), ErrorCode.ADMIN_COURSE_NOT_PENDING);
        assertThat(course.getCourseStaus()).isEqualTo(status);
        verifyNoWrites();
    }

    @Test
    void reject_rejectsNonPending() {
        lockedCourse(CourseStaus.PUBLISHED);

        assertErrorCode(() -> service.reject(ADMIN_ID, COURSE_ID, "x"), ErrorCode.ADMIN_COURSE_NOT_PENDING);
        verifyNoWrites();
    }

    @Test
    void reject_requiresReason() {
        assertErrorCode(() -> service.reject(ADMIN_ID, COURSE_ID, "   "), ErrorCode.INVALID_REQUEST);
        verify(courseRepository, never()).findForUpdateById(any());
        verifyNoWrites();
    }

    @Test
    void approve_courseNotFound() {
        when(courseRepository.findForUpdateById(COURSE_ID)).thenReturn(Optional.empty());

        assertErrorCode(() -> service.approve(ADMIN_ID, COURSE_ID), ErrorCode.COURSE_NOT_FOUND);
        verifyNoWrites();
    }

    // ---------- getReviews ----------

    @Test
    void reviews_returnsHistoryInRepositoryOrder() {
        Course course = course(COURSE_ID, CourseStaus.DRAFT);
        when(courseRepository.existsById(COURSE_ID)).thenReturn(true);
        CourseReview reject = CourseReview.builder().id(2L).course(course).actor(admin)
                .action(ReviewAction.REJECT).reason("Thiếu mô tả").build();
        CourseReview submit = CourseReview.builder().id(1L).course(course).actor(teacher)
                .action(ReviewAction.SUBMIT).build();
        when(reviewRepository.findByCourse_IdOrderByCreatedAtDescIdDesc(COURSE_ID)).thenReturn(List.of(reject, submit));

        List<CourseReviewResponse> history = service.getReviews(COURSE_ID);

        assertThat(history).extracting(CourseReviewResponse::action)
                .containsExactly(ReviewAction.REJECT, ReviewAction.SUBMIT);
        assertThat(history).extracting(CourseReviewResponse::actorName)
                .containsExactly("Quan Tri", "Giang Vien A");
    }

    @Test
    void reviews_courseNotFound() {
        when(courseRepository.existsById(COURSE_ID)).thenReturn(false);

        assertErrorCode(() -> service.getReviews(COURSE_ID), ErrorCode.COURSE_NOT_FOUND);
    }

    private CourseReview capturedReview() {
        ArgumentCaptor<CourseReview> captor = ArgumentCaptor.forClass(CourseReview.class);
        verify(reviewRepository).save(captor.capture());
        return captor.getValue();
    }

    private void verifyNoWrites() {
        verify(courseRepository, never()).save(any());
        verify(reviewRepository, never()).save(any());
    }

    private static void assertErrorCode(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(expected);
    }

    // ---------- thông báo ----------

    @Test
    void approve_notifiesTeacher() {
        lockedCourse(CourseStaus.PENDING);

        service.approve(ADMIN_ID, COURSE_ID);

        verify(notificationPublisher).publish(NotificationType.COURSE_APPROVED, 5L, Map.of(
                "courseId", String.valueOf(COURSE_ID), "courseSlug", "khoa-" + COURSE_ID,
                "courseTitle", "Khoa " + COURSE_ID));
    }

    @Test
    void reject_notifiesTeacherWithReason() {
        lockedCourse(CourseStaus.PENDING);

        service.reject(ADMIN_ID, COURSE_ID, "  Thiếu mô tả  ");

        verify(notificationPublisher).publish(eq(NotificationType.COURSE_REJECTED), eq(5L),
                org.mockito.ArgumentMatchers.argThat(p -> "Thiếu mô tả".equals(p.get("reason"))));
    }

    @Test
    void nonPending_doesNotNotify() {
        lockedCourse(CourseStaus.DRAFT);

        assertThatThrownBy(() -> service.approve(ADMIN_ID, COURSE_ID));
        verifyNoInteractions(notificationPublisher);
    }
}
