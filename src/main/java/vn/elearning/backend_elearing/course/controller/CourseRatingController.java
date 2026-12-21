package vn.elearning.backend_elearing.course.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.course.dto.request.RatingReplyRequest;
import vn.elearning.backend_elearing.course.dto.request.RatingRequest;
import vn.elearning.backend_elearing.course.dto.response.MyRatingResponse;
import vn.elearning.backend_elearing.course.dto.response.RatingResponse;
import vn.elearning.backend_elearing.course.dto.response.RatingSummaryResponse;
import vn.elearning.backend_elearing.course.service.CourseRatingService;

/** Đánh giá khóa học: học viên đã mua viết / sửa / xóa, giảng viên của khóa trả lời. */
@RestController
@RequestMapping("/api/v1/courses/{courseId}/ratings")
@RequiredArgsConstructor
@Validated
@Tag(name = "Course ratings", description = "Đánh giá khóa học của học viên")
public class CourseRatingController {

    private final CourseRatingService ratingService;

    @GetMapping
    @Operation(summary = "Đánh giá đang hiện của khóa, mới nhất trước; lọc số sao, chưa trả lời")
    public ApiResponse<PageResponse<RatingResponse>> getRatings(
            @PathVariable("courseId") @Positive Long courseId,
            @RequestParam(value = "stars", required = false) Integer stars,
            @RequestParam(value = "unreplied", defaultValue = "false") boolean unreplied,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size
    ) {
        return ApiResponse.success("Lấy danh sách đánh giá thành công",
                ratingService.getRatings(courseId, stars, unreplied, page, size));
    }

    @GetMapping("/summary")
    @Operation(summary = "Điểm trung bình, số lượt, phân bố 5 mức sao, số đánh giá chưa trả lời")
    public ApiResponse<RatingSummaryResponse> getSummary(@PathVariable("courseId") @Positive Long courseId) {
        return ApiResponse.success("Lấy điểm đánh giá thành công", ratingService.getSummary(courseId));
    }

    @GetMapping("/me")
    @Operation(summary = "Đánh giá của tôi và việc tôi có được viết đánh giá không")
    public ApiResponse<MyRatingResponse> getMine(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("courseId") @Positive Long courseId
    ) {
        return ApiResponse.success("Lấy đánh giá của bạn thành công", ratingService.getMine(courseId, JwtUser.userId(jwt)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Viết đánh giá; cần đã mua khóa, mỗi người 1 đánh giá")
    public ApiResponse<RatingResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("courseId") @Positive Long courseId,
            @Valid @RequestBody RatingRequest request
    ) {
        return ApiResponse.<RatingResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Cảm ơn bạn đã đánh giá khóa học")
                .data(ratingService.create(courseId, JwtUser.userId(jwt), request))
                .build();
    }

    @PutMapping("/me")
    @Operation(summary = "Sửa đánh giá của tôi")
    public ApiResponse<RatingResponse> updateMine(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("courseId") @Positive Long courseId,
            @Valid @RequestBody RatingRequest request
    ) {
        return ApiResponse.success("Đã cập nhật đánh giá", ratingService.updateMine(courseId, JwtUser.userId(jwt), request));
    }

    @DeleteMapping("/me")
    @Operation(summary = "Xóa đánh giá của tôi (kèm câu trả lời)")
    public ApiResponse<Void> deleteMine(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("courseId") @Positive Long courseId
    ) {
        ratingService.deleteMine(courseId, JwtUser.userId(jwt));
        return ApiResponse.success("Đã xóa đánh giá", null);
    }

    @PutMapping("/{ratingId}/reply")
    @Operation(summary = "Giảng viên của khóa viết hoặc sửa câu trả lời")
    public ApiResponse<RatingResponse> reply(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("courseId") @Positive Long courseId,
            @PathVariable("ratingId") @Positive Long ratingId,
            @Valid @RequestBody RatingReplyRequest request
    ) {
        return ApiResponse.success("Đã lưu câu trả lời",
                ratingService.reply(courseId, ratingId, JwtUser.userId(jwt), request));
    }

    @DeleteMapping("/{ratingId}/reply")
    @Operation(summary = "Giảng viên của khóa xóa câu trả lời")
    public ApiResponse<Void> deleteReply(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("courseId") @Positive Long courseId,
            @PathVariable("ratingId") @Positive Long ratingId
    ) {
        ratingService.deleteReply(courseId, ratingId, JwtUser.userId(jwt));
        return ApiResponse.success("Đã xóa câu trả lời", null);
    }
}
