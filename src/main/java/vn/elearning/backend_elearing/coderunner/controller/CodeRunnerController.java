package vn.elearning.backend_elearing.coderunner.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.coderunner.service.CodeRunService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.exercises.dto.response.CodeLanguageResponse;

import java.util.List;

@RestController
@RequestMapping("/api/v1/code-runner")
@RequiredArgsConstructor
@Tag(name = "Code runner", description = "Máy chạy code cho bài tập lập trình")
public class CodeRunnerController {

    private final CodeRunService codeRunService;

    @GetMapping("/languages")
    @Operation(summary = "Ngôn ngữ lập trình đang hỗ trợ")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<CodeLanguageResponse>> getLanguages(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy danh sách ngôn ngữ thành công", codeRunService.getLanguages(JwtUser.userId(jwt)));
    }
}
