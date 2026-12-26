package vn.elearning.backend_elearing.community.service.impl;

import vn.elearning.backend_elearing.audit.service.AuditLogService;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.community.dto.response.CommentResponse;
import vn.elearning.backend_elearing.community.entity.Comment;
import vn.elearning.backend_elearing.community.repository.CommentRepository;
import vn.elearning.backend_elearing.community.repository.PostRepository;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommentServiceImplTest {
    private CommentRepository commentRepository;
    private CommentServiceImpl service;

    private final User author = User.builder().id(42L).fullName("Student").avatarUrl("a.png").build();
    private final User other = User.builder().id(99L).fullName("Other").role(UserRole.TEACHER).build();

    @BeforeEach
    void setUp() {
        commentRepository = mock(CommentRepository.class);
        service = new CommentServiceImpl(commentRepository, mock(UserRepository.class),
                mock(PostRepository.class), mock(LessonRepository.class), mock(NotificationPublisher.class),
                mock(AuditLogService.class));
    }

    @Test
    void returnsRootCommentsWithNestedRepliesInTimeOrder() {
        Comment root = comment(1L, author, null, "2026-12-01T00:00:00Z");
        Comment secondRoot = comment(2L, other, null, "2026-12-01T00:05:00Z");
        Comment reply = comment(3L, other, root, "2026-12-01T00:02:00Z");
        Comment replyToReply = comment(4L, author, reply, "2026-12-01T00:03:00Z");
        when(commentRepository.findAllByPost_Id(11L)).thenReturn(List.of(secondRoot, replyToReply, reply, root));

        List<CommentResponse> comments = service.getCommentsByPostId(11L);

        assertEquals(List.of(1L, 2L), comments.stream().map(CommentResponse::id).toList());
        CommentResponse first = comments.get(0);
        assertEquals(42L, first.userId());
        assertEquals("a.png", first.userAvatar());
        assertEquals("STUDENT", first.userRole());
        assertEquals("TEACHER", first.replies().get(0).userRole());
        assertNull(first.parentId());
        assertEquals(3L, first.replies().get(0).id());
        assertEquals(1L, first.replies().get(0).parentId());
        assertEquals(4L, first.replies().get(0).replies().get(0).id());
        assertTrue(comments.get(1).replies().isEmpty());
    }

    @Test
    void authorDeletesOwnComment() {
        Comment comment = comment(5L, author, null, "2026-12-01T00:00:00Z");
        when(commentRepository.findById(5L)).thenReturn(Optional.of(comment));

        service.deleteComment(42L, 5L);

        verify(commentRepository).delete(comment);
    }

    @Test
    void rejectsDeleteByNonAuthor() {
        when(commentRepository.findById(5L)).thenReturn(Optional.of(comment(5L, author, null, "2026-12-01T00:00:00Z")));

        AppException exception = assertThrows(AppException.class, () -> service.deleteComment(99L, 5L));

        assertEquals(ErrorCode.FORBIDDEN, exception.getErrorCode());
        verify(commentRepository, never()).delete(any());
    }

    @Test
    void missingCommentIsNotFound() {
        when(commentRepository.findById(5L)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class, () -> service.deleteComment(42L, 5L));

        assertEquals(ErrorCode.COMMENT_NOT_FOUND, exception.getErrorCode());
    }

    private Comment comment(Long id, User user, Comment parent, String createdAt) {
        Comment comment = Comment.builder().id(id).user(user).parent(parent).content("c" + id).build();
        comment.setCreatedAt(Instant.parse(createdAt));
        return comment;
    }
}
