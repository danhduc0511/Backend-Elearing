package vn.elearning.backend_elearing.community.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PostServiceImplTest {
    private UserRepository userRepository;
    private PostRepository postRepository;
    private HashtagRepository hashtagRepository;
    private CourseRepository courseRepository;
    private EnrollmentRepository enrollmentRepository;
    private UpvoteRepository upvoteRepository;
    private CommentRepository commentRepository;
    private SavedPostRepository savedPostRepository;
    private PostServiceImpl service;

    private final User author = User.builder().id(42L).fullName("Student").avatarUrl("a.png").build();
    private final User teacher = User.builder().id(7L).fullName("Teacher").build();
    private final Course course = Course.builder().id(3L).teacher(teacher).build();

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
        service = new PostServiceImpl(userRepository, postRepository, hashtagRepository, courseRepository,
                enrollmentRepository, upvoteRepository, commentRepository, savedPostRepository);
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
    }

    @Test
    void courseTeacherCanPostWithoutEnrollment() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(teacher));
        when(courseRepository.findAllById(Set.of(3L))).thenReturn(List.of(course));

        service.createPost(createRequest(), 7L);

        verify(enrollmentRepository, never()).existsByUserIdAndCourseId(any(), any());
        verify(postRepository).save(any(Post.class));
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

        verify(postRepository).delete(post);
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
