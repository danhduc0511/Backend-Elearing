package vn.elearning.backend_elearing.community.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final LessonRepository lessonRepository;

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
        return toCommentResponse(savedComment);
    }
    //Lay comment theo : postId, lessonId, commentId
    @Transactional(readOnly = true)
    public List<CommentResponse> getCommentsByParentId(Long id) {
        List<Comment> comments = commentRepository.findAllByParent_Id(id);
        return  comments.stream().map(this::toCommentResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getCommentsByPostId(Long id){
        List<Comment> comments = commentRepository.findAllByPost_Id(id);
        return  comments.stream().map(this::toCommentResponse)
                .collect(Collectors.toList());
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
    public void deleteComment(Long commentId){
        Comment comment = commentRepository.findById(commentId).orElseThrow();
        commentRepository.delete(comment);
    }

    private CommentResponse toCommentResponse(Comment comment) {
        return CommentResponse.builder()
                .id(comment.getId())
                .fullName(comment.getUser().getFullName())
                .content(comment.getContent())
                .createdAt(comment.getCreatedAt())
                .build();
    }

}
