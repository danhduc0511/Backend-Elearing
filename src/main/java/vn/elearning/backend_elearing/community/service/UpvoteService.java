package vn.elearning.backend_elearing.community.service;

import vn.elearning.backend_elearing.community.dto.response.VoteResponse;

public interface UpvoteService {
    VoteResponse upvotePost(Long userId, Long postId);

    VoteResponse upvoteComment(Long userId, Long commentId);

    void downvotePost(Long userId, Long postId);
}
