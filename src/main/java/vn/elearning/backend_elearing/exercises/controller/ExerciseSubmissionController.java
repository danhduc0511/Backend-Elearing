package vn.elearning.backend_elearing.exercises.controller;

import vn.elearning.backend_elearing.comon.util.JwtUser;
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
import vn.elearning.backend_elearing.coderunner.service.CodeRunService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.exercises.dto.request.ExerciseSubmissionRequest;
import vn.elearning.backend_elearing.exercises.dto.request.PreviewExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.RunCodeRequest;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.TeacherSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.enums.SubmissionStatus;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionStatisticsResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSubmissionSummaryResponse;
import vn.elearning.backend_elearing.exercises.dto.response.RunCodeResponse;
import vn.elearning.backend_elearing.exercises.dto.response.StartExerciseSubmissionResponse;
import vn.elearning.backend_elearing.exercises.dto.response.SubmissionCourseResponse;
import vn.elearning.backend_elearing.exercises.service.ExerciseSubmissionService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/exercise-submission")
@RequiredArgsConstructor
@Tag(name = "Exercise Submission", description = "Học viên làm bài kiểm tra")
public class ExerciseSubmissionController {
    private final ExerciseSubmissionService submissionService;
    private final CodeRunService codeRunService;

    @PostMapping("/{exerciseId}/start")
    @Operation(summary = "Học viên bắt đầu hoặc làm tiếp lượt làm bài, trả về đề không kèm đáp án")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<StartExerciseSubmissionResponse> startExercise(
            @PathVariable("exerciseId") @Positive Long exerciseId, @AuthenticationPrincipal Jwt jwt) {
        StartExerciseSubmissionResponse response = submissionService.startExercise(exerciseId, JwtUser.userId(jwt));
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
        ExerciseSubmissionResponse response = submissionService.submitExercise(request, JwtUser.userId(jwt));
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
        ExerciseSubmissionResponse response = submissionService.previewExercise(exerciseId, request, JwtUser.userId(jwt));
        return ApiResponse.<ExerciseSubmissionResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Chấm bài làm thử thành công")
                .data(response)
                .build();
    }

    @PostMapping("/{submissionId}/run")
    @Operation(summary = "Học viên chạy thử code một câu lập trình với test mẫu hoặc input tự nhập; không chấm, không lưu")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<RunCodeResponse> runInSubmission(
            @PathVariable("submissionId") @Positive Long submissionId,
            @Valid @RequestBody RunCodeRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        RunCodeResponse response = codeRunService.runInSubmission(submissionId, request, JwtUser.userId(jwt));
        return ApiResponse.<RunCodeResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Chạy thử xong")
                .data(response)
                .build();
    }

    @PostMapping("/{exerciseId}/preview/run")
    @Operation(summary = "Giảng viên chạy thử code một câu lập trình khi làm thử đề của mình")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<RunCodeResponse> runInPreview(
            @PathVariable("exerciseId") @Positive Long exerciseId,
            @Valid @RequestBody RunCodeRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        RunCodeResponse response = codeRunService.runInPreview(exerciseId, request, JwtUser.userId(jwt));
        return ApiResponse.<RunCodeResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Chạy thử xong")
                .data(response)
                .build();
    }

    @GetMapping("/me")
    @Operation(summary = "Lịch sử mọi lượt làm bài của học viên, lọc theo đề hoặc theo khóa nếu có")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResponse<ExerciseSubmissionSummaryResponse>> getMySubmissions(
            @RequestParam(value = "exerciseId", required = false) @Positive Long exerciseId,
            @RequestParam(value = "courseId", required = false) @Positive Long courseId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @AuthenticationPrincipal Jwt jwt) {
        PageResponse<ExerciseSubmissionSummaryResponse> response =
                submissionService.getMySubmissions(JwtUser.userId(jwt), exerciseId, courseId, page, size);
        return ApiResponse.<PageResponse<ExerciseSubmissionSummaryResponse>>builder()
                .code(HttpStatus.OK.value())
                .message("Lấy lịch sử làm bài thành công")
                .data(response)
                .build();
    }

    @GetMapping("/me/courses")
    @Operation(summary = "Các khóa học viên đã có lượt làm bài, kèm số lượt")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<SubmissionCourseResponse>> getMySubmissionCourses(@AuthenticationPrincipal Jwt jwt) {
        List<SubmissionCourseResponse> response = submissionService.getMySubmissionCourses(JwtUser.userId(jwt));
        return ApiResponse.<List<SubmissionCourseResponse>>builder()
                .code(HttpStatus.OK.value())
                .message("Lấy danh sách khóa đã làm bài thành công")
                .data(response)
                .build();
    }

    @GetMapping("/me/statistics")
    @Operation(summary = "Thống kê các lượt làm bài đã chấm của học viên")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<ExerciseSubmissionStatisticsResponse> getMyStatistics(@AuthenticationPrincipal Jwt jwt) {
        ExerciseSubmissionStatisticsResponse response = submissionService.getMyStatistics(JwtUser.userId(jwt));
        return ApiResponse.<ExerciseSubmissionStatisticsResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Lấy thống kê làm bài thành công")
                .data(response)
                .build();
    }

    @GetMapping("/teacher")
    @Operation(summary = "Giảng viên xem lượt làm bài của học viên trong các khóa của mình")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResponse<TeacherSubmissionSummaryResponse>> getTeacherSubmissions(
            @RequestParam(value = "courseId", required = false) @Positive Long courseId,
            @RequestParam(value = "exerciseId", required = false) @Positive Long exerciseId,
            @RequestParam(value = "status", required = false) SubmissionStatus status,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy danh sách bài nộp thành công", submissionService.getTeacherSubmissions(
                JwtUser.userId(jwt), courseId, exerciseId, status, keyword, page, size));
    }

    @GetMapping("/teacher/{submissionId}")
    @Operation(summary = "Giảng viên xem chi tiết một lượt làm bài của học viên")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<ExerciseSubmissionResponse> getTeacherSubmission(
            @PathVariable("submissionId") @Positive Long submissionId, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy kết quả làm bài thành công",
                submissionService.getTeacherSubmission(submissionId, JwtUser.userId(jwt)));
    }

    @GetMapping("/{submissionId}")
    @Operation(summary = "Xem lại kết quả một lượt làm bài đã nộp")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<ExerciseSubmissionResponse> getSubmission(
            @PathVariable("submissionId") @Positive Long submissionId, @AuthenticationPrincipal Jwt jwt) {
        ExerciseSubmissionResponse response = submissionService.getSubmission(submissionId, JwtUser.userId(jwt));
        return ApiResponse.<ExerciseSubmissionResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Lấy kết quả làm bài thành công")
                .data(response)
                .build();
    }
}
