package vn.elearning.backend_elearing.personalization.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.personalization.dto.request.UpdateLearningProfileRequest;
import vn.elearning.backend_elearing.personalization.dto.response.AdviceResponse;
import vn.elearning.backend_elearing.personalization.dto.response.LearningProfileResponse;
import vn.elearning.backend_elearing.personalization.dto.response.OverviewResponse;
import vn.elearning.backend_elearing.personalization.dto.response.JourneyResponse;
import vn.elearning.backend_elearing.personalization.dto.response.LessonResourcesResponse;
import vn.elearning.backend_elearing.personalization.dto.response.RoadmapResponse;
import vn.elearning.backend_elearing.personalization.dto.response.WeakTopicsResponse;
import vn.elearning.backend_elearing.personalization.service.CourseJourneyService;
import vn.elearning.backend_elearing.personalization.service.LearningAdviceService;
import vn.elearning.backend_elearing.personalization.service.LearningProfileService;
import vn.elearning.backend_elearing.personalization.service.PersonalizationService;

@RestController
@RequestMapping("/api/v1/personalization")
@RequiredArgsConstructor
@Tag(name = "Personalization", description = "Cá nhân hóa học tập của người dùng đang đăng nhập")
public class PersonalizationController {

    private final LearningProfileService learningProfileService;
    private final PersonalizationService personalizationService;
    private final LearningAdviceService learningAdviceService;
    private final CourseJourneyService courseJourneyService;

    @GetMapping("/profile")
    @Operation(summary = "Lấy hồ sơ học tập; chưa có thì trả mặc định (isDefault = true)")
    public ApiResponse<LearningProfileResponse> getProfile(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy hồ sơ học tập thành công",
                learningProfileService.getProfile(JwtUser.userId(jwt)));
    }

    @GetMapping("/weak-topics")
    @Operation(summary = "Mức thành thạo theo chủ đề và bài học, yếu nhất đứng đầu; lọc theo courseId nếu có")
    public ApiResponse<WeakTopicsResponse> getWeakTopics(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(value = "courseId", required = false) @Positive Long courseId
    ) {
        return ApiResponse.success("Lấy phần yếu thành công",
                personalizationService.getWeakTopics(JwtUser.userId(jwt), courseId));
    }

    @GetMapping("/overview")
    @Operation(summary = "Mục tiêu tuần, top 5 bước tiếp theo và top 3 chủ đề yếu")
    public ApiResponse<OverviewResponse> getOverview(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy tổng quan học tập thành công",
                personalizationService.getOverview(JwtUser.userId(jwt)));
    }

    @GetMapping("/courses/{courseId}/roadmap")
    @Operation(summary = "Lộ trình một khóa đã đăng ký: trạng thái từng bài")
    public ApiResponse<RoadmapResponse> getRoadmap(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("courseId") @Positive Long courseId
    ) {
        return ApiResponse.success("Lấy lộ trình khóa học thành công",
                personalizationService.getRoadmap(JwtUser.userId(jwt), courseId));
    }

    @GetMapping("/courses/{courseId}/roadmap/lessons/{lessonId}")
    @Operation(summary = "Tài nguyên một bài trên lộ trình: nội dung chính, kiểm tra vượt, tài liệu, bài tập")
    public ApiResponse<LessonResourcesResponse> getLessonResources(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("courseId") @Positive Long courseId,
            @PathVariable("lessonId") @Positive Long lessonId
    ) {
        return ApiResponse.success("Lấy tài nguyên bài học thành công",
                courseJourneyService.getLessonResources(JwtUser.userId(jwt), courseId, lessonId));
    }

    @GetMapping("/courses/{courseId}/journey")
    @Operation(summary = "Hành trình học tập trong một khóa: tổng kết + các mốc, mới nhất trước")
    public ApiResponse<JourneyResponse> getJourney(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("courseId") @Positive Long courseId,
            @RequestParam(value = "limit", defaultValue = "20") @Min(1) @Max(100) int limit
    ) {
        return ApiResponse.success("Lấy hành trình học tập thành công",
                courseJourneyService.getJourney(JwtUser.userId(jwt), courseId, limit));
    }

    @PostMapping("/advice")
    @Operation(summary = "Lời khuyên AI; trả bản đã lưu nếu tạo chưa quá 24h, refresh = true để tạo lại")
    public ApiResponse<AdviceResponse> getAdvice(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(value = "courseId", required = false) @Positive Long courseId,
            @RequestParam(value = "refresh", defaultValue = "false") boolean refresh
    ) {
        return ApiResponse.success("Lấy lời khuyên học tập thành công",
                learningAdviceService.getAdvice(JwtUser.userId(jwt), courseId, refresh));
    }

    @PutMapping("/profile")
    @Operation(summary = "Tạo hoặc cập nhật hồ sơ học tập")
    public ApiResponse<LearningProfileResponse> updateProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateLearningProfileRequest request
    ) {
        return ApiResponse.success("Cập nhật hồ sơ học tập thành công",
                learningProfileService.updateProfile(JwtUser.userId(jwt), request));
    }
}
