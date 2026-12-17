package vn.elearning.backend_elearing.notification.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.notification.dto.response.NotificationResponse;
import vn.elearning.backend_elearing.notification.dto.response.ReadAllResponse;
import vn.elearning.backend_elearing.notification.dto.response.UnreadCountResponse;
import vn.elearning.backend_elearing.notification.service.NotificationService;

/**
 * Thông báo trong app của người đang đăng nhập (mọi vai trò). FE gọi định kỳ 30 giây.
 * Thông báo của người khác trả 404.
 */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Thông báo trong app của người dùng hiện tại")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @Operation(summary = "Danh sách thông báo của tôi, mới nhất trước")
    public ApiResponse<PageResponse<NotificationResponse>> getMyNotifications(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size
    ) {
        return ApiResponse.success("Lấy danh sách thông báo thành công",
                notificationService.getMyNotifications(JwtUser.userId(jwt), page, size));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Số thông báo chưa đọc")
    public ApiResponse<UnreadCountResponse> countUnread(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy số thông báo chưa đọc thành công",
                notificationService.countUnread(JwtUser.userId(jwt)));
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Đánh dấu một thông báo đã đọc")
    public ApiResponse<NotificationResponse> markRead(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") @Positive Long id
    ) {
        return ApiResponse.success("Đánh dấu đã đọc thành công",
                notificationService.markRead(JwtUser.userId(jwt), id));
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Đánh dấu tất cả thông báo đã đọc")
    public ApiResponse<ReadAllResponse> markAllRead(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Đánh dấu tất cả đã đọc thành công",
                notificationService.markAllRead(JwtUser.userId(jwt)));
    }
}
