package vn.elearning.backend_elearing.community.service;

import vn.elearning.backend_elearing.community.dto.response.SavedPostResponse;

public interface SavedPostService {
    SavedPostResponse savePost(Long userId, Long postId);

    void unsavePost(Long userId, Long postId);
}
