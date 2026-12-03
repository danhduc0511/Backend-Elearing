package vn.elearning.backend_elearing.course.controller;


import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.course.dto.request.EnrollCourseRequest;
import vn.elearning.backend_elearing.course.dto.response.EnrollmentResponse;
import vn.elearning.backend_elearing.course.service.EnrollService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/enrollments")
@RequiredArgsConstructor
public class EnrollmentController {
    private final EnrollService enrollmentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<EnrollmentResponse> enrollCourse(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody EnrollCourseRequest request
    ) {
        Long userId = Long.valueOf(jwt.getSubject());
        EnrollmentResponse response = enrollmentService.enrollCourse(userId, request);
        return ApiResponse.<EnrollmentResponse>builder()
                .code(HttpStatus.CREATED.value())
                .message("Đăng ký khóa học thành công")
                .data(response)
                .build();
    }

    @GetMapping("/my-enrollments")
    public ApiResponse<List<EnrollmentResponse>> getMyEnrollments(
            @AuthenticationPrincipal Jwt jwt
    ) {
        Long userId = Long.valueOf(jwt.getSubject());
        List<EnrollmentResponse> response = enrollmentService.getMyEnrollments(userId);
        return ApiResponse.success("Lấy danh sách khóa học của tôi thành công", response);
    }
}
