package vn.elearning.backend_elearing.audit.service;

import vn.elearning.backend_elearing.audit.dto.AuditLogQuery;
import vn.elearning.backend_elearing.audit.dto.AuditLogResponse;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.user.entity.User;

public interface AuditLogService {

    /**
     * Ghi nhật ký, người thực hiện lấy từ access token của request hiện tại.
     * Chạy chung transaction với thao tác chính: thao tác rollback thì nhật ký cũng không được ghi.
     */
    void record(AuditAction action, AuditTargetType targetType, Long targetId, String detail);

    // Như trên nhưng người thực hiện truyền vào trực tiếp (đăng ký, đăng nhập, đăng xuất...)
    void record(User actor, AuditAction action, AuditTargetType targetType, Long targetId, String detail);

    // Đăng nhập sai: ghi trong transaction riêng vì thao tác đăng nhập sẽ ném lỗi và rollback
    void recordLoginFailed(String email, String reason);

    PageResponse<AuditLogResponse> getLogs(AuditLogQuery query, int page, int size);
}
