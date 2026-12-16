package vn.elearning.backend_elearing.exercises.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

// Kiểm tra quyền dùng chung cho module exercises
@Component
@RequiredArgsConstructor
public class ExerciseAccess {

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;

    // Người dùng phải tồn tại (USER_NOT_FOUND) và là giảng viên (FORBIDDEN)
    public User requireTeacher(Long userId) {
        return requireRole(userId, UserRole.TEACHER);
    }

    // Người dùng phải tồn tại (USER_NOT_FOUND) và là học viên (FORBIDDEN)
    public User requireStudent(Long userId) {
        return requireRole(userId, UserRole.STUDENT);
    }

    // Người dùng phải tồn tại (USER_NOT_FOUND) và là giảng viên hoặc học viên (FORBIDDEN)
    public User requireTeacherOrStudent(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        if (user.getRole() != UserRole.TEACHER && user.getRole() != UserRole.STUDENT) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        return user;
    }

    // Khóa thuộc giảng viên; không phải chủ thì coi như không tồn tại (COURSE_NOT_FOUND)
    public Course findOwnedCourse(Long courseId, Long teacherId) {
        return courseRepository.findById(courseId)
                .filter(course -> course.getTeacher().getId().equals(teacherId))
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
    }

    private User requireRole(Long userId, UserRole role) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        if (user.getRole() != role) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        return user;
    }
}
