package vn.elearning.backend_elearing.community.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import static org.mockito.ArgumentMatchers.anyBoolean;
import vn.elearning.backend_elearing.community.dto.request.CreatePostRequest;
import vn.elearning.backend_elearing.community.dto.request.UpdatePostRequest;
import vn.elearning.backend_elearing.community.dto.response.PostResponse;
import vn.elearning.backend_elearing.community.entity.Post;
import vn.elearning.backend_elearing.community.repository.CommentRepository;
import vn.elearning.backend_elearing.community.repository.HashtagRepository;
import vn.elearning.backend_elearing.community.repository.PostRepository;
import vn.elearning.backend_elearing.community.repository.SavedPostRepository;
import vn.elearning.backend_elearing.community.repository.UpvoteRepository;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.notification.enums.NotificationType;
import vn.elearning.backend_elearing.notification.event.NotificationPublisher;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PostServiceImplTest {
    private final AuditLogService auditLogService = mock(AuditLogService.class);
    private UserRepository userRepository;
    private PostRepository postRepository;
    private HashtagRepository hashtagRepository;
    private CourseRepository courseRepository;
    private EnrollmentRepository enrollmentRepository;
    private UpvoteRepository upvoteRepository;
    private CommentRepository commentRepository;
    private SavedPostRepository savedPostRepository;
    private NotificationPublisher publisher;
    private PostServiceImpl service;

    private final User author = User.builder().id(42L).fullName("Student").email("student@x.vn").avatarUrl("a.png").build();
    private final User teacher = User.builder().id(7L).fullName("Teacher").build();
    private final Course course = Course.builder().id(3L).title("SQL").teacher(teacher).build();

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        postRepository = mock(PostRepository.class);
        hashtagRepository = mock(HashtagRepository.class);
        courseRepository = mock(CourseRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        upvoteRepository = mock(UpvoteRepository.class);
        commentRepository = mock(CommentRepository.class);
        savedPostRepository = mock(SavedPostRepository.class);
        publisher = mock(NotificationPublisher.class);
        service = new PostServiceImpl(userRepository, postRepository, hashtagRepository, courseRepository,
                enrollmentRepository, upvoteRepository, commentRepository, savedPostRepository, publisher, auditLogService);
    }

    @Test
    void listsCoursePostsWithCountsAndViewerState() {
        Post post = post(11L, author);
        post.setCreatedAt(Instant.parse("2026-12-01T00:00:00Z"));
        when(postRepository.findPostIdByCourseId(3L)).thenReturn(List.of(11L));
        when(postRepository.findAllWithAssociationsByIdIn(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(post)));
        when(upvoteRepository.countByPostIds(List.of(11L))).thenReturn(List.<Object[]>of(new Object[]{11L, 5L}));
        when(commentRepository.countByPostIds(List.of(11L))).thenReturn(List.<Object[]>of(new Object[]{11L, 2L}));
        when(upvoteRepository.findPostIdsUpvotedBy(99L, List.of(11L))).thenReturn(List.of(11L));
        when(savedPostRepository.findPostIdsSavedBy(99L, List.of(11L))).thenReturn(List.of());

        PageResponse<PostResponse> page = service.getPostsByCourseId(3L, 99L, 1, 10, "createdAt", "desc");

        PostResponse response = page.content().get(0);
        assertEquals("a.png", response.userAvatar());
        assertEquals("STUDENT", response.userRole());
        assertEquals(Instant.parse("2026-12-01T00:00:00Z"), response.createdAt());
        assertEquals(5L, response.upvoteCount());
        assertEquals(2L, response.commentCount());
        assertTrue(response.isUpvoted());
        assertFalse(response.isSaved());
    }

    @Test
    void savedPostsKeepSaveOrderAndPaging() {
        when(savedPostRepository.findSavedPostIds(99L, PageRequest.of(1, 2)))
                .thenReturn(new PageImpl<>(List.of(5L, 11L), PageRequest.of(1, 2), 5));
        when(postRepository.findAllWithAssociationsByIdIn(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(post(11L, author), post(5L, author))));
        when(savedPostRepository.findPostIdsSavedBy(99L, List.of(5L, 11L))).thenReturn(List.of(5L, 11L));

        PageResponse<PostResponse> page = service.getSavedPosts(99L, 2, 2);

        assertEquals(List.of(5L, 11L), page.content().stream().map(PostResponse::id).toList());
        assertTrue(page.content().stream().allMatch(PostResponse::isSaved));
        assertEquals(2, page.page());
        assertEquals(5, page.totalElements());
        assertEquals(3, page.totalPages());
    }

    @Test
    void noSavedPostsReturnsEmptyPageWithoutLoadingPosts() {
        when(savedPostRepository.findSavedPostIds(99L, PageRequest.of(0, 10))).thenReturn(Page.empty());

        assertTrue(service.getSavedPosts(99L, 1, 10).content().isEmpty());

        verify(postRepository, never()).findAllWithAssociationsByIdIn(any(), any());
    }

    @Test
    void guestSeesCountsButNoViewerState() {
        when(postRepository.findPostIdByCourseId(3L)).thenReturn(List.of(11L));
        when(postRepository.findAllWithAssociationsByIdIn(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(post(11L, author))));
        when(upvoteRepository.countByPostIds(List.of(11L))).thenReturn(List.of());
        when(commentRepository.countByPostIds(List.of(11L))).thenReturn(List.of());

        PostResponse response = service.getPostsByCourseId(3L, null, 1, 10, "createdAt", "desc").content().get(0);

        assertEquals(0L, response.upvoteCount());
        assertFalse(response.isUpvoted());
        assertFalse(response.isSaved());
        verify(upvoteRepository, never()).findPostIdsUpvotedBy(any(), any());
        verify(savedPostRepository, never()).findPostIdsSavedBy(any(), any());
    }

    @Test
    void enrolledStudentCanPostToCourse() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(author));
        when(courseRepository.findAllById(Set.of(3L))).thenReturn(List.of(course));
        when(enrollmentRepository.existsByUserIdAndCourseId(42L, 3L)).thenReturn(true);

        PostResponse response = service.createPost(createRequest(), 42L);

        assertEquals("Java", response.title());
        assertEquals(List.of(3L), response.courseId());
        verify(postRepository).save(any(Post.class));
        verify(publisher).publish(eq(NotificationType.COMMUNITY_POST), eq(7L),
                argThat(p -> "Student".equals(p.get("actorName")) && "Java".equals(p.get("snippet"))));
    }

    @Test
    void courseTeacherCanPostWithoutEnrollment() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(teacher));
        when(courseRepository.findAllById(Set.of(3L))).thenReturn(List.of(course));

        service.createPost(createRequest(), 7L);

        verify(enrollmentRepository, never()).existsByUserIdAndCourseId(any(), any());
        verify(postRepository).save(any(Post.class));
        verifyNoInteractions(publisher);
    }

    @Test
    void rejectsPostToCourseNotEnrolled() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(author));
        when(courseRepository.findAllById(Set.of(3L))).thenReturn(List.of(course));
        when(enrollmentRepository.existsByUserIdAndCourseId(42L, 3L)).thenReturn(false);

        AppException exception = assertThrows(AppException.class, () -> service.createPost(createRequest(), 42L));

        assertEquals(ErrorCode.FORBIDDEN, exception.getErrorCode());
        verify(postRepository, never()).save(any());
    }

    @Test
    void rejectsPostToMissingCourse() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(author));
        when(courseRepository.findAllById(Set.of(3L))).thenReturn(List.of());

        AppException exception = assertThrows(AppException.class, () -> service.createPost(createRequest(), 42L));

        assertEquals(ErrorCode.COURSE_NOT_FOUND, exception.getErrorCode());
    }

    @Test
    void rejectsUpdateAndDeleteByNonAuthor() {
        when(postRepository.findById(11L)).thenReturn(Optional.of(post(11L, author)));
        UpdatePostRequest request = new UpdatePostRequest("New", null, null, null, null, null);

        assertEquals(ErrorCode.FORBIDDEN,
                assertThrows(AppException.class, () -> service.updatePost(99L, 11L, request)).getErrorCode());
        assertEquals(ErrorCode.FORBIDDEN,
                assertThrows(AppException.class, () -> service.deletePost(99L, 11L)).getErrorCode());
        verify(postRepository, never()).save(any());
        verify(postRepository, never()).delete(any());
    }

    @Test
    void authorUpdatesTitleAndKeepsOmittedAssociations() {
        Post post = post(11L, author);
        when(postRepository.findById(11L)).thenReturn(Optional.of(post));

        PostResponse response = service.updatePost(42L, 11L,
                new UpdatePostRequest("New", null, null, null, null, null));

        assertEquals("New", response.title());
        verify(hashtagRepository, never()).findAllById(any());
        verify(courseRepository, never()).findAllById(any());
    }

    @Test
    void authorDeletesOwnPost() {
        Post post = post(11L, author);
        when(postRepository.findById(11L)).thenReturn(Optional.of(post));

        service.deletePost(42L, 11L);
        verifyNoInteractions(auditLogService);

        verify(postRepository).delete(post);
    }

    @Test
    void teacherOfTwoCoursesIsNotifiedOnce() {
        Course second = Course.builder().id(4L).teacher(teacher).build();
        when(userRepository.findById(42L)).thenReturn(Optional.of(author));
        when(courseRepository.findAllById(Set.of(3L, 4L))).thenReturn(List.of(course, second));
        when(enrollmentRepository.existsByUserIdAndCourseId(any(), any())).thenReturn(true);

        service.createPost(new CreatePostRequest(null, "Nội dung", null, null, null, List.of(3L, 4L)), 42L);

        verify(publisher).publish(eq(NotificationType.COMMUNITY_POST), eq(7L),
                argThat(p -> "Nội dung".equals(p.get("snippet"))));
    }

    @Test
    void onlyCourseTeacherPins() {
        Post post = post(11L, author);
        post.addCourse(course);
        when(postRepository.findById(11L)).thenReturn(Optional.of(post));

        PostResponse pinned = service.pinPost(7L, 11L, true);
        assertTrue(pinned.isPinned());
        assertTrue(pinned.canModerate());
        assertFalse(service.pinPost(7L, 11L, false).isPinned());
        assertEquals(ErrorCode.FORBIDDEN,
                assertThrows(AppException.class, () -> service.pinPost(42L, 11L, true)).getErrorCode());
        assertFalse(service.getPost(11L, 42L).canModerate());
        assertFalse(service.getPost(11L, null).canModerate());
    }

    @Test
    void studentPinFlagIsIgnoredButTeacherPinIsKept() {
        CreatePostRequest pinned = new CreatePostRequest("Java", "x", null, true, null, List.of(3L));
        when(userRepository.findById(42L)).thenReturn(Optional.of(author));
        when(userRepository.findById(7L)).thenReturn(Optional.of(teacher));
        when(courseRepository.findAllById(Set.of(3L))).thenReturn(List.of(course));
        when(enrollmentRepository.existsByUserIdAndCourseId(42L, 3L)).thenReturn(true);
        assertFalse(service.createPost(pinned, 42L).isPinned());
        assertTrue(service.createPost(pinned, 7L).isPinned());

        Post post = post(11L, author);
        post.addCourse(course);
        when(postRepository.findById(11L)).thenReturn(Optional.of(post));
        assertFalse(service.updatePost(42L, 11L,
                new UpdatePostRequest(null, null, null, true, null, null)).isPinned());
    }

    @Test
    void teacherDeletesStudentPost() {
        Post post = post(11L, author);
        post.addCourse(course);
        when(postRepository.findById(11L)).thenReturn(Optional.of(post));

        post.setTitle("Bán khóa lậu");

        service.deletePost(7L, 11L);

        verify(postRepository).delete(post);
        verify(auditLogService).record(AuditAction.POST_DELETED_BY_TEACHER, AuditTargetType.POST, 11L,
                "Bán khóa lậu (tác giả: student@x.vn) | Khóa: SQL");
    }

    @Test
    void teacherOnlyRemovesSharedPostFromOwnCourse() {
        Course other = Course.builder().id(4L).teacher(User.builder().id(8L).build()).build();
        Post post = post(11L, author);
        post.addCourse(course);
        post.addCourse(other);
        when(postRepository.findById(11L)).thenReturn(Optional.of(post));

        service.deletePost(7L, 11L);

        verify(postRepository, never()).delete(any());
        assertEquals(1, post.getCourses().size());
        assertEquals(4L, post.getCourses().iterator().next().getCourse().getId());
    }

    @Test
    void teachingPostsEscapeKeyword() {
        when(postRepository.findTeachingPostIds(any(), any(), anyBoolean(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.getTeachingPosts(7L, 3L, false, " 50%_Off! ", 1, 20);
        service.getTeachingPosts(7L, null, true, " ", 1, 20);

        verify(postRepository).findTeachingPostIds(eq(7L), eq(3L), eq(false), eq("%50!%!_off!!%"), any());
        verify(postRepository).findTeachingPostIds(eq(7L), eq(null), eq(true), eq("%"), any());
    }

    @Test
    void missingPostIsNotFound() {
        when(postRepository.findById(11L)).thenReturn(Optional.empty());

        assertEquals(ErrorCode.POST_NOT_FOUND,
                assertThrows(AppException.class, () -> service.deletePost(42L, 11L)).getErrorCode());
    }

    private CreatePostRequest createRequest() {
        return new CreatePostRequest("Java", "Post content", null, null, List.of(), List.of(3L));
    }

    private Post post(Long id, User user) {
        return Post.builder().id(id).user(user).title("Java").content("Post content").build();
    }
}
