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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.exercises.dto.request.AddExerciseQuestionsRequest;
import vn.elearning.backend_elearing.exercises.dto.request.CreateExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateExerciseRequest;
import vn.elearning.backend_elearing.exercises.dto.request.UpdateExerciseStatusRequest;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseDetailResponse;
import vn.elearning.backend_elearing.exercises.dto.response.ExerciseSummaryResponse;
import vn.elearning.backend_elearing.exercises.enums.Difficulty;
import vn.elearning.backend_elearing.exercises.enums.ExerciseStatus;
import vn.elearning.backend_elearing.exercises.enums.ExerciseType;
import vn.elearning.backend_elearing.exercises.service.ExerciseService;

@RestController
@RequestMapping("/api/v1/exercises")
@RequiredArgsConstructor
@Tag(name = "Exercise", description = "Quản lý bài kiểm tra")
public class ExerciseController {
    private final ExerciseService exerciseService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Giảng viên tạo bài kiểm tra cho bài học thuộc khóa của mình")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<ExerciseDetailResponse> createExercise(
            @Valid @RequestBody CreateExerciseRequest request, @AuthenticationPrincipal Jwt jwt) {
        ExerciseDetailResponse response = exerciseService.createExercise(request, JwtUser.userId(jwt));
        return ApiResponse.<ExerciseDetailResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Tạo bài kiểm tra thành công")
                .data(response)
                .build();
    }

    @GetMapping
    @Operation(summary = "Lấy danh sách bài kiểm tra, phân trang và lọc")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResponse<ExerciseSummaryResponse>> getExercises(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long lessonId,
            @RequestParam(required = false) ExerciseStatus status,
            @RequestParam(required = false) ExerciseType exerciseType,
            @RequestParam(required = false) Difficulty difficulty,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction
    ) {
        return ApiResponse.success("Lấy danh sách bài kiểm tra thành công", exerciseService.getExercises(
                JwtUser.userId(jwt), courseId, lessonId, status, exerciseType, difficulty,
                page, size, sortBy, direction));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy chi tiết bài kiểm tra kèm câu hỏi và đáp án")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<ExerciseDetailResponse> getExerciseDetail(
            @PathVariable("id") @Positive Long id, @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy chi tiết bài kiểm tra thành công", exerciseService.getExerciseDetail(id, JwtUser.userId(jwt)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Giảng viên sửa nội dung bài kiểm tra đang ở bản nháp")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<ExerciseDetailResponse> updateExercise(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdateExerciseRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Cập nhật bài kiểm tra thành công",
                exerciseService.updateExercise(id, request, JwtUser.userId(jwt)));
    }

    @PostMapping("/{id}/questions")
    @Operation(summary = "Nối thêm câu từ ngân hàng vào cuối đề bản nháp")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<ExerciseDetailResponse> addQuestions(
            @PathVariable("id") Long id,
            @Valid @RequestBody AddExerciseQuestionsRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Thêm câu hỏi vào bài kiểm tra thành công",
                exerciseService.addQuestions(id, request, JwtUser.userId(jwt)));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Giảng viên xuất bản, ẩn hoặc mở lại bài kiểm tra")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<ExerciseDetailResponse> updateExerciseStatus(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdateExerciseStatusRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Cập nhật trạng thái bài kiểm tra thành công", exerciseService.updateExerciseStatus(id, request, JwtUser.userId(jwt)));
    }
}
