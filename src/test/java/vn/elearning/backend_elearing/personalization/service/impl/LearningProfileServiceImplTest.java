package vn.elearning.backend_elearing.personalization.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.enums.CategoryType;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.repository.CategoryRepository;
import vn.elearning.backend_elearing.personalization.dto.request.UpdateLearningProfileRequest;
import vn.elearning.backend_elearing.personalization.dto.response.LearningProfileResponse;
import vn.elearning.backend_elearing.personalization.dto.response.LearningProfileResponse.CategoryItem;
import vn.elearning.backend_elearing.personalization.entity.LearningProfile;
import vn.elearning.backend_elearing.personalization.repository.LearningProfileRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LearningProfileServiceImplTest {

    private static final Long USER_ID = 42L;

    private LearningProfileRepository profileRepository;
    private CategoryRepository categoryRepository;
    private UserRepository userRepository;
    private LearningProfileServiceImpl service;

    @BeforeEach
    void setUp() {
        profileRepository = mock(LearningProfileRepository.class);
        categoryRepository = mock(CategoryRepository.class);
        userRepository = mock(UserRepository.class);
        when(profileRepository.save(any(LearningProfile.class))).thenAnswer(inv -> inv.getArgument(0));
        service = new LearningProfileServiceImpl(profileRepository, categoryRepository, userRepository);
    }

    @Test
    void getProfile_withoutProfile_returnsDefaultsAndCreatesNothing() {
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());

        LearningProfileResponse response = service.getProfile(USER_ID);

        assertThat(response.isDefault()).isTrue();
        assertThat(response.targetLevel()).isEqualTo(CourseLevel.BEGINNER);
        assertThat(response.weeklyLessonGoal()).isEqualTo(5);
        assertThat(response.categories()).isEmpty();
        verify(profileRepository, never()).save(any());
    }

    @Test
    void getProfile_sortsCategoriesByTitle() {
        LearningProfile profile = LearningProfile.builder()
                .targetLevel(CourseLevel.ADVANCED)
                .weeklyLessonGoal(10)
                .categories(new HashSet<>(Set.of(category(2L, "sql"), category(1L, "Java"))))
                .build();
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(profile));

        LearningProfileResponse response = service.getProfile(USER_ID);

        assertThat(response.isDefault()).isFalse();
        assertThat(response.categories()).extracting(CategoryItem::title).containsExactly("Java", "sql");
    }

    @Test
    void updateProfile_createsProfileForUser() {
        User user = new User();
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(categoryRepository.findAllById(Set.of(1L))).thenReturn(List.of(category(1L, "Java")));

        LearningProfileResponse response = service.updateProfile(USER_ID,
                new UpdateLearningProfileRequest(CourseLevel.INTERMEDIATE, 4, Set.of(1L)));

        assertThat(response.targetLevel()).isEqualTo(CourseLevel.INTERMEDIATE);
        assertThat(response.weeklyLessonGoal()).isEqualTo(4);
        assertThat(response.categories()).extracting(CategoryItem::id).containsExactly(1L);
        verify(profileRepository).save(argThat(p -> p.getUser() == user));
    }

    @Test
    void updateProfile_replacesCategoriesOfExistingProfile() {
        LearningProfile profile = LearningProfile.builder()
                .categories(new HashSet<>(Set.of(category(1L, "Java"))))
                .build();
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(profile));

        LearningProfileResponse response = service.updateProfile(USER_ID,
                new UpdateLearningProfileRequest(CourseLevel.BEGINNER, 5, Set.of()));

        assertThat(response.categories()).isEmpty();
        verifyNoInteractions(categoryRepository, userRepository);
    }

    @Test
    void updateProfile_unknownCategory_throws8000() {
        when(categoryRepository.findAllById(Set.of(1L, 99L))).thenReturn(List.of(category(1L, "Java")));

        assertThatThrownBy(() -> service.updateProfile(USER_ID,
                new UpdateLearningProfileRequest(CourseLevel.BEGINNER, 5, Set.of(1L, 99L))))
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.PROFILE_CATEGORY_INVALID);
        verify(profileRepository, never()).save(any());
    }

    @Test
    void updateProfile_nonCourseCategory_throws8000() {
        Category note = category(3L, "Ghi chú");
        note.setCategoryType(CategoryType.NOTE);
        when(categoryRepository.findAllById(Set.of(3L))).thenReturn(List.of(note));

        assertThatThrownBy(() -> service.updateProfile(USER_ID,
                new UpdateLearningProfileRequest(CourseLevel.BEGINNER, 5, Set.of(3L))))
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.PROFILE_CATEGORY_INVALID);
    }

    @Test
    void updateProfile_missingUser_throwsUserNotFound() {
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateProfile(USER_ID,
                new UpdateLearningProfileRequest(CourseLevel.BEGINNER, 5, Set.of())))
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
    }

    private static Category category(Long id, String title) {
        return Category.builder().id(id).title(title).categoryType(CategoryType.COURSE).build();
    }
}
