package vn.elearning.backend_elearing.security;

/**
 * Bản dùng cho test web: mọi token hợp lệ đều được chấp nhận, không đọc DB.
 * Test cần kiểm tra khóa / đổi vai trò thì dùng bean giả lập riêng.
 */
public class AllowAllUserAccessChecker implements UserAccessChecker {

    @Override
    public boolean isAllowed(Long userId, String role) {
        return true;
    }

    @Override
    public void evict(Long userId) {
        // không nhớ gì nên không có gì để xóa
    }
}
