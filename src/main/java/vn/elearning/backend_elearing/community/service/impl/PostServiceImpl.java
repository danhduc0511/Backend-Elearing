package vn.elearning.backend_elearing.community.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.community.dto.request.CreatePostRequest;
import vn.elearning.backend_elearing.community.dto.request.UpdatePostRequest;
import vn.elearning.backend_elearing.community.dto.response.HashtagResponse;
import vn.elearning.backend_elearing.community.dto.response.PostResponse;
import vn.elearning.backend_elearing.community.entity.Hashtag;
import vn.elearning.backend_elearing.community.entity.Post;
import vn.elearning.backend_elearing.community.repository.HashtagRepository;
import vn.elearning.backend_elearing.community.repository.PostRepository;
import vn.elearning.backend_elearing.community.service.PostService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {
    private static final Set<String> SORT_FIELDS =
            Set.of("id", "createdAt", "updatedAt", "isPinned");

    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final HashtagRepository hashtagRepository;
    private final CourseRepository courseRepository;

    @Override
    @Transactional
    public PostResponse createPost(CreatePostRequest request, Long userId) {
        //1. Lấy User đăng Post
        User user = userRepository.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));
        //2. Lấy ra danh sách course đăng Post
        List<Course> courses = courseRepository.findAllById(request.courses());
        //3. Lấy ra Hashtag của Post
        List<Hashtag> hashtags = hashtagRepository.findAllById(request.hashtags());
        //4.Tạo Post
        Post post = Post.builder()
                .user(user)
                .content(request.content())
                .linkUrl(request.linkUrl())
                .isPinned(request.isPinned())
                .build();
        courses.forEach(post::addCourse);
        hashtags.forEach(post::addHashtag);
        //Lưu vào database
        postRepository.save(post);
        return  toPostResponse(post);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PostResponse> getPostsByCourseId(
            Long courseId, int page, int size, String sortBy, String direction) {
        if (size <= 0 || sortBy == null || !SORT_FIELDS.contains(sortBy)
                || (!"asc".equalsIgnoreCase(direction) && !"desc".equalsIgnoreCase(direction))) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        Sort sort = direction.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        int pageNumber = Math.max(page - 1, 0);
        Pageable pageable = PageRequest.of(pageNumber, size, sort);
        //1
        List<Long> postIds = postRepository.findPostIdByCourseId(courseId);
        //2
        Page<PostResponse> posts = postRepository
                .findAllWithAssociationsByIdIn(postIds,pageable)
                .map(this::toPostResponse);
        return PageResponse.<PostResponse>builder()
                .content(posts.getContent())
                .page(posts.getNumber() + 1)
                .size(posts.getSize())
                .totalElements(posts.getTotalElements())
                .totalPages(posts.getTotalPages())
                .build();
    }
    //API update Post
    @Transactional
    public PostResponse updatePost(Long postId, UpdatePostRequest request) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND) );
        //Cap nhat cac field co ban
        if(request.title()!=null) post.setTitle(request.title());
        if(request.content()!=null) post.setContent(request.content());
        if(request.linkUrl()!=null) post.setLinkUrl(request.linkUrl());
        if(request.pinned()!=null) post.setIsPinned(request.pinned());
        //Cap nhat Hashtag
        List<Hashtag> newHashtags = hashtagRepository.findAllById(request.hashtags());
        post.getPostHashtags().clear();
        newHashtags.stream().forEach(post::addHashtag);
        //Cap nhat Category
        List<Course> newCourses = courseRepository.findAllById(request.courses());
        post.getCourses().clear();
        newCourses.stream().forEach(post::addCourse);
        //Luu vao database
        postRepository.save(post);
        return toPostResponse(post);
    }
    @Transactional
    public void deletePost(Long postId) {
        postRepository.deleteById(postId);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PostResponse> getMyPosts(Long userId, int page, int size, String sortBy, String direction) {
        return getPostsByUserId(userId, page, size, sortBy, direction);
    }

    @Transactional(readOnly = true)
    public PageResponse<PostResponse> getPostsByUserId(Long userId, int page, int size, String sortBy, String direction) {
        //Pageable
        if (sortBy == null || !SORT_FIELDS.contains(sortBy)
                || (!"asc".equalsIgnoreCase(direction) && !"desc".equalsIgnoreCase(direction))) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        Sort sort = direction.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        int pageNumber = Math.max(page - 1, 0);
        Pageable pageable = PageRequest.of(pageNumber, size, sort);

        //1
        List<Long> postIds = postRepository.findPostIdByUserId(userId);
        Page<PostResponse> posts = postRepository.findAllWithAssociationsByIdIn(postIds, pageable)
                .map(this::toPostResponse);

        return  PageResponse.<PostResponse>builder()
                .page(page)
                .size(size)
                .content(posts.getContent())
                .totalElements(posts.getTotalElements())
                .totalPages(posts.getTotalPages())
                .build();
    }

    private PostResponse toPostResponse(Post post) {
        //Lay so id tu port
        return PostResponse.builder()
                .id(post.getId())
                .userId(post.getUser().getId())
                .fullName(post.getUser().getFullName())
                .title(post.getTitle())
                .content(post.getContent())
                .linkUrl(post.getLinkUrl())
                .isPinned(post.getIsPinned())
                .hashtags(post.getPostHashtags().stream()
                        .map(postHashtag -> HashtagResponse.builder()
                                .id(postHashtag.getHashtag().getId())
                                .name(postHashtag.getHashtag().getName())
                                .build())
                        .toList())
                .courseId(post.getCourses().stream()
                        .map(postCourse -> postCourse.getCourse().getId())
                        .toList())
                .build();
    }


}
