package vn.elearning.backend_elearing.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.admin.dto.response.AdminKpiResponse;
import vn.elearning.backend_elearing.admin.service.AdminDashboardService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;

/**
 * Số liệu Dashboard admin. Quyền ADMIN được chặn ở SecurityConfig (/api/v1/admin/**).
 */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Tag(name = "Admin - Dashboard", description = "Số liệu tổng quan (chỉ ADMIN)")
public class AdminDashboardController {

    private final AdminDashboardService adminDashboardService;

    @GetMapping("/kpis")
    @Operation(summary = "Tổng tài khoản theo vai trò, số khóa chờ duyệt và đã xuất bản")
    public ApiResponse<AdminKpiResponse> getKpis() {
        return ApiResponse.success("Lấy số liệu tổng quan thành công", adminDashboardService.getKpis());
    }
}
