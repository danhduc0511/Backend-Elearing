package vn.elearning.backend_elearing.exercises.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.exercises.dto.request.ExerciseSubmissionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.PreviewExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionStatisticsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.service.ExerciseSubmissionService;

@RestController
@RequestMapping("/api/v1/exercise-submission")
@RequiredArgsConstructor
@Tag(name = "Exercise Submission", description = "Học viên làm bài kiểm tra")
public class ExerciseSubmissionController {
    private final ExerciseSubmissionService submissionService;

    @PostMapping("/{exerciseId}/start")
    @Operation(summary = "Học viên bắt đầu hoặc làm tiếp lượt làm bài, trả về đề không kèm đáp án")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<StartExerciseSubmissionResponse> startExercise(
            @PathVariable("exerciseId") @Positive Long exerciseId, @AuthenticationPrincipal Jwt jwt) {
        StartExerciseSubmissionResponse response = submissionService.startExercise(exerciseId, getUserId(jwt));
        return ApiResponse.<StartExerciseSubmissionResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Bắt đầu làm bài thành công")
                .data(response)
                .build();
    }

    @PostMapping("/submit")
    @Operation(summary = "Học viên nộp bài, nhận kết quả chấm (tự luận chờ AI chấm xong)")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<ExerciseSubmissionResponse> submitExercise(
            @Valid @RequestBody ExerciseSubmissionRequest request, @AuthenticationPrincipal Jwt jwt) {
        ExerciseSubmissionResponse response = submissionService.submitExercise(request, getUserId(jwt));
        return ApiResponse.<ExerciseSubmissionResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Nộp bài thành công")
                .data(response)
                .build();
    }

    @PostMapping("/{exerciseId}/preview")
    @Operation(summary = "Giảng viên làm thử đề của mình, chấm như bài thật nhưng không lưu")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<ExerciseSubmissionResponse> previewExercise(
            @PathVariable("exerciseId") @Positive Long exerciseId,
            @Valid @RequestBody PreviewExerciseRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        ExerciseSubmissionResponse response = submissionService.previewExercise(exerciseId, request, getUserId(jwt));
        return ApiResponse.<ExerciseSubmissionResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Chấm bài làm thử thành công")
                .data(response)
                .build();
    }

    @GetMapping("/me")
    @Operation(summary = "Lịch sử mọi lượt làm bài của học viên, lọc theo đề nếu có")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResponse<ExerciseSubmissionSummaryResponse>> getMySubmissions(
            @RequestParam(value = "exerciseId", required = false) @Positive Long exerciseId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @AuthenticationPrincipal Jwt jwt) {
        PageResponse<ExerciseSubmissionSummaryResponse> response =
                submissionService.getMySubmissions(getUserId(jwt), exerciseId, page, size);
        return ApiResponse.<PageResponse<ExerciseSubmissionSummaryResponse>>builder()
                .code(HttpStatus.OK.value())
                .message("Lấy lịch sử làm bài thành công")
                .data(response)
                .build();
    }

    @GetMapping("/me/statistics")
    @Operation(summary = "Thống kê các lượt làm bài đã chấm của học viên")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<ExerciseSubmissionStatisticsResponse> getMyStatistics(@AuthenticationPrincipal Jwt jwt) {
        ExerciseSubmissionStatisticsResponse response = submissionService.getMyStatistics(getUserId(jwt));
        return ApiResponse.<ExerciseSubmissionStatisticsResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Lấy thống kê làm bài thành công")
                .data(response)
                .build();
    }

    @GetMapping("/{submissionId}")
    @Operation(summary = "Xem lại kết quả một lượt làm bài đã nộp")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<ExerciseSubmissionResponse> getSubmission(
            @PathVariable("submissionId") @Positive Long submissionId, @AuthenticationPrincipal Jwt jwt) {
        ExerciseSubmissionResponse response = submissionService.getSubmission(submissionId, getUserId(jwt));
        return ApiResponse.<ExerciseSubmissionResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Lấy kết quả làm bài thành công")
                .data(response)
                .build();
    }

    private Long getUserId(Jwt jwt) {
        if (jwt == null) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        try {
            return Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException exception) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
    }
}
