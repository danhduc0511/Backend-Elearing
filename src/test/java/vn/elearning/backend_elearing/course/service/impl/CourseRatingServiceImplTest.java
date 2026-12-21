package vn.elearning.backend_elearing.course.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.RatingReplyRequest;
import vn.elearning.backend_elearing.course.dto.request.RatingRequest;
import vn.elearning.backend_elearing.course.dto.response.MyRatingResponse;
import vn.elearning.backend_elearing.course.dto.response.RatingResponse;
import vn.elearning.backend_elearing.course.dto.response.RatingSummaryResponse;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.CourseRating;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.enums.RatingBlockReason;
import vn.elearning.backend_elearing.course.repository.CourseRatingRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.service.CourseRatingService;
import vn.elearning.backend_elearing.notification.dto.NotificationParams;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CourseRatingServiceImplTest {

    private static final long TEACHER_ID = 5L;
    private static final long STUDENT_ID = 21L;
    private static final long COURSE_ID = 10L;
    private static final Instant NOW = Instant.parse("2026-12-21T08:00:00Z");

    private CourseRepository courseRepository;
    private EnrollmentRepository enrollmentRepository;
    private CourseRatingRepository ratingRepository;
    private UserRepository userRepository;
    private NotificationPublisher publisher;
    private CourseRatingServiceImpl service;
    private Course course;
    private User student;

    @BeforeEach
    void setUp() {
        courseRepository = mock(CourseRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        ratingRepository = mock(CourseRatingRepository.class);
        userRepository = mock(UserRepository.class);
        publisher = mock(NotificationPublisher.class);
        service = new CourseRatingServiceImpl(courseRepository, enrollmentRepository, ratingRepository,
                userRepository, publisher, Clock.fixed(NOW, ZoneOffset.UTC));

        User teacher = new User();
        teacher.setId(TEACHER_ID);
        teacher.setFullName("Trần Văn Hùng");
        student = new User();
        student.setId(STUDENT_ID);
        student.setFullName("Lê Thu Hà");
        course = Course.builder().id(COURSE_ID).title("Java OOP").slug("java-oop")
                .courseStaus(CourseStaus.PUBLISHED).teacher(teacher).build();
        when(courseRepository.findById(COURSE_ID)).thenReturn(Optional.of(course));
        when(userRepository.findById(STUDENT_ID)).thenReturn(Optional.of(student));
        when(ratingRepository.saveAndFlush(any(CourseRating.class))).thenAnswer(inv -> {
            CourseRating r = inv.getArgument(0);
            if (r.getId() == null) r.setId(99L);
            return r;
        });
    }

    private void enrolled(EnrollmentStatus status) {
        when(enrollmentRepository.findByUserIdAndCourseId(STUDENT_ID, COURSE_ID))
                .thenReturn(Optional.of(Enrollment.builder().status(status).build()));
    }

    private CourseRating rating(long id, int stars) {
        return CourseRating.builder().id(id).course(course).user(student).stars(stars).build();
    }

    @Test
    void create_boughtCourse_savesTrimmedCommentAndNotifiesTeacher() {
        enrolled(EnrollmentStatus.ACTIVE);

        RatingResponse res = service.create(COURSE_ID, STUDENT_ID, new RatingRequest(4, "  Bài giảng rõ ràng.  "));

        assertThat(res.stars()).isEqualTo(4);
        assertThat(res.comment()).isEqualTo("Bài giảng rõ ràng.");
        assertThat(res.author().fullName()).isEqualTo("Lê Thu Hà");
        ArgumentCaptor<Map<String, String>> params = ArgumentCaptor.captor();
        verify(publisher).publish(eq(NotificationType.COURSE_RATED), eq(TEACHER_ID), params.capture());
        assertThat(params.getValue())
                .containsEntry(NotificationParams.STUDENT_NAME, "Lê Thu Hà")
                .containsEntry(NotificationParams.STARS, "4")
                .containsEntry(NotificationParams.COURSE_ID, "10");
    }

    @Test
    void create_completedEnrollmentAndBlankComment_storesNullComment() {
        enrolled(EnrollmentStatus.COMPLETED);

        RatingResponse res = service.create(COURSE_ID, STUDENT_ID, new RatingRequest(5, "   "));

        assertThat(res.comment()).isNull();
    }

    @Test
    void create_notBought_throwsNotEnrolled() {
        when(enrollmentRepository.findByUserIdAndCourseId(STUDENT_ID, COURSE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(COURSE_ID, STUDENT_ID, new RatingRequest(5, null)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.RATING_NOT_ENROLLED);
        verify(ratingRepository, never()).saveAndFlush(any());
        verifyNoInteractions(publisher);
    }

    @Test
    void create_cancelledEnrollment_throwsNotEnrolled() {
        enrolled(EnrollmentStatus.CANCELLED);

        assertThatThrownBy(() -> service.create(COURSE_ID, STUDENT_ID, new RatingRequest(5, null)))
                .extracting("errorCode").isEqualTo(ErrorCode.RATING_NOT_ENROLLED);
    }

    @Test
    void create_teacherOwnCourse_throwsOwnCourse() {
        assertThatThrownBy(() -> service.create(COURSE_ID, TEACHER_ID, new RatingRequest(5, null)))
                .extracting("errorCode").isEqualTo(ErrorCode.RATING_OWN_COURSE);
    }

    @Test
    void create_alreadyRated_throwsConflict() {
        enrolled(EnrollmentStatus.ACTIVE);
        when(ratingRepository.existsByCourse_IdAndUser_Id(COURSE_ID, STUDENT_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.create(COURSE_ID, STUDENT_ID, new RatingRequest(5, null)))
                .extracting("errorCode").isEqualTo(ErrorCode.RATING_ALREADY_EXISTS);
    }

    @Test
    void create_concurrentDuplicate_mapsUniqueViolationToConflict() {
        enrolled(EnrollmentStatus.ACTIVE);
        when(ratingRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq"));

        assertThatThrownBy(() -> service.create(COURSE_ID, STUDENT_ID, new RatingRequest(5, null)))
                .extracting("errorCode").isEqualTo(ErrorCode.RATING_ALREADY_EXISTS);
        verifyNoInteractions(publisher);
    }

    @Test
    void anyAction_onUnpublishedCourse_throwsCourseNotFound() {
        course.setCourseStaus(CourseStaus.DRAFT);

        assertThatThrownBy(() -> service.getSummary(COURSE_ID))
                .extracting("errorCode").isEqualTo(ErrorCode.COURSE_NOT_FOUND);
    }

    @Test
    void getMine_explainsWhyUserCannotRate() {
        when(enrollmentRepository.findByUserIdAndCourseId(STUDENT_ID, COURSE_ID)).thenReturn(Optional.empty());

        MyRatingResponse mine = service.getMine(COURSE_ID, STUDENT_ID);

        assertThat(mine.rating()).isNull();
        assertThat(mine.canRate()).isFalse();
        assertThat(mine.reason()).isEqualTo(RatingBlockReason.NOT_ENROLLED);
        assertThat(service.getMine(COURSE_ID, TEACHER_ID).reason()).isEqualTo(RatingBlockReason.OWN_COURSE);
    }

    @Test
    void getMine_existingRating_returnsItWithoutCanRate() {
        when(ratingRepository.findByCourseAndUser(COURSE_ID, STUDENT_ID)).thenReturn(Optional.of(rating(7L, 3)));

        MyRatingResponse mine = service.getMine(COURSE_ID, STUDENT_ID);

        assertThat(mine.rating().id()).isEqualTo(7L);
        assertThat(mine.canRate()).isFalse();
        assertThat(mine.reason()).isNull();
    }

    @Test
    void getSummary_fillsAllFiveLevelsAndRoundsAverage() {
        List<CourseRatingRepository.StarCount> counts = List.of(starCount(5, 2), starCount(4, 1));
        when(ratingRepository.countByStars(COURSE_ID)).thenReturn(counts);
        when(ratingRepository.countByCourse_IdAndHiddenFalseAndReplyIsNull(COURSE_ID)).thenReturn(2L);

        RatingSummaryResponse summary = service.getSummary(COURSE_ID);

        assertThat(summary.average()).isEqualTo(4.7);
        assertThat(summary.count()).isEqualTo(3);
        assertThat(summary.distribution()).extracting(RatingSummaryResponse.StarCount::stars)
                .containsExactly(5, 4, 3, 2, 1);
        assertThat(summary.distribution()).extracting(RatingSummaryResponse.StarCount::count)
                .containsExactly(2L, 1L, 0L, 0L, 0L);
        assertThat(summary.unrepliedCount()).isEqualTo(2);
    }

    @Test
    void getSummary_noRatings_averageIsNull() {
        when(ratingRepository.countByStars(COURSE_ID)).thenReturn(List.of());

        assertThat(service.getSummary(COURSE_ID).average()).isNull();
    }

    @Test
    void getRatings_starsOutOfRange_rejected() {
        assertThatThrownBy(() -> service.getRatings(COURSE_ID, 6, false, 1, 10))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_REQUEST);
        assertThatThrownBy(() -> service.getRatings(COURSE_ID, null, false, 1, 51))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    void updateMine_changesStarsAndComment_withoutNotifying() {
        CourseRating mine = rating(7L, 3);
        when(ratingRepository.findByCourseAndUser(COURSE_ID, STUDENT_ID)).thenReturn(Optional.of(mine));

        RatingResponse res = service.updateMine(COURSE_ID, STUDENT_ID, new RatingRequest(5, "Hay hơn rồi"));

        assertThat(res.stars()).isEqualTo(5);
        assertThat(res.comment()).isEqualTo("Hay hơn rồi");
        verifyNoInteractions(publisher);
    }

    @Test
    void deleteMine_noRating_throwsNotFound() {
        when(ratingRepository.findByCourseAndUser(COURSE_ID, STUDENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteMine(COURSE_ID, STUDENT_ID))
                .extracting("errorCode").isEqualTo(ErrorCode.RATING_NOT_FOUND);
    }

    @Test
    void reply_byCourseTeacher_setsReplyAndTime() {
        when(ratingRepository.findWithUserAndCourse(7L)).thenReturn(Optional.of(rating(7L, 4)));

        RatingResponse res = service.reply(COURSE_ID, 7L, TEACHER_ID, new RatingReplyRequest("  Cảm ơn bạn.  "));

        assertThat(res.reply().content()).isEqualTo("Cảm ơn bạn.");
        assertThat(res.reply().repliedAt()).isEqualTo(NOW);
    }

    @Test
    void reply_byOtherTeacher_forbidden() {
        when(ratingRepository.findWithUserAndCourse(7L)).thenReturn(Optional.of(rating(7L, 4)));

        assertThatThrownBy(() -> service.reply(COURSE_ID, 7L, 999L, new RatingReplyRequest("x")))
                .extracting("errorCode").isEqualTo(ErrorCode.RATING_REPLY_FORBIDDEN);
    }

    @Test
    void reply_ratingOfAnotherCourse_notFound() {
        when(ratingRepository.findWithUserAndCourse(7L)).thenReturn(Optional.of(rating(7L, 4)));

        assertThatThrownBy(() -> service.reply(11L, 7L, TEACHER_ID, new RatingReplyRequest("x")))
                .extracting("errorCode").isEqualTo(ErrorCode.RATING_NOT_FOUND);
    }

    @Test
    void deleteReply_clearsReplyAndTime() {
        CourseRating r = rating(7L, 4);
        r.setReply("Cảm ơn");
        r.setRepliedAt(NOW);
        when(ratingRepository.findWithUserAndCourse(7L)).thenReturn(Optional.of(r));

        service.deleteReply(COURSE_ID, 7L, TEACHER_ID);

        assertThat(r.getReply()).isNull();
        assertThat(r.getRepliedAt()).isNull();
    }

    @Test
    void getStats_roundsAverageAndSkipsEmptyInput() {
        CourseRatingRepository.CourseRatingStats s = mock(CourseRatingRepository.CourseRatingStats.class);
        when(s.getCourseId()).thenReturn(COURSE_ID);
        when(s.getAverage()).thenReturn(4.5156);
        when(s.getCount()).thenReturn(128L);
        when(ratingRepository.findStats(List.of(COURSE_ID))).thenReturn(List.of(s));

        Map<Long, CourseRatingService.Stats> stats = service.getStats(List.of(COURSE_ID));

        assertThat(stats.get(COURSE_ID)).isEqualTo(new CourseRatingService.Stats(4.5, 128));
        assertThat(service.getStats(List.of())).isEmpty();
    }

    private static CourseRatingRepository.StarCount starCount(int stars, long count) {
        CourseRatingRepository.StarCount c = mock(CourseRatingRepository.StarCount.class);
        when(c.getStars()).thenReturn(stars);
        when(c.getCount()).thenReturn(count);
        return c;
    }
}
