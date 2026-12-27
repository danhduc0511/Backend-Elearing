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

    /** Bài trong các khóa giảng viên dạy; courseId null = mọi khóa. */
    PageResponse<PostResponse> getTeachingPosts(
            Long teacherId, Long courseId, boolean needsAnswer, String keyword, int page, int size);

    PostResponse getPost(Long postId, Long viewerId);

    /** Ghim hoặc bỏ ghim; chỉ giảng viên của khóa. */
    PostResponse pinPost(Long teacherId, Long postId, boolean pinned);

    PostResponse updatePost(Long userId, Long postId, UpdatePostRequest request);

    /** Tác giả xóa hẳn bài; giảng viên gỡ bài khỏi khóa mình, không còn khóa nào thì xóa hẳn. */
    void deletePost(Long userId, Long postId);

    PageResponse<PostResponse> getMyPosts(Long userId, int page, int size, String sortBy, String direction);

    /** Bài người dùng đã lưu, lưu gần nhất trước. */
    PageResponse<PostResponse> getSavedPosts(Long userId, int page, int size);

    PageResponse<PostResponse> getPostsByUserId(
            Long userId, Long viewerId, int page, int size, String sortBy, String direction);
}
