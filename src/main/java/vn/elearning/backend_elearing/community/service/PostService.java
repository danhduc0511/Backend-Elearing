package vn.elearning.backend_elearing.community.service;

import vn.elearning.backend_elearing.community.dto.request.CreatePostRequest;
import vn.elearning.backend_elearing.community.dto.request.UpdatePostRequest;
import vn.elearning.backend_elearing.community.dto.response.PostResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;

public interface PostService {
    PostResponse createPost(CreatePostRequest request, Long userId);

    // viewerId: người đang xem (null nếu là khách) để tính isUpvoted/isSaved
    PageResponse<PostResponse> getPostsByCourseId(
            Long courseId, Long viewerId, int page, int size, String sortBy, String direction);

    PostResponse updatePost(Long userId, Long postId, UpdatePostRequest request);

    void deletePost(Long userId, Long postId);

    PageResponse<PostResponse> getMyPosts(Long userId, int page, int size, String sortBy, String direction);

    PageResponse<PostResponse> getPostsByUserId(
            Long userId, Long viewerId, int page, int size, String sortBy, String direction);
}
