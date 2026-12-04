package vn.elearning.backend_elearing.personalization.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.personalization.dto.request.UpdateLearningProfileRequest;
import vn.elearning.backend_elearing.personalization.dto.response.LearningProfileResponse;
import vn.elearning.backend_elearing.personalization.service.LearningProfileService;

@RestController
@RequestMapping("/api/v1/personalization")
@RequiredArgsConstructor
@Tag(name = "Personalization", description = "Cá nhân hóa học tập của người dùng đang đăng nhập")
public class PersonalizationController {

    private final LearningProfileService learningProfileService;

    @GetMapping("/profile")
    @Operation(summary = "Lấy hồ sơ học tập; chưa có thì trả mặc định (isDefault = true)")
    public ApiResponse<LearningProfileResponse> getProfile(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy hồ sơ học tập thành công",
                learningProfileService.getProfile(JwtUser.userId(jwt)));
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
