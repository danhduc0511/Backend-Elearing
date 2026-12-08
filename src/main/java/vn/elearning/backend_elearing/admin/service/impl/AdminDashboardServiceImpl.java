package vn.elearning.backend_elearing.admin.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.admin.dto.response.AdminKpiResponse;
import vn.elearning.backend_elearing.admin.service.AdminDashboardService;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.EnumMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminDashboardServiceImpl implements AdminDashboardService {

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;

    @Override
    @Transactional(readOnly = true)
    public AdminKpiResponse getKpis() {
        // 1. Đếm tài khoản theo vai trò bằng một truy vấn gộp; vai trò chưa có ai thì là 0
        Map<UserRole, Long> byRole = new EnumMap<>(UserRole.class);
        for (Object[] row : userRepository.countGroupByRole()) {
            byRole.put((UserRole) row[0], (Long) row[1]);
        }
        long totalUsers = byRole.values().stream().mapToLong(Long::longValue).sum();

        // 2. Khóa học chờ duyệt và đã xuất bản
        return AdminKpiResponse.builder()
                .totalUsers(totalUsers)
                .totalStudents(byRole.getOrDefault(UserRole.STUDENT, 0L))
                .totalTeachers(byRole.getOrDefault(UserRole.TEACHER, 0L))
                .pendingCourses(courseRepository.countByCourseStaus(CourseStaus.PENDING))
                .publishedCourses(courseRepository.countByCourseStaus(CourseStaus.PUBLISHED))
                .build();
    }
}
