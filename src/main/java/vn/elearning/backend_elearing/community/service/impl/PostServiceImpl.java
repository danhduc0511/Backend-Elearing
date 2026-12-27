package vn.elearning.backend_elearing.community.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import vn.elearning.backend_elearing.community.dto.request.CreatePostRequest;
import vn.elearning.backend_elearing.community.dto.request.UpdatePostRequest;
import vn.elearning.backend_elearing.community.dto.response.HashtagResponse;
import vn.elearning.backend_elearing.community.dto.response.PostResponse;
import vn.elearning.backend_elearing.community.entity.Hashtag;
import vn.elearning.backend_elearing.community.entity.Post;
import vn.elearning.backend_elearing.community.entity.PostCourse;
import vn.elearning.backend_elearing.community.repository.CommentRepository;
import vn.elearning.backend_elearing.community.repository.HashtagRepository;
import vn.elearning.backend_elearing.community.repository.PostRepository;
import vn.elearning.backend_elearing.community.repository.SavedPostRepository;
import vn.elearning.backend_elearing.community.repository.UpvoteRepository;
import vn.elearning.backend_elearing.community.service.PostService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.notification.dto.NotificationParams;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {
    private static final Set<String> SORT_FIELDS =
            Set.of("id", "createdAt", "updatedAt", "isPinned");

    private static final Sort PINNED_FIRST = Sort.by("isPinned").descending();

    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final HashtagRepository hashtagRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UpvoteRepository upvoteRepository;
    private final CommentRepository commentRepository;
    private final SavedPostRepository savedPostRepository;
    private final NotificationPublisher notificationPublisher;
    private final AuditLogService auditLogService;

    @Override
    @Transactional
    public PostResponse createPost(CreatePostRequest request, Long userId) {
        //1. Lấy User đăng Post
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        //2. Lấy khóa học; chỉ đăng được vào khóa đã đăng ký hoặc khóa mình dạy
        List<Course> courses = findCourses(request.courses());
        courses.forEach(course -> requireCanPostTo(user, course));
        //3. Lấy ra Hashtag của Post
        List<Hashtag> hashtags = findHashtags(request.hashtags());
        //4. Tạo Post
        Post post = Post.builder()
                .user(user)
                .title(request.title())
                .content(request.content())
                .linkUrl(request.linkUrl())
                // Chỉ giảng viên của khóa được ghim; người khác gửi cờ ghim thì bỏ qua
                .isPinned(Boolean.TRUE.equals(request.isPinned())
                        && courses.stream().anyMatch(course -> course.isTaughtBy(userId)))
                .build();
        courses.forEach(post::addCourse);
        hashtags.forEach(post::addHashtag);
        postRepository.save(post);
        notifyTeachers(post, courses);
        // Bài mới: chưa có vote/bình luận/lưu
        return toPostResponse(post, 0, 0, false, false, userId);
    }

    // Báo giảng viên của các khóa có bài mới; mỗi giảng viên một lần, không báo chính người đăng
    private void notifyTeachers(Post post, List<Course> courses) {
        Set<Long> notified = new HashSet<>();
        notified.add(post.getUser().getId());
        for (Course course : courses) {
            User teacher = course.getTeacher();
            if (teacher == null || !notified.add(teacher.getId())) {
                continue;
            }
            Map<String, String> params = new HashMap<>();
            params.put(NotificationParams.ACTOR_NAME, post.getUser().getFullName());
            params.put(NotificationParams.COURSE_TITLE, course.getTitle());
            params.put(NotificationParams.POST_ID, post.getId() == null ? null : String.valueOf(post.getId()));
            String text = post.getTitle() == null || post.getTitle().isBlank() ? post.getContent() : post.getTitle();
            params.put(NotificationParams.SNIPPET, NotificationParams.snippet(text));
            notificationPublisher.publish(NotificationType.COMMUNITY_POST, teacher.getId(), params);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PostResponse> getTeachingPosts(
            Long teacherId, Long courseId, boolean needsAnswer, String keyword, int page, int size) {
        Sort newest = Sort.by("createdAt", "id").descending();
        Pageable pageable = PageRequest.of(page - 1, size, needsAnswer ? newest : PINNED_FIRST.and(newest));
        Page<Long> ids = postRepository.findTeachingPostIds(
                teacherId, courseId, needsAnswer, likePattern(keyword), pageable);
        List<Post> posts = ids.isEmpty() ? List.of()
                : postRepository.findAllWithAssociationsByIdIn(ids.getContent(),
                        PageRequest.of(0, size, pageable.getSort())).getContent();
        return PageResponse.<PostResponse>builder()
                .content(toPostResponses(posts, teacherId))
                .page(page)
                .size(size)
                .totalElements(ids.getTotalElements())
                .totalPages(ids.getTotalPages())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PostResponse getPost(Long postId, Long viewerId) {
        return toPostResponses(List.of(findPost(postId)), viewerId).get(0);
    }

    @Override
    @Transactional
    public PostResponse pinPost(Long teacherId, Long postId, boolean pinned) {
        Post post = findPost(postId);
        if (!post.isTaughtBy(teacherId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        post.setIsPinned(pinned);
        postRepository.save(post);
        return toPostResponses(List.of(post), teacherId).get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PostResponse> getPostsByCourseId(
            Long courseId, Long viewerId, int page, int size, String sortBy, String direction) {
        Pageable pageable = pageable(page, size, sortBy, direction);
        if (!"isPinned".equals(sortBy)) {
            pageable = PageRequest.of(pageable.getPageNumber(), size, PINNED_FIRST.and(pageable.getSort()));
        }
        List<Long> postIds = postRepository.findPostIdByCourseId(courseId);
        return toPageResponse(postRepository.findAllWithAssociationsByIdIn(postIds, pageable), viewerId);
    }

    @Override
    @Transactional
    public PostResponse updatePost(Long userId, Long postId, UpdatePostRequest request) {
        Post post = findOwnedPost(userId, postId);
        //Cap nhat cac field co ban
        if (request.title() != null) post.setTitle(request.title());
        if (request.content() != null) post.setContent(request.content());
        if (request.linkUrl() != null) post.setLinkUrl(request.linkUrl());
        if (request.pinned() != null && post.isTaughtBy(userId)) post.setIsPinned(request.pinned());
        //Cap nhat Hashtag (chỉ khi client gửi)
        if (request.hashtags() != null) {
            List<Hashtag> newHashtags = findHashtags(request.hashtags());
            post.getPostHashtags().clear();
            newHashtags.forEach(post::addHashtag);
        }
        //Cap nhat khóa học (chỉ khi client gửi), vẫn phải là khóa được phép đăng
        if (request.courses() != null) {
            List<Course> newCourses = findCourses(request.courses());
            newCourses.forEach(course -> requireCanPostTo(post.getUser(), course));
            post.getCourses().clear();
            newCourses.forEach(post::addCourse);
        }
        postRepository.save(post);
        return toPostResponses(List.of(post), userId).get(0);
    }

    @Override
    @Transactional
    public void deletePost(Long userId, Long postId) {
        Post post = findPost(postId);
        if (!Objects.equals(post.getUser().getId(), userId)) {
            if (!post.isTaughtBy(userId)) {
                throw new AppException(ErrorCode.FORBIDDEN);
            }
            recordTeacherDelete(post, userId);
            post.getCourses().removeIf(postCourse -> postCourse.getCourse().isTaughtBy(userId));
            if (!post.getCourses().isEmpty()) {
                postRepository.save(post);
                return;
            }
        }
        postRepository.delete(post);
    }

    // Giảng viên xóa bài của người khác: ghi lại bài nào, của ai, ở khóa nào
    private void recordTeacherDelete(Post post, Long teacherId) {
        String name = post.getTitle() == null || post.getTitle().isBlank() ? post.getContent() : post.getTitle();
        String courses = post.getCourses().stream()
                .map(PostCourse::getCourse)
                .filter(course -> course.isTaughtBy(teacherId))
                .map(Course::getTitle)
                .collect(Collectors.joining(", "));
        auditLogService.record(AuditAction.POST_DELETED_BY_TEACHER, AuditTargetType.POST, post.getId(),
                NotificationParams.snippet(name) + " (tác giả: " + post.getUser().getEmail() + ") | Khóa: " + courses);
    }

    // Không có từ khóa thì khớp mọi bài; ký tự đặc biệt của LIKE được thoát bằng '!'
    private static String likePattern(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return "%";
        }
        String escaped = keyword.strip().toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + escaped + "%";
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PostResponse> getMyPosts(Long userId, int page, int size, String sortBy, String direction) {
        return getPostsByUserId(userId, userId, page, size, sortBy, direction);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PostResponse> getPostsByUserId(
            Long userId, Long viewerId, int page, int size, String sortBy, String direction) {
        Pageable pageable = pageable(page, size, sortBy, direction);
        List<Long> postIds = postRepository.findPostIdByUserId(userId);
        return toPageResponse(postRepository.findAllWithAssociationsByIdIn(postIds, pageable), viewerId);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PostResponse> getSavedPosts(Long userId, int page, int size) {
        Page<Long> ids = savedPostRepository.findSavedPostIds(userId, PageRequest.of(page - 1, size));
        // Truy vấn IN không giữ thứ tự: xếp lại theo lúc lưu
        List<Post> posts = ids.isEmpty() ? List.of()
                : postRepository.findAllWithAssociationsByIdIn(ids.getContent(), PageRequest.of(0, size))
                        .getContent().stream()
                        .sorted(Comparator.comparingInt(post -> ids.getContent().indexOf(post.getId())))
                        .toList();
        return PageResponse.<PostResponse>builder()
                .content(toPostResponses(posts, userId))
                .page(page)
                .size(size)
                .totalElements(ids.getTotalElements())
                .totalPages(ids.getTotalPages())
                .build();
    }

    private Pageable pageable(int page, int size, String sortBy, String direction) {
        if (size <= 0 || sortBy == null || !SORT_FIELDS.contains(sortBy)
                || (!"asc".equalsIgnoreCase(direction) && !"desc".equalsIgnoreCase(direction))) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        Sort sort = direction.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        return PageRequest.of(Math.max(page - 1, 0), size, sort);
    }

    private Post findPost(Long postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));
    }

    private Post findOwnedPost(Long userId, Long postId) {
        Post post = findPost(postId);
        if (!Objects.equals(post.getUser().getId(), userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        return post;
    }

    private List<Course> findCourses(List<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) {
            return List.of();
        }
        Set<Long> ids = new HashSet<>(courseIds);
        List<Course> courses = courseRepository.findAllById(ids);
        if (courses.size() != ids.size()) {
            throw new AppException(ErrorCode.COURSE_NOT_FOUND);
        }
        return courses;
    }

    private List<Hashtag> findHashtags(List<Long> hashtagIds) {
        if (hashtagIds == null || hashtagIds.isEmpty()) {
            return List.of();
        }
        return hashtagRepository.findAllById(new HashSet<>(hashtagIds));
    }

    // Giảng viên của khóa hoặc học viên đã đăng ký mới được đăng bài vào khóa
    private void requireCanPostTo(User user, Course course) {
        if (!course.isTaughtBy(user.getId()) && !enrollmentRepository.existsByUserIdAndCourseId(user.getId(), course.getId())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
    }

    private PageResponse<PostResponse> toPageResponse(Page<Post> posts, Long viewerId) {
        return PageResponse.<PostResponse>builder()
                .content(toPostResponses(posts.getContent(), viewerId))
                .page(posts.getNumber() + 1)
                .size(posts.getSize())
                .totalElements(posts.getTotalElements())
                .totalPages(posts.getTotalPages())
                .build();
    }

    // Đếm vote/bình luận và trạng thái của người xem cho cả trang bằng vài query (tránh N+1)
    private List<PostResponse> toPostResponses(List<Post> posts, Long viewerId) {
        if (posts.isEmpty()) {
            return List.of();
        }
        List<Long> postIds = posts.stream().map(Post::getId).toList();
        Map<Long, Long> upvoteCounts = toCountMap(upvoteRepository.countByPostIds(postIds));
        Map<Long, Long> commentCounts = toCountMap(commentRepository.countByPostIds(postIds));
        Set<Long> upvoted = viewerId == null ? Set.of()
                : new HashSet<>(upvoteRepository.findPostIdsUpvotedBy(viewerId, postIds));
        Set<Long> saved = viewerId == null ? Set.of()
                : new HashSet<>(savedPostRepository.findPostIdsSavedBy(viewerId, postIds));
        return posts.stream()
                .map(post -> toPostResponse(post,
                        upvoteCounts.getOrDefault(post.getId(), 0L),
                        commentCounts.getOrDefault(post.getId(), 0L),
                        upvoted.contains(post.getId()),
                        saved.contains(post.getId()), viewerId))
                .toList();
    }

    private Map<Long, Long> toCountMap(Collection<Object[]> rows) {
        Map<Long, Long> counts = new HashMap<>();
        if (rows != null) {
            rows.forEach(row -> counts.put((Long) row[0], ((Number) row[1]).longValue()));
        }
        return counts;
    }

    private PostResponse toPostResponse(Post post, long upvoteCount, long commentCount,
                                        boolean isUpvoted, boolean isSaved, Long viewerId) {
        return PostResponse.builder()
                .id(post.getId())
                .userId(post.getUser().getId())
                .fullName(post.getUser().getFullName())
                .userAvatar(post.getUser().getAvatarUrl())
                .userRole(post.getUser().getRole() == null ? null : post.getUser().getRole().name())
                .title(post.getTitle())
                .content(post.getContent())
                .linkUrl(post.getLinkUrl())
                .isPinned(post.getIsPinned())
                .createdAt(post.getCreatedAt())
                .hashtags(post.getPostHashtags().stream()
                        .map(postHashtag -> HashtagResponse.builder()
                                .id(postHashtag.getHashtag().getId())
                                .name(postHashtag.getHashtag().getName())
                                .build())
                        .toList())
                .courseId(post.getCourses().stream()
                        .map(postCourse -> postCourse.getCourse().getId())
                        .toList())
                .upvoteCount(upvoteCount)
                .commentCount(commentCount)
                .isUpvoted(isUpvoted)
                .isSaved(isSaved)
                .canModerate(post.isTaughtBy(viewerId))
                .build();
    }
}
