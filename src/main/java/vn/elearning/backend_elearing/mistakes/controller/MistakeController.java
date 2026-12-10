package vn.elearning.backend_elearing.mistakes.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.mistakes.dto.request.SubmitPracticeRequest;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeExplanationResponse;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeResponse;
import vn.elearning.backend_elearing.mistakes.dto.response.MistakeSummaryResponse;
import vn.elearning.backend_elearing.mistakes.dto.response.PracticeResponse;
import vn.elearning.backend_elearing.mistakes.enums.MistakeStatus;
import vn.elearning.backend_elearing.mistakes.service.MistakeExplanationService;
import vn.elearning.backend_elearing.mistakes.service.MistakeService;

@RestController
@RequestMapping("/api/v1/mistakes")
@RequiredArgsConstructor
@Tag(name = "Mistakes", description = "Học từ lỗi sai của người dùng đang đăng nhập")
public class MistakeController {

    private final MistakeService mistakeService;
    private final MistakeExplanationService explanationService;

    @GetMapping
    @Operation(summary = "Sổ lỗi sai: câu đã từng sai, chưa sửa trước; lọc theo khóa, chủ đề, trạng thái")
    public ApiResponse<PageResponse<MistakeResponse>> getMistakes(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(value = "courseId", required = false) @Positive Long courseId,
            @RequestParam(value = "tag", required = false) @Size(max = 100) String tag,
            @RequestParam(value = "status", required = false) MistakeStatus status,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size
    ) {
        return ApiResponse.success("Lấy sổ lỗi sai thành công",
                mistakeService.getMistakes(JwtUser.userId(jwt), courseId, tag, status, page, size));
    }

    @GetMapping("/summary")
    @Operation(summary = "Đếm lỗi sai theo chủ đề: tổng, chưa sửa, đã sửa")
    public ApiResponse<MistakeSummaryResponse> getSummary(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(value = "courseId", required = false) @Positive Long courseId
    ) {
        return ApiResponse.success("Lấy tổng hợp lỗi sai thành công",
                mistakeService.getSummary(JwtUser.userId(jwt), courseId));
    }

    @PostMapping("/{questionId}/explain")
    @Operation(summary = "AI giải thích lần sai gần nhất của câu trắc nghiệm (có cache)")
    public ApiResponse<MistakeExplanationResponse> explain(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("questionId") @Positive Long questionId
    ) {
        return ApiResponse.success("Giải thích lỗi sai thành công",
                explanationService.explain(JwtUser.userId(jwt), questionId));
    }

    @PostMapping("/practice")
    @Operation(summary = "Tạo bộ ôn tập tối đa 10 câu từ câu đã sai và câu cùng chủ đề; đang có lượt dở thì trả lượt đó")
    public ApiResponse<PracticeResponse> createPractice(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam("courseId") @Positive Long courseId,
            @RequestParam(value = "tag", required = false) @Size(max = 100) String tag
    ) {
        return ApiResponse.success("Tạo bộ ôn tập thành công",
                mistakeService.createPractice(JwtUser.userId(jwt), courseId, tag));
    }

    @PostMapping("/practice/{sessionId}/submit")
    @Operation(summary = "Nộp bộ ôn tập; trả kết quả từng câu và số câu đã sửa được")
    public ApiResponse<PracticeResponse> submitPractice(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("sessionId") @Positive Long sessionId,
            @Valid @RequestBody SubmitPracticeRequest request
    ) {
        return ApiResponse.success("Nộp bộ ôn tập thành công",
                mistakeService.submitPractice(JwtUser.userId(jwt), sessionId, request.answers()));
    }

    @GetMapping("/practice/{sessionId}")
    @Operation(summary = "Xem một lượt ôn tập: đang làm thì có câu hỏi, đã nộp thì có kết quả")
    public ApiResponse<PracticeResponse> getPractice(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("sessionId") @Positive Long sessionId
    ) {
        return ApiResponse.success("Lấy lượt ôn tập thành công",
                mistakeService.getPractice(JwtUser.userId(jwt), sessionId));
    }
}
