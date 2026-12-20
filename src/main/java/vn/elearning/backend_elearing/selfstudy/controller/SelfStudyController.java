package vn.elearning.backend_elearing.selfstudy.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.selfstudy.dto.response.ActivityResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.InsightsResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.ReviewItemResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.RoadmapResponse;
import vn.elearning.backend_elearing.selfstudy.dto.response.TodayResponse;
import vn.elearning.backend_elearing.selfstudy.service.SelfStudyService;

@RestController
@RequestMapping("/api/v1/self-study")
@RequiredArgsConstructor
@Validated
@Tag(name = "Self Study", description = "Tự học của học viên đang đăng nhập")
public class SelfStudyController {

    private final SelfStudyService selfStudyService;

    @GetMapping("/today")
    @Operation(summary = "Đồng bộ dữ liệu học mới, dàn lại lịch quá hạn, trả việc hôm nay và bài học tiếp")
    public ApiResponse<TodayResponse> getToday(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy việc hôm nay thành công", selfStudyService.getToday(JwtUser.userId(jwt)));
    }

    @GetMapping("/insights")
    @Operation(summary = "Hổng nền, thiếu thực hành đang mở và bài nắm chưa vững; lọc theo courseId nếu có")
    public ApiResponse<InsightsResponse> getInsights(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(value = "courseId", required = false) @Positive Long courseId) {
        return ApiResponse.success("Lấy phần cần chú ý thành công",
                selfStudyService.getInsights(JwtUser.userId(jwt), courseId));
    }

    @PostMapping("/reviews/{id}/done")
    @Operation(summary = "Đánh dấu đã làm / đã ôn; ôn chống quên thì sang mốc kế tiếp")
    public ApiResponse<ReviewItemResponse> markDone(@AuthenticationPrincipal Jwt jwt,
                                                    @PathVariable("id") @Positive Long id) {
        return ApiResponse.success("Đánh dấu đã xong thành công", selfStudyService.markDone(JwtUser.userId(jwt), id));
    }

    @PostMapping("/reviews/{id}/skip")
    @Operation(summary = "Bỏ qua một việc")
    public ApiResponse<ReviewItemResponse> skip(@AuthenticationPrincipal Jwt jwt,
                                                @PathVariable("id") @Positive Long id) {
        return ApiResponse.success("Bỏ qua thành công", selfStudyService.skip(JwtUser.userId(jwt), id));
    }

    @PostMapping("/reviews/{id}/explain")
    @Operation(summary = "AI giải thích chỗ hổng kiến thức nền; đã có thì trả lại, không gọi AI lần nữa")
    public ApiResponse<ReviewItemResponse> explain(@AuthenticationPrincipal Jwt jwt,
                                                   @PathVariable("id") @Positive Long id) {
        return ApiResponse.success("AI giải thích thành công", selfStudyService.explain(JwtUser.userId(jwt), id));
    }

    @GetMapping("/roadmap")
    @Operation(summary = "Lộ trình chương của một khóa; bỏ trống courseId thì lấy khóa mở bài gần nhất; chưa đăng ký khóa nào thì 204")
    public ResponseEntity<ApiResponse<RoadmapResponse>> getRoadmap(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(value = "courseId", required = false) @Positive Long courseId) {
        return selfStudyService.getRoadmap(JwtUser.userId(jwt), courseId)
                .map(r -> ResponseEntity.ok(ApiResponse.success("Lấy lộ trình khóa học thành công", r)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/activity")
    @Operation(summary = "Chuỗi ngày học: chuỗi hiện tại, dài nhất, hôm nay và các ngày có học trong tháng")
    public ApiResponse<ActivityResponse> getActivity(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy chuỗi ngày học thành công", selfStudyService.getActivity(JwtUser.userId(jwt)));
    }
}
