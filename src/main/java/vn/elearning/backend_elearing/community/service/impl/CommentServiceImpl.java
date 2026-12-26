package vn.elearning.backend_elearing.community.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import vn.elearning.backend_elearing.community.dto.request.CreateCommentRequest;
import vn.elearning.backend_elearing.community.dto.request.UpdateCommentRequest;
import vn.elearning.backend_elearing.community.dto.response.CommentResponse;
import vn.elearning.backend_elearing.community.entity.Comment;
import vn.elearning.backend_elearing.community.entity.Post;
import vn.elearning.backend_elearing.community.enums.TargetType;
import vn.elearning.backend_elearing.community.repository.CommentRepository;
import vn.elearning.backend_elearing.community.repository.PostRepository;
import vn.elearning.backend_elearing.community.service.CommentService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Lesson;
import vn.elearning.backend_elearing.course.repository.LessonRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;
import vn.elearning.backend_elearing.notification.dto.NotificationParams;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final LessonRepository lessonRepository;
    private final NotificationPublisher notificationPublisher;
    private final AuditLogService auditLogService;

    @Transactional
    public CommentResponse createComment(CreateCommentRequest request,Long userId) {
        if (request.targetType() == null || request.targetId() == null) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        Comment comment = Comment.builder()
                .content(request.content())
                .user(user)
                .build();
        //Comment cho Post
        if(TargetType.POST.equals(request.targetType())) {
            Post post = postRepository.findById(request.targetId())
                    .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));
            comment.setPost(post);
        }
        //Comment cho Lesson
        if(TargetType.LESSON.equals(request.targetType())) {
            Lesson lesson = lessonRepository.findById(request.targetId())
                    .orElseThrow(() -> new AppException(ErrorCode.LESSON_NOT_FOUND));
            comment.setLesson(lesson);
        }
        //Comment phản hồi
        if(request.parentId() != null) {
            Comment parentComment = commentRepository.findById(request.parentId())
                    .orElseThrow(() -> new AppException(ErrorCode.COMMENT_NOT_FOUND));
            boolean sameTarget = switch (request.targetType()) {
                case POST -> parentComment.getPost() != null
                        && request.targetId().equals(parentComment.getPost().getId());
                case LESSON -> parentComment.getPost() == null && parentComment.getLesson() != null
                        && request.targetId().equals(parentComment.getLesson().getId());
            };
            if (!sameTarget) {
                throw new AppException(ErrorCode.INVALID_REQUEST);
            }
            comment.setParent(parentComment);
        }
        Comment savedComment = commentRepository.save(comment);
        notifyReply(savedComment, user);
        return toCommentResponse(savedComment);
    }
    // Trả lời bình luận → báo chủ bình luận cha; bình luận gốc trong bài viết → báo chủ bài viết.
    // Bình luận gốc trong bài học, hoặc người nhận là chính mình: không báo.
    private void notifyReply(Comment comment, User actor) {
        User recipient = comment.getParent() != null ? comment.getParent().getUser()
                : comment.getPost() != null ? comment.getPost().getUser() : null;
        if (recipient == null || recipient.getId() == null || recipient.getId().equals(actor.getId())) {
            return;
        }
        Map<String, String> params = new HashMap<>();
        params.put(NotificationParams.ACTOR_NAME, actor.getFullName());
        params.put(NotificationParams.COMMENT_ID, comment.getId() == null ? null : String.valueOf(comment.getId()));
        if (recipient.getRole() != null) {
            params.put(NotificationParams.RECIPIENT_ROLE, recipient.getRole().name());
        }
        if (comment.getPost() != null) {
            params.put(NotificationParams.POST_ID, String.valueOf(comment.getPost().getId()));
        }
        if (comment.getLesson() != null) {
            params.put(NotificationParams.LESSON_ID, String.valueOf(comment.getLesson().getId()));
            Long courseId = comment.getLesson().getChapter() == null || comment.getLesson().getChapter().getCourse() == null
                    ? null : comment.getLesson().getChapter().getCourse().getId();
            params.put(NotificationParams.COURSE_ID, courseId == null ? null : String.valueOf(courseId));
        }
        params.put(NotificationParams.SNIPPET, NotificationParams.snippet(comment.getContent()));
        notificationPublisher.publish(NotificationType.COMMENT_REPLY, recipient.getId(), params);
    }

    //Lay comment theo : postId, lessonId, commentId
    @Transactional(readOnly = true)
    public List<CommentResponse> getCommentsByParentId(Long id) {
        List<Comment> comments = commentRepository.findAllByParent_Id(id);
        return  comments.stream().map(this::toCommentResponse)
                .collect(Collectors.toList());
    }

    // Trả bình luận gốc (cũ trước), các trả lời lồng trong replies ở mọi cấp
    @Transactional(readOnly = true)
    public List<CommentResponse> getCommentsByPostId(Long id){
        List<Comment> comments = commentRepository.findAllByPost_Id(id).stream()
                .sorted(Comparator.comparing(Comment::getCreatedAt,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Comment::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        Map<Long, List<Comment>> childrenByParentId = new HashMap<>();
        List<Comment> roots = new ArrayList<>();
        for (Comment comment : comments) {
            if (comment.getParent() == null) {
                roots.add(comment);
            } else {
                childrenByParentId.computeIfAbsent(comment.getParent().getId(), key -> new ArrayList<>())
                        .add(comment);
            }
        }
        return roots.stream().map(root -> toCommentTree(root, childrenByParentId)).toList();
    }

    private CommentResponse toCommentTree(Comment comment, Map<Long, List<Comment>> childrenByParentId) {
        List<CommentResponse> replies = childrenByParentId.getOrDefault(comment.getId(), List.of()).stream()
                .map(child -> toCommentTree(child, childrenByParentId))
                .toList();
        return toCommentResponse(comment).toBuilder().replies(replies).build();
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getCommentsByLessonId(Long id){
        List<Comment> comments = commentRepository.findAllByLesson_Id(id);
        return  comments.stream().map(this::toCommentResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public CommentResponse updateComment(Long userId,Long commentId, UpdateCommentRequest request){
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new AppException(ErrorCode.COMMENT_NOT_FOUND));
        if(!Objects.equals(comment.getUser().getId(), userId)){
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        if(request.content() != null){
            comment.setContent(request.content());
        }
        comment = commentRepository.save(comment);
        return toCommentResponse(comment);
    }

    @Transactional
    public void deleteComment(Long userId, Long commentId){
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new AppException(ErrorCode.COMMENT_NOT_FOUND));
        // Tác giả, hoặc giảng viên của khóa có bài viết
        boolean taught = comment.getPost() != null && comment.getPost().isTaughtBy(userId);
        if (!taught && !Objects.equals(comment.getUser().getId(), userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        if (!Objects.equals(comment.getUser().getId(), userId)) {
            auditLogService.record(AuditAction.COMMENT_DELETED_BY_TEACHER, AuditTargetType.COMMENT, commentId,
                    NotificationParams.snippet(comment.getContent())
                            + " (tác giả: " + comment.getUser().getEmail() + ")");
        }
        // Trả lời bên dưới bị xóa theo (ON DELETE CASCADE ở DB)
        commentRepository.delete(comment);
    }

    private CommentResponse toCommentResponse(Comment comment) {
        return CommentResponse.builder()
                .id(comment.getId())
                .userId(comment.getUser().getId())
                .fullName(comment.getUser().getFullName())
                .userAvatar(comment.getUser().getAvatarUrl())
                .userRole(comment.getUser().getRole() == null ? null : comment.getUser().getRole().name())
                .parentId(comment.getParent() == null ? null : comment.getParent().getId())
                .content(comment.getContent())
                .createdAt(comment.getCreatedAt())
                .replies(List.of())
                .build();
    }

}
