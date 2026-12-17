package vn.elearning.backend_elearing.notification.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.notification.dto.response.NotificationResponse;
import vn.elearning.backend_elearing.notification.entity.Notification;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.repository.NotificationRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class NotificationServiceImplTest {

    private static final Long USER_ID = 7L;

    private NotificationRepository repository;
    private NotificationServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(NotificationRepository.class);
        service = new NotificationServiceImpl(repository);
    }

    private static Notification notification(long id, boolean read) {
        Notification n = Notification.builder().id(id).userId(USER_ID).type(NotificationType.COURSE_APPROVED)
                .title("Khóa học đã được duyệt").content("Khóa Java đã được duyệt").link("/courses/java")
                .read(read).build();
        n.setCreatedAt(Instant.parse("2026-12-17T07:00:00Z"));
        return n;
    }

    @Test
    void list_newestFirstAndMapsFields() {
        when(repository.findByUserId(eq(USER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(notification(3L, false)), PageRequest.of(1, 5), 6));

        PageResponse<NotificationResponse> page = service.getMyNotifications(USER_ID, 2, 5);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findByUserId(eq(USER_ID), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
        assertThat(pageable.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        assertThat(page.page()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(6);
        NotificationResponse first = page.content().get(0);
        assertThat(first.id()).isEqualTo(3L);
        assertThat(first.type()).isEqualTo(NotificationType.COURSE_APPROVED);
        assertThat(first.link()).isEqualTo("/courses/java");
        assertThat(first.read()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"0,10", "1,0", "1,51"})
    void list_rejectsBadPaging(int page, int size) {
        assertThatThrownBy(() -> service.getMyNotifications(USER_ID, page, size))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.INVALID_REQUEST);
        verifyNoInteractions(repository);
    }

    @Test
    void countUnread_returnsRepositoryCount() {
        when(repository.countByUserIdAndReadFalse(USER_ID)).thenReturn(4L);

        assertThat(service.countUnread(USER_ID).count()).isEqualTo(4L);
    }

    @Test
    void markRead_setsReadAndReadAt() {
        Notification n = notification(3L, false);
        when(repository.findByIdAndUserId(3L, USER_ID)).thenReturn(Optional.of(n));

        NotificationResponse response = service.markRead(USER_ID, 3L);

        assertThat(n.isRead()).isTrue();
        assertThat(n.getReadAt()).isNotNull();
        assertThat(response.read()).isTrue();
        assertThat(response.readAt()).isEqualTo(n.getReadAt());
    }

    @Test
    void markRead_alreadyReadKeepsReadAt() {
        Notification n = notification(3L, true);
        Instant firstRead = Instant.parse("2026-12-17T08:00:00Z");
        n.setReadAt(firstRead);
        when(repository.findByIdAndUserId(3L, USER_ID)).thenReturn(Optional.of(n));

        assertThat(service.markRead(USER_ID, 3L).readAt()).isEqualTo(firstRead);
    }

    @Test
    void markRead_otherUsersNotificationIsNotFound() {
        when(repository.findByIdAndUserId(3L, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markRead(USER_ID, 3L))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.NOTIFICATION_NOT_FOUND);
    }

    @Test
    void markAllRead_returnsUpdatedCount() {
        when(repository.markAllRead(eq(USER_ID), any(Instant.class))).thenReturn(5);

        assertThat(service.markAllRead(USER_ID).updated()).isEqualTo(5);
    }
}
