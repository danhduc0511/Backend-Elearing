package vn.elearning.backend_elearing.ai.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.ai.dto.request.CourseAssistantChatRequest;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantChatResponse;
import vn.elearning.backend_elearing.ai.dto.response.CourseAssistantStarterResponse;
import vn.elearning.backend_elearing.ai.service.CourseAssistantService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;

// Chỉ học viên (SecurityConfig chặn vai trò khác ở /api/v1/ai/course-assistant/**)
@RestController
@RequestMapping("/api/v1/ai/course-assistant")
@RequiredArgsConstructor
@Tag(name = "Course Assistant", description = "Trợ lý AI tìm khóa học cho học viên")
public class CourseAssistantController {

    private final CourseAssistantService courseAssistantService;

    @GetMapping("/starter")
    @Operation(summary = "Lời chào và nút chọn nhanh khi mở khung chat")
    public ApiResponse<CourseAssistantStarterResponse> starter(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy lời chào trợ lý thành công",
                courseAssistantService.starter(JwtUser.userId(jwt)));
    }

    @PostMapping("/chat")
    @Operation(summary = "Hỏi trợ lý AI; trả lời đáp, nút chọn nhanh và tối đa 3 thẻ khóa học")
    public ApiResponse<CourseAssistantChatResponse> chat(@AuthenticationPrincipal Jwt jwt,
                                                         @Valid @RequestBody CourseAssistantChatRequest request) {
        return ApiResponse.success("Trợ lý đã trả lời",
                courseAssistantService.chat(JwtUser.userId(jwt), request));
    }
}
