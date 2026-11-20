package vn.elearning.backend_elearing.community.service;

import vn.elearning.backend_elearing.community.dto.request.CreatePostRequest;
import vn.elearning.backend_elearing.community.dto.request.UpdatePostRequest;
import vn.elearning.backend_elearing.community.dto.response.PostResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;

public interface PostService {
    PostResponse createPost(CreatePostRequest request, Long userId);

    PageResponse<PostResponse> getPostsByCourseId(
            Long courseId, int page, int size, String sortBy, String direction);

    PostResponse updatePost(Long postId, UpdatePostRequest request);

    void deletePost(Long postId);

    PageResponse<PostResponse> getMyPosts(Long userId, int page, int size, String sortBy, String direction);

    PageResponse<PostResponse> getPostsByUserId(Long userId, int page, int size, String sortBy, String direction);
}
