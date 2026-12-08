package vn.elearning.backend_elearing.admin.dto.response;

import lombok.Builder;

/**
 * Số liệu tổng quan cho Dashboard admin. Đếm mọi tài khoản, kể cả đã khóa.
 *
 * @param totalUsers       tổng số tài khoản (mọi vai trò)
 * @param totalStudents    số học viên
 * @param totalTeachers    số giảng viên
 * @param pendingCourses   số khóa học đang chờ duyệt
 * @param publishedCourses số khóa học đã xuất bản
 */
@Builder
public record AdminKpiResponse(
        long totalUsers,
        long totalStudents,
        long totalTeachers,
        long pendingCourses,
        long publishedCourses
) {}
