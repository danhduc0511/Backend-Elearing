package vn.elearning.backend_elearing.course.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.course.dto.request.CreateAnnouncementRequest;
import vn.elearning.backend_elearing.course.dto.response.AnnouncementResponse;
import vn.elearning.backend_elearing.course.dto.response.StudyReminderResponse;
import vn.elearning.backend_elearing.course.service.CourseAnnouncementService;

/** Giảng viên gửi thông báo cho học viên đang học khóa của mình và xem lại thông báo đã gửi. */
@RestController
@RequestMapping("/api/v1/courses")
@RequiredArgsConstructor
@Validated
@Tag(name = "Course announcements", description = "Thông báo giảng viên gửi cho học viên khóa học")
public class CourseAnnouncementController {

    private final CourseAnnouncementService announcementService;

    @PostMapping("/{id}/announcements")
    @Operation(summary = "Gửi thông báo cho học viên đang học khóa của mình (trong app + email)")
    public ApiResponse<AnnouncementResponse> send(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") @Positive Long id,
            @Valid @RequestBody CreateAnnouncementRequest request
    ) {
        AnnouncementResponse response = announcementService.send(id, JwtUser.userId(jwt), request);
        return ApiResponse.success("Đã gửi thông báo tới " + response.recipientCount() + " học viên", response);
    }

    @PostMapping("/{id}/students/{studentId}/reminders")
    @Operation(summary = "Nhắc riêng một học viên học tiếp khóa của mình (chuông), mỗi ngày một lần")
    public ApiResponse<StudyReminderResponse> remind(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("id") @Positive Long id,
            @PathVariable("studentId") @Positive Long studentId
    ) {
        return ApiResponse.success("Đã nhắc học viên",
                announcementService.remind(id, JwtUser.userId(jwt), studentId));
    }

    @GetMapping("/me/announcements")
    @Operation(summary = "Thông báo tôi đã gửi, mới nhất trước, lọc theo khóa")
    public ApiResponse<PageResponse<AnnouncementResponse>> getSent(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(value = "courseId", required = false) @Positive Long courseId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size
    ) {
        return ApiResponse.success("Lấy danh sách thông báo đã gửi thành công",
                announcementService.getSent(JwtUser.userId(jwt), courseId, page, size));
    }
}
