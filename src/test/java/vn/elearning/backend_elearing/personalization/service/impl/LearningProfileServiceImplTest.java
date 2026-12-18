package vn.elearning.backend_elearing.personalization.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.Enrollment;
import vn.elearning.backend_elearing.course.enums.CourseLevel;
import vn.elearning.backend_elearing.course.enums.EnrollmentStatus;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.personalization.dto.request.UpdateLearningProfileRequest;
import vn.elearning.backend_elearing.personalization.dto.response.LearningProfileResponse;
import vn.elearning.backend_elearing.personalization.dto.response.LearningProfileResponse.CourseItem;
import vn.elearning.backend_elearing.personalization.entity.LearningProfile;
import vn.elearning.backend_elearing.personalization.repository.LearningAdviceRepository;
import vn.elearning.backend_elearing.personalization.repository.LearningProfileRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class LearningProfileServiceImplTest {

    private static final Long USER_ID = 42L;

    private final Course java = course(1L, "Java");
    private final Course sql = course(2L, "SQL");

    private LearningProfileRepository profileRepository;
    private LearningAdviceRepository adviceRepository;
    private EnrollmentRepository enrollmentRepository;
    private UserRepository userRepository;
    private LearningProfileServiceImpl service;

    @BeforeEach
    void setUp() {
        profileRepository = mock(LearningProfileRepository.class);
        adviceRepository = mock(LearningAdviceRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        userRepository = mock(UserRepository.class);
        when(profileRepository.save(any(LearningProfile.class))).thenAnswer(inv -> inv.getArgument(0));
        service = new LearningProfileServiceImpl(profileRepository, adviceRepository, enrollmentRepository,
                userRepository);
    }

    @Test
    void getProfile_withoutProfile_returnsDefaultsAndCreatesNothing() {
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());

        LearningProfileResponse response = service.getProfile(USER_ID);

        assertThat(response.isDefault()).isTrue();
        assertThat(response.targetLevel()).isEqualTo(CourseLevel.BEGINNER);
        assertThat(response.weeklyLessonGoal()).isEqualTo(5);
        assertThat(response.courses()).isEmpty();
        verify(profileRepository, never()).save(any());
    }

    @Test
    void getProfile_listsFocusCoursesInEnrollmentOrderAndSkipsDroppedOnes() {
        Course dropped = course(3L, "Đã hủy");
        enrolled(sql, java);
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(profile(java, sql, dropped)));

        LearningProfileResponse response = service.getProfile(USER_ID);

        assertThat(response.isDefault()).isFalse();
        assertThat(response.courses()).extracting(CourseItem::title).containsExactly("SQL", "Java");
    }

    @Test
    void updateProfile_createsProfileForUser() {
        User user = new User();
        enrolled(java, sql);
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        LearningProfileResponse response = service.updateProfile(USER_ID,
                new UpdateLearningProfileRequest(CourseLevel.INTERMEDIATE, 4, Set.of(1L)));

        assertThat(response.targetLevel()).isEqualTo(CourseLevel.INTERMEDIATE);
        assertThat(response.weeklyLessonGoal()).isEqualTo(4);
        assertThat(response.courses()).extracting(CourseItem::id).containsExactly(1L);
        verify(profileRepository).save(argThat(p -> p.getUser() == user));
    }

    @Test
    void updateProfile_changingFocus_clearsGeneralAdvice() {
        enrolled(java, sql);
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(profile(java)));

        LearningProfileResponse response = service.updateProfile(USER_ID,
                new UpdateLearningProfileRequest(CourseLevel.BEGINNER, 5, Set.of()));

        assertThat(response.courses()).isEmpty();
        verify(adviceRepository).deleteGeneralByUser(USER_ID);
        verifyNoInteractions(userRepository);
    }

    @Test
    void updateProfile_sameFocus_keepsAdvice() {
        enrolled(java, sql);
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(profile(java)));

        service.updateProfile(USER_ID, new UpdateLearningProfileRequest(CourseLevel.ADVANCED, 7, Set.of(1L)));

        verify(adviceRepository, never()).deleteGeneralByUser(anyLong());
    }

    @Test
    void updateProfile_courseNotEnrolled_throws8000() {
        enrolled(java);

        assertThatThrownBy(() -> service.updateProfile(USER_ID,
                new UpdateLearningProfileRequest(CourseLevel.BEGINNER, 5, Set.of(1L, 2L))))
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.PROFILE_COURSE_INVALID);
        verify(profileRepository, never()).save(any());
    }

    @Test
    void updateProfile_missingUser_throwsUserNotFound() {
        enrolled();
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateProfile(USER_ID,
                new UpdateLearningProfileRequest(CourseLevel.BEGINNER, 5, Set.of())))
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
    }

    private void enrolled(Course... courses) {
        when(enrollmentRepository.findWithCourseByUser(USER_ID, EnrollmentStatus.ACTIVE)).thenReturn(
                Arrays.stream(courses).map(c -> Enrollment.builder().courseId(c).build()).toList());
    }

    private static LearningProfile profile(Course... focus) {
        return LearningProfile.builder()
                .targetLevel(CourseLevel.ADVANCED)
                .weeklyLessonGoal(10)
                .focusCourses(new HashSet<>(List.of(focus)))
                .build();
    }

    private static Course course(Long id, String title) {
        return Course.builder().id(id).title(title).build();
    }
}
