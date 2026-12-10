package vn.elearning.backend_elearing.skiptests.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.skiptests.dto.request.SubmitSkipTestRequest;
import vn.elearning.backend_elearing.skiptests.dto.response.SkipTestResponse;
import vn.elearning.backend_elearing.skiptests.dto.response.SkipTestStatusResponse;
import vn.elearning.backend_elearing.skiptests.service.SkipTestService;

@RestController
@RequestMapping("/api/v1/skip-tests")
@RequiredArgsConstructor
@Tag(name = "Skip tests", description = "Kiểm tra vượt bài học của người dùng đang đăng nhập")
public class SkipTestController {

    private final SkipTestService skipTestService;

    @GetMapping("/lessons/{lessonId}")
    @Operation(summary = "Trạng thái kiểm tra vượt của bài: có cho làm không, lý do, lượt đang làm, kết quả gần nhất")
    public ApiResponse<SkipTestStatusResponse> getStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("lessonId") @Positive Long lessonId
    ) {
        return ApiResponse.success("Lấy trạng thái kiểm tra vượt thành công",
                skipTestService.getStatus(JwtUser.userId(jwt), lessonId));
    }

    @PostMapping("/lessons/{lessonId}")
    @Operation(summary = "Bắt đầu kiểm tra vượt (tối đa 10 câu trắc nghiệm); đang có lượt dở thì trả lượt đó")
    public ApiResponse<SkipTestResponse> start(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("lessonId") @Positive Long lessonId
    ) {
        return ApiResponse.success("Bắt đầu kiểm tra vượt thành công",
                skipTestService.start(JwtUser.userId(jwt), lessonId));
    }

    @PostMapping("/{testId}/submit")
    @Operation(summary = "Nộp kiểm tra vượt; đạt từ 80% thì bài được chứng minh thành thạo")
    public ApiResponse<SkipTestResponse> submit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("testId") @Positive Long testId,
            @Valid @RequestBody SubmitSkipTestRequest request
    ) {
        return ApiResponse.success("Nộp kiểm tra vượt thành công",
                skipTestService.submit(JwtUser.userId(jwt), testId, request.answers()));
    }

    @GetMapping("/{testId}")
    @Operation(summary = "Xem một lượt kiểm tra vượt: đang làm thì có câu hỏi, đã nộp thì có kết quả")
    public ApiResponse<SkipTestResponse> get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("testId") @Positive Long testId
    ) {
        return ApiResponse.success("Lấy lượt kiểm tra vượt thành công",
                skipTestService.get(JwtUser.userId(jwt), testId));
    }
}
