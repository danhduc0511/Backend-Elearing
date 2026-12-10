package vn.elearning.backend_elearing.community.service;

import vn.elearning.backend_elearing.community.dto.request.CreateCommentRequest;
import vn.elearning.backend_elearing.community.dto.request.UpdateCommentRequest;
import vn.elearning.backend_elearing.community.dto.response.CommentResponse;

import java.util.List;

public interface CommentService {
    CommentResponse createComment(CreateCommentRequest request, Long userId);

    List<CommentResponse> getCommentsByParentId(Long id);

    List<CommentResponse> getCommentsByPostId(Long id);

    List<CommentResponse> getCommentsByLessonId(Long id);

    CommentResponse updateComment(Long userId, Long commentId, UpdateCommentRequest request);

    void deleteComment(Long userId, Long commentId);
}
