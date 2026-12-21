package vn.elearning.backend_elearing.admin.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import vn.elearning.backend_elearing.admin.dto.response.AdminRatingResponse;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.CourseRating;
import vn.elearning.backend_elearing.course.repository.CourseRatingRepository;
import vn.elearning.backend_elearing.user.entity.User;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AdminRatingServiceImplTest {

    private CourseRatingRepository ratingRepository;
    private AuditLogService auditLogService;
    private AdminRatingServiceImpl service;
    private CourseRating rating;

    @BeforeEach
    void setUp() {
        ratingRepository = mock(CourseRatingRepository.class);
        auditLogService = mock(AuditLogService.class);
        service = new AdminRatingServiceImpl(ratingRepository, auditLogService);
        User user = new User();
        user.setId(21L);
        user.setFullName("Hoàng Gia Bảo");
        Course course = Course.builder().id(10L).title("Spring Boot").build();
        rating = CourseRating.builder().id(7L).course(course).user(user).stars(1).comment("Quảng cáo").build();
        when(ratingRepository.saveAndFlush(any(CourseRating.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void setHidden_hidesAndWritesAuditLog() {
        when(ratingRepository.findWithUserAndCourse(7L)).thenReturn(Optional.of(rating));

        AdminRatingResponse res = service.setHidden(7L, true);

        assertThat(res.hidden()).isTrue();
        assertThat(res.courseTitle()).isEqualTo("Spring Boot");
        verify(auditLogService).record(eq(AuditAction.RATING_HIDDEN), eq(AuditTargetType.RATING), eq(7L), contains("Hoàng Gia Bảo"));
    }

    @Test
    void setHidden_showAgain_writesShownLog() {
        rating.setHidden(true);
        when(ratingRepository.findWithUserAndCourse(7L)).thenReturn(Optional.of(rating));

        assertThat(service.setHidden(7L, false).hidden()).isFalse();
        verify(auditLogService).record(eq(AuditAction.RATING_SHOWN), eq(AuditTargetType.RATING), eq(7L), anyString());
    }

    @Test
    void setHidden_sameState_noSaveNoLog() {
        when(ratingRepository.findWithUserAndCourse(7L)).thenReturn(Optional.of(rating));

        service.setHidden(7L, false);

        verify(ratingRepository, never()).saveAndFlush(any());
        verifyNoInteractions(auditLogService);
    }

    @Test
    void setHidden_unknownRating_notFound() {
        when(ratingRepository.findWithUserAndCourse(8L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.setHidden(8L, true))
                .extracting("errorCode").isEqualTo(ErrorCode.RATING_NOT_FOUND);
    }

    @Test
    void getRatings_passesFiltersAndMapsCourseTitle() {
        when(ratingRepository.findForAdmin(eq(true), eq(10L), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(rating), inv.getArgument(2), 1));

        PageResponse<AdminRatingResponse> page = service.getRatings(true, 10L, 1, 20);

        assertThat(page.content()).singleElement().extracting(AdminRatingResponse::courseTitle).isEqualTo("Spring Boot");
    }

    @Test
    void getRatings_sizeTooLarge_rejected() {
        assertThatThrownBy(() -> service.getRatings(null, null, 1, 51))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_REQUEST);
    }
}
