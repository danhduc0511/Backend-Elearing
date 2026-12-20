package vn.elearning.backend_elearing.selfstudy.controller;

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
import vn.elearning.backend_elearing.selfstudy.dto.request.UpdateGoalRequest;
import vn.elearning.backend_elearing.selfstudy.dto.response.GoalResponse;
import vn.elearning.backend_elearing.selfstudy.service.StudyGoalService;

@RestController
@RequestMapping("/api/v1/self-study/goal")
@RequiredArgsConstructor
@Tag(name = "Self Study", description = "Tự học của học viên đang đăng nhập")
public class StudyGoalController {

    private final StudyGoalService studyGoalService;

    @GetMapping
    @Operation(summary = "Mục tiêu học tập và tiến độ; chưa đặt thì trả mặc định")
    public ApiResponse<GoalResponse> getGoal(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy mục tiêu học tập thành công",
                studyGoalService.getGoal(JwtUser.userId(jwt)));
    }

    @PutMapping
    @Operation(summary = "Lưu mục tiêu học tập: tên kỹ năng, ngày đích, tối đa 5 khóa đã đăng ký, số việc mỗi ngày")
    public ApiResponse<GoalResponse> updateGoal(@AuthenticationPrincipal Jwt jwt,
                                                @Valid @RequestBody UpdateGoalRequest request) {
        return ApiResponse.success("Lưu mục tiêu học tập thành công",
                studyGoalService.updateGoal(JwtUser.userId(jwt), request));
    }
}
