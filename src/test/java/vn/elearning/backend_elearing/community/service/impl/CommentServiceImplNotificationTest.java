package vn.elearning.backend_elearing.community.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import vn.elearning.backend_elearing.community.dto.request.CreateCommentRequest;
import vn.elearning.backend_elearing.community.entity.Comment;
import vn.elearning.backend_elearing.community.entity.Post;
import vn.elearning.backend_elearing.community.enums.TargetType;
import vn.elearning.backend_elearing.community.repository.CommentRepository;
import vn.elearning.backend_elearing.community.repository.PostRepository;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Thông báo COMMENT_REPLY khi tạo bình luận. */
class CommentServiceImplNotificationTest {

    private CommentRepository commentRepository;
    private UserRepository userRepository;
    private PostRepository postRepository;
    private LessonRepository lessonRepository;
    private NotificationPublisher publisher;
    private CommentServiceImpl service;

    private final User actor = User.builder().id(1L).fullName("Nguoi Binh Luan").build();
    private final User postOwner = User.builder().id(2L).fullName("Chu Bai").build();
    private final User parentOwner = User.builder().id(3L).fullName("Chu Binh Luan").build();
    private final AuditLogService auditLogService = mock(AuditLogService.class);
    private Post post;

    @BeforeEach
    void setUp() {
        commentRepository = mock(CommentRepository.class);
        userRepository = mock(UserRepository.class);
        postRepository = mock(PostRepository.class);
        lessonRepository = mock(LessonRepository.class);
        publisher = mock(NotificationPublisher.class);
        service = new CommentServiceImpl(commentRepository, userRepository, postRepository, lessonRepository, publisher, auditLogService);

        post = new Post();
        post.setId(50L);
        post.setUser(postOwner);
        when(userRepository.findById(1L)).thenReturn(Optional.of(actor));
        when(postRepository.findById(50L)).thenReturn(Optional.of(post));
        when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            c.setId(900L);
            return c;
        });
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> capturedParams(Long recipientId) {
        ArgumentCaptor<Map<String, String>> params = ArgumentCaptor.forClass(Map.class);
        verify(publisher).publish(eq(NotificationType.COMMENT_REPLY), eq(recipientId), params.capture());
        return params.getValue();
    }

    @Test
    void rootCommentOnPost_notifiesPostOwner() {
        service.createComment(new CreateCommentRequest(50L, TargetType.POST, null, "  Hay   quá\n bạn ơi "), 1L);

        Map<String, String> params = capturedParams(2L);
        assertThat(params).containsEntry("actorName", "Nguoi Binh Luan")
                .containsEntry("postId", "50")
                .containsEntry("commentId", "900")
                .containsEntry("snippet", "Hay quá bạn ơi")
                .doesNotContainKey("lessonId");
    }

    @Test
    void courseTeacherDeletesStudentCommentButOtherTeacherCannot() {
        post.addCourse(vn.elearning.backend_elearing.course.entity.Course.builder()
                .id(3L).teacher(User.builder().id(7L).build()).build());
        Comment comment = Comment.builder().id(70L).user(parentOwner).post(post).content("x").build();
        when(commentRepository.findById(70L)).thenReturn(Optional.of(comment));

        org.junit.jupiter.api.Assertions.assertThrows(
                vn.elearning.backend_elearing.comon.exception.AppException.class, () -> service.deleteComment(8L, 70L));
        verify(commentRepository, never()).delete(any());
        service.deleteComment(7L, 70L);
        verify(commentRepository).delete(comment);
        verify(auditLogService).record(eq(AuditAction.COMMENT_DELETED_BY_TEACHER), eq(AuditTargetType.COMMENT), eq(70L), any());
    }

    @Test
    void replyOnPost_notifiesParentOwnerNotPostOwner() {
        Comment parent = Comment.builder().id(70L).user(parentOwner).post(post).content("x").build();
        when(commentRepository.findById(70L)).thenReturn(Optional.of(parent));

        service.createComment(new CreateCommentRequest(50L, TargetType.POST, 70L, "Đồng ý"), 1L);

        capturedParams(3L);
        verify(publisher, never()).publish(any(), eq(2L), any());
    }

    @Test
    void replyInLesson_notifiesParentOwnerWithLessonId() {
        Lesson lesson = new Lesson();
        lesson.setId(8L);
        vn.elearning.backend_elearing.course.entity.Course course = new vn.elearning.backend_elearing.course.entity.Course();
        course.setId(3L);
        vn.elearning.backend_elearing.course.entity.Chapter chapter = new vn.elearning.backend_elearing.course.entity.Chapter();
        chapter.setCourse(course);
        lesson.setChapter(chapter);
        when(lessonRepository.findById(8L)).thenReturn(Optional.of(lesson));
        Comment parent = Comment.builder().id(71L).user(parentOwner).lesson(lesson).content("hỏi").build();
        when(commentRepository.findById(71L)).thenReturn(Optional.of(parent));

        service.createComment(new CreateCommentRequest(8L, TargetType.LESSON, 71L, "Trả lời"), 1L);

        assertThat(capturedParams(3L)).containsEntry("lessonId", "8").containsEntry("courseId", "3")
                .doesNotContainKey("postId");
    }

    @Test
    void rootCommentInLesson_doesNotNotify() {
        Lesson lesson = new Lesson();
        lesson.setId(8L);
        when(lessonRepository.findById(8L)).thenReturn(Optional.of(lesson));

        service.createComment(new CreateCommentRequest(8L, TargetType.LESSON, null, "Câu hỏi"), 1L);

        verifyNoInteractions(publisher);
    }

    @Test
    void commentingOnOwnPost_doesNotNotify() {
        post.setUser(actor);

        service.createComment(new CreateCommentRequest(50L, TargetType.POST, null, "Bổ sung"), 1L);

        verifyNoInteractions(publisher);
    }

    @Test
    void longContentIsCutTo100Chars() {
        service.createComment(new CreateCommentRequest(50L, TargetType.POST, null, "a".repeat(150)), 1L);

        String snippet = capturedParams(2L).get("snippet");
        assertThat(snippet).hasSize(100).endsWith("…");
    }
}
