package vn.elearning.backend_elearing.community.service;

import vn.elearning.backend_elearing.community.dto.request.CreatePostRequest;
import vn.elearning.backend_elearing.community.dto.request.UpdatePostRequest;
import vn.elearning.backend_elearing.community.dto.response.PostResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;

import java.util.List;

public interface PostService {
    PostResponse createPost(CreatePostRequest request, Long userId);

    PageResponse<PostResponse> getPostsByCourseId(
            Long courseId, int page, int size, String sortBy, String direction);

    PostResponse updatePost(Long postId, UpdatePostRequest request);

    void deletePost(Long postId);

    List<PostResponse> getMyPosts(Long userId);

    List<PostResponse> getPostsByUserId(Long userId);
}
