package vn.elearning.backend_elearing.security;

/**
 * Kiểm tra access token còn được dùng không: tài khoản phải ACTIVE và vai trò trong token phải khớp vai trò hiện tại.
 */
public interface UserAccessChecker {

    boolean isAllowed(Long userId, String role);

    // Bỏ trạng thái đã nhớ của một user, gọi khi khóa, đổi vai trò hoặc xóa tài khoản
    void evict(Long userId);
}
