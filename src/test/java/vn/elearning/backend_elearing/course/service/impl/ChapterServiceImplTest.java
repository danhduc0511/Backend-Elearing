package vn.elearning.backend_elearing.course.service.impl;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.dto.request.UpdateChapterRequest;
import vn.elearning.backend_elearing.course.dto.response.UpdateChapterResponse;
import vn.elearning.backend_elearing.course.entity.Chapter;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.repository.ChapterRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChapterServiceImplTest {

    @Mock
    private ChapterRepository chapterRepository;
    @Mock
    private CourseRepository courseRepository;
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private ChapterServiceImpl service;

    private User teacher;
    private Chapter chapter;
    private final Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
    private final Instant updatedAt = Instant.parse("2026-01-02T00:00:00Z");

    @BeforeEach
    void setUp() {
        teacher = User.builder().id(7L).email("teacher@example.com").role(UserRole.TEACHER)
                .status(UserStatus.ACTIVE).build();
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(teacher, null, "TEACHER"));
        Course course = Course.builder().id(3L).teacher(teacher).build();
        chapter = Chapter.builder().id(11L).chapterName("Old title")
                .description("Old description").orderIndex(4).course(course).build();
        chapter.setCreatedAt(createdAt);
        chapter.setUpdatedAt(createdAt);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void updatesTitleAndPreservesOmittedFields() {
        givenOwnedChapter();

        UpdateChapterResponse response = service.updateChapter(
                new UpdateChapterRequest(11L, "  New title  ", null));

        assertAll(
                () -> assertEquals(11L, response.id()),
                () -> assertEquals("New title", response.title()),
                () -> assertEquals("Old description", response.description()),
                () -> assertEquals(createdAt, response.createdAt()),
                () -> assertEquals(updatedAt, response.updatedAt()),
                () -> assertEquals(4, chapter.getOrderIndex()),
                () -> assertEquals(3L, chapter.getCourse().getId())
        );
        verify(chapterRepository).save(chapter);
        verifyNoInteractions(courseRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "New description"})
    void updatesDescriptionIncludingAnEmptyString(String description) {
        givenOwnedChapter();

        UpdateChapterResponse response = service.updateChapter(
                new UpdateChapterRequest(11L, null, description));

        assertEquals("Old title", response.title());
        assertEquals(description, response.description());
    }

    @Test
    void keepsFieldsWhenBothAreNull() {
        givenOwnedChapter();

        UpdateChapterResponse response = service.updateChapter(
                new UpdateChapterRequest(11L, null, null));

        assertEquals("Old title", response.title());
        assertEquals("Old description", response.description());
    }

    @Test
    void rejectsMissingChapter() {
        givenCurrentTeacher();
        when(chapterRepository.findById(11L)).thenReturn(Optional.empty());

        assertError(ErrorCode.CHAPTER_NOT_FOUND);

        verify(chapterRepository, never()).save(any());
    }

    @Test
    void rejectsAnotherTeachersChapter() {
        when(userRepository.findUserByEmail("teacher@example.com")).thenReturn(Optional.of(teacher));
        when(chapterRepository.findById(11L)).thenReturn(Optional.of(chapter));
        chapter.getCourse().setTeacher(User.builder().id(8L).build());

        assertError(ErrorCode.FORBIDDEN);

        assertEquals("Old title", chapter.getChapterName());
        verify(chapterRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"STUDENT", "ADMIN"})
    void rejectsUsersWhoAreNotTeachers(UserRole role) {
        teacher.setRole(role);
        when(userRepository.findUserByEmail("teacher@example.com")).thenReturn(Optional.of(teacher));

        assertError(ErrorCode.FORBIDDEN);

        verifyNoInteractions(chapterRepository);
    }

    @Test
    void rejectsInactiveTeacher() {
        teacher.setStatus(UserStatus.INACTIVE);
        when(userRepository.findUserByEmail("teacher@example.com")).thenReturn(Optional.of(teacher));

        assertError(ErrorCode.FORBIDDEN);

        verifyNoInteractions(chapterRepository);
    }

    @Test
    void rejectsUnauthenticatedCaller() {
        SecurityContextHolder.clearContext();
        assertError(ErrorCode.UNAUTHENTICATED);

        verifyNoInteractions(userRepository, chapterRepository);
    }

    @Test
    void rejectsAnonymousCaller() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "test-key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertError(ErrorCode.UNAUTHENTICATED);

        verifyNoInteractions(userRepository, chapterRepository);
    }

    @Test
    void rejectsAuthenticationThatHasNotCompleted() {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken("teacher@example.com", null));

        assertError(ErrorCode.UNAUTHENTICATED);

        verifyNoInteractions(userRepository, chapterRepository);
    }

    @Test
    void rejectsMissingUser() {
        when(userRepository.findUserByEmail("teacher@example.com")).thenReturn(Optional.empty());

        assertError(ErrorCode.USER_NOT_FOUND);

        verifyNoInteractions(chapterRepository);
    }

    private void givenCurrentTeacher() {
        when(userRepository.findUserByEmail("teacher@example.com")).thenReturn(Optional.of(teacher));
    }

    private void givenOwnedChapter() {
        givenCurrentTeacher();
        when(chapterRepository.findById(11L)).thenReturn(Optional.of(chapter));
        when(chapterRepository.save(chapter)).thenAnswer(invocation -> {
            chapter.setUpdatedAt(updatedAt);
            return chapter;
        });
    }

    private void assertError(ErrorCode expected) {
        AppException exception = assertThrows(AppException.class,
                () -> service.updateChapter(new UpdateChapterRequest(11L, "New title", null)));
        assertEquals(expected, exception.getErrorCode());
    }
}
