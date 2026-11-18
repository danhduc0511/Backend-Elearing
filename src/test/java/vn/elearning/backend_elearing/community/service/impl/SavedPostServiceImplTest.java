package vn.elearning.backend_elearing.community.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.elearning.backend_elearing.community.dto.response.SavedPostResponse;
import vn.elearning.backend_elearing.community.entity.Post;
import vn.elearning.backend_elearing.community.entity.SavedPost;
import vn.elearning.backend_elearing.community.repository.PostRepository;
import vn.elearning.backend_elearing.community.repository.SavedPostRepository;
import vn.elearning.backend_elearing.community.service.SavedPostService;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class SavedPostServiceImplTest {
    private SavedPostRepository savedPostRepository;
    private UserRepository userRepository;
    private PostRepository postRepository;
    private SavedPostService service;

    @BeforeEach
    void setUp() {
        savedPostRepository = mock(SavedPostRepository.class);
        userRepository = mock(UserRepository.class);
        postRepository = mock(PostRepository.class);
        service = new SavedPostServiceImpl(savedPostRepository, userRepository, postRepository);
    }

    @Test
    void savesPostForRequestedUserAndReturnsSavedPostDetails() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(User.builder().id(42L).build()));
        when(postRepository.findById(11L)).thenReturn(Optional.of(Post.builder().id(11L).build()));
        when(savedPostRepository.existsByUserIdAndPostId(42L, 11L)).thenReturn(false);

        SavedPostResponse response = service.savePost(42L, 11L);

        ArgumentCaptor<SavedPost> savedPost = ArgumentCaptor.forClass(SavedPost.class);
        verify(savedPostRepository).save(savedPost.capture());
        assertEquals(42L, savedPost.getValue().getUser().getId());
        assertEquals(11L, savedPost.getValue().getPost().getId());
        assertEquals(new SavedPostResponse(42L, 11L), response);
    }

    @Test
    void savingPreviouslySavedPostDoesNotInsertAnotherRecord() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(User.builder().id(42L).build()));
        when(postRepository.findById(11L)).thenReturn(Optional.of(Post.builder().id(11L).build()));
        when(savedPostRepository.existsByUserIdAndPostId(42L, 11L)).thenReturn(true);

        SavedPostResponse response = service.savePost(42L, 11L);

        verify(savedPostRepository, never()).save(any(SavedPost.class));
        assertEquals(new SavedPostResponse(42L, 11L), response);
    }

    @Test
    void missingUserReturnsUserNotFoundWithoutLookingUpPostOrSaving() {
        when(userRepository.findById(42L)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class,
                () -> service.savePost(42L, 11L));

        assertEquals(ErrorCode.USER_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(postRepository, savedPostRepository);
    }

    @Test
    void missingPostReturnsPostNotFoundWithoutSaving() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(User.builder().id(42L).build()));
        when(postRepository.findById(11L)).thenReturn(Optional.empty());

        AppException exception = assertThrows(AppException.class,
                () -> service.savePost(42L, 11L));

        assertEquals(ErrorCode.POST_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(savedPostRepository);
    }

    @Test
    void unsavesOnlyTheRequestedUsersPost() {
        service.unsavePost(42L, 11L);

        verify(savedPostRepository).deleteByUserIdAndPostId(42L, 11L);
        verifyNoMoreInteractions(savedPostRepository);
        verifyNoInteractions(userRepository, postRepository);
    }
}
