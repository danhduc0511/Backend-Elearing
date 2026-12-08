package vn.elearning.backend_elearing.admin.service;

import vn.elearning.backend_elearing.admin.dto.response.AdminUserResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.user.enums.UserRole;
import vn.elearning.backend_elearing.user.enums.UserStatus;

/**
 * Quản lý tài khoản dành cho admin.
 */
public interface AdminUserService {

    /**
     * Danh sách tài khoản, mới tạo trước.
     *
     * @param keyword tìm theo họ tên hoặc email, không phân biệt hoa thường; null/rỗng = bỏ qua
     * @param role    null = mọi vai trò
     * @param status  null = mọi trạng thái
     * @param page    bắt đầu từ 1
     * @param size    1–100
     */
    PageResponse<AdminUserResponse> getUsers(String keyword, UserRole role, UserStatus status, int page, int size);

    /** Khóa/mở khóa tài khoản; khóa thì thu hồi mọi refresh token. Admin không tự đổi chính mình. */
    AdminUserResponse updateStatus(Long adminId, Long userId, UserStatus status);

    /** Đổi vai trò tài khoản. Admin không tự đổi chính mình; giảng viên còn khóa học thì không đổi được. */
    AdminUserResponse updateRole(Long adminId, Long userId, UserRole role);
}
