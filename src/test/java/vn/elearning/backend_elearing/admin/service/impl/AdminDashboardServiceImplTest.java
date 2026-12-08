package vn.elearning.backend_elearing.admin.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.elearning.backend_elearing.admin.dto.response.AdminKpiResponse;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminDashboardServiceImplTest {

    private UserRepository userRepository;
    private CourseRepository courseRepository;
    private AdminDashboardServiceImpl service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        courseRepository = mock(CourseRepository.class);
        service = new AdminDashboardServiceImpl(userRepository, courseRepository);
    }

    @Test
    void sumsUsersByRoleAndCountsCoursesByStatus() {
        when(userRepository.countGroupByRole()).thenReturn(List.of(
                new Object[]{UserRole.STUDENT, 17L},
                new Object[]{UserRole.TEACHER, 10L},
                new Object[]{UserRole.ADMIN, 8L}));
        when(courseRepository.countByCourseStaus(CourseStaus.PENDING)).thenReturn(2L);
        when(courseRepository.countByCourseStaus(CourseStaus.PUBLISHED)).thenReturn(5L);

        AdminKpiResponse kpis = service.getKpis();

        assertEquals(35L, kpis.totalUsers());
        assertEquals(17L, kpis.totalStudents());
        assertEquals(10L, kpis.totalTeachers());
        assertEquals(2L, kpis.pendingCourses());
        assertEquals(5L, kpis.publishedCourses());
    }

    @Test
    void missingRoleCountsAsZero() {
        when(userRepository.countGroupByRole()).thenReturn(List.<Object[]>of(new Object[]{UserRole.ADMIN, 1L}));

        AdminKpiResponse kpis = service.getKpis();

        assertEquals(1L, kpis.totalUsers());
        assertEquals(0L, kpis.totalStudents());
        assertEquals(0L, kpis.totalTeachers());
        assertEquals(0L, kpis.pendingCourses());
        assertEquals(0L, kpis.publishedCourses());
    }
}
