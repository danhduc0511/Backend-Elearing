package vn.elearning.backend_elearing.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.elearning.backend_elearing.audit.anomaly.AnomalyAnalysisRequest;
import vn.elearning.backend_elearing.audit.anomaly.AnomalyAnalysisResponse;
import vn.elearning.backend_elearing.audit.anomaly.AnomalyAnalysisService;
import vn.elearning.backend_elearing.audit.dto.AuditLogQuery;
import vn.elearning.backend_elearing.audit.dto.AuditLogResponse;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;

import java.time.LocalDate;

/**
 * Nhật ký hoạt động cho admin. Quyền ADMIN được chặn ở SecurityConfig (/api/v1/admin/**).
 */
@RestController
@RequestMapping("/api/v1/admin/audit-logs")
@RequiredArgsConstructor
@Tag(name = "Admin - Audit logs", description = "Nhật ký hoạt động (chỉ ADMIN)")
public class AdminAuditLogController {

    private final AuditLogService auditLogService;
    private final AnomalyAnalysisService anomalyAnalysisService;

    @GetMapping
    @Operation(summary = "Nhật ký hoạt động, lọc theo người thực hiện, hành động, đối tượng, email, khoảng ngày; mới nhất trước")
    public ApiResponse<PageResponse<AuditLogResponse>> getLogs(
            @RequestParam(value = "actorId", required = false) Long actorId,
            @RequestParam(value = "action", required = false) AuditAction action,
            @RequestParam(value = "targetType", required = false) AuditTargetType targetType,
            @RequestParam(value = "targetId", required = false) Long targetId,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(value = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "20") int size
    ) {
        AuditLogQuery query = new AuditLogQuery(actorId, action, targetType, targetId, keyword, from, to);
        return ApiResponse.success("Lấy nhật ký hoạt động thành công", auditLogService.getLogs(query, page, size));
    }

    @PostMapping("/anomaly-analysis")
    @Operation(summary = "Phân tích hành vi bất thường bằng AI trong khoảng ngày (tối đa 90 ngày), kèm dòng nhật ký làm bằng chứng")
    public ApiResponse<AnomalyAnalysisResponse> analyzeAnomalies(@RequestBody AnomalyAnalysisRequest request) {
        return ApiResponse.success("Phân tích nhật ký thành công",
                anomalyAnalysisService.analyze(request.from(), request.to()));
    }
}
