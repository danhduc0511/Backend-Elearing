package vn.elearning.backend_elearing.community.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.community.dto.response.VoteResponse;
import vn.elearning.backend_elearing.community.entity.Comment;
import vn.elearning.backend_elearing.community.entity.Post;
import vn.elearning.backend_elearing.community.entity.Upvote;
import vn.elearning.backend_elearing.community.repository.CommentRepository;
import vn.elearning.backend_elearing.community.repository.PostRepository;
import vn.elearning.backend_elearing.community.repository.UpvoteRepository;
import vn.elearning.backend_elearing.community.service.UpvoteService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class UpvoteServiceImpl implements UpvoteService {
    private final UpvoteRepository upvoteRepository;
    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;

    //Upvote : Post or Comment
    @Transactional
    public VoteResponse upvotePost(Long userId, Long postId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));
        upvoteRepository.save(Upvote.builder()
                .user(user)
                .post(post).build());
        return VoteResponse.builder()
                .userId(userId)
                .postId(postId)
                .build();
    }
    @Transactional
    public VoteResponse upvoteComment(Long userId, Long commentId){
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new AppException(ErrorCode.COMMENT_NOT_FOUND));
        upvoteRepository.save(Upvote.builder()
                .user(user)
                .comment(comment).build());
        return VoteResponse.builder()
                .userId(userId)
                .commentId(commentId)
                .build();
    }

    //Downvote : Post or Comment
    @Transactional
    public void downvotePost(Long userId, Long postId){
            upvoteRepository.deleteByUserIdAndPostId(userId, postId);
    }
}
