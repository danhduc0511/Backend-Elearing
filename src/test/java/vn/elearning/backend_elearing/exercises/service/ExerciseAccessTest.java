package vn.elearning.backend_elearing.exercises.service;

import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ExerciseAccessTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final ExerciseAccess access = new ExerciseAccess(userRepository, mock(CourseRepository.class));

    private void givenRole(UserRole role) {
        User user = new User();
        user.setRole(role);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
    }

    @Test
    void teacherOrStudent_allowsBothRoles() {
        givenRole(UserRole.TEACHER);
        assertThat(access.requireTeacherOrStudent(1L).getRole()).isEqualTo(UserRole.TEACHER);
        givenRole(UserRole.STUDENT);
        assertThat(access.requireTeacherOrStudent(1L).getRole()).isEqualTo(UserRole.STUDENT);
    }

    @Test
    void teacherOrStudent_rejectsAdminAndUnknownUser() {
        givenRole(UserRole.ADMIN);
        assertThatThrownBy(() -> access.requireTeacherOrStudent(1L))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
        assertThatThrownBy(() -> access.requireTeacherOrStudent(2L))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.USER_NOT_FOUND));
    }
}
