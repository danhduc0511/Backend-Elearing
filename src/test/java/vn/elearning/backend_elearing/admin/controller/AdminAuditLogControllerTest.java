package vn.elearning.backend_elearing.admin.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.audit.anomaly.*;
import vn.elearning.backend_elearing.audit.dto.AuditLogQuery;
import vn.elearning.backend_elearing.audit.dto.AuditLogResponse;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;

import org.springframework.http.MediaType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminAuditLogControllerTest {

    private static final String BASE = "/api/v1/admin/audit-logs";
    private static final AuditLogQuery NO_FILTER = new AuditLogQuery(null, null, null, null, null, null, null);

    private AuditLogService service;
    private AnomalyAnalysisService anomalyService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(AuditLogService.class);
        anomalyService = mock(AnomalyAnalysisService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminAuditLogController(service, anomalyService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getLogs_usesDefaultsAndReturnsPage() throws Exception {
        AuditLogResponse log = new AuditLogResponse(5L, 1L, "admin@x.vn", "ADMIN", AuditAction.USER_LOCKED,
                AuditTargetType.USER, 10L, "a@x.vn", "203.0.113.7", "Chrome", Instant.parse("2026-12-16T03:00:00Z"));
        when(service.getLogs(NO_FILTER, 1, 20)).thenReturn(new PageResponse<>(List.of(log), 1, 20, 1, 1));

        mockMvc.perform(get(BASE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Lấy nhật ký hoạt động thành công"))
                .andExpect(jsonPath("$.data.content[0].action").value("USER_LOCKED"))
                .andExpect(jsonPath("$.data.content[0].actorEmail").value("admin@x.vn"))
                .andExpect(jsonPath("$.data.content[0].targetType").value("USER"))
                .andExpect(jsonPath("$.data.content[0].ipAddress").value("203.0.113.7"))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void getLogs_passesEveryFilter() throws Exception {
        when(service.getLogs(any(), anyInt(), anyInt())).thenReturn(new PageResponse<>(List.of(), 2, 50, 0, 0));

        mockMvc.perform(get(BASE)
                        .param("actorId", "7").param("action", "LOGIN_FAILED").param("targetType", "USER")
                        .param("targetId", "7").param("keyword", "s@x").param("from", "2026-12-01")
                        .param("to", "2026-12-16").param("page", "2").param("size", "50"))
                .andExpect(status().isOk());

        verify(service).getLogs(new AuditLogQuery(7L, AuditAction.LOGIN_FAILED, AuditTargetType.USER, 7L, "s@x",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 16)), 2, 50);
    }

    @Test
    void analyzeAnomalies_returnsFindings() throws Exception {
        LocalDate from = LocalDate.of(2026, 12, 25);
        LocalDate to = LocalDate.of(2026, 12, 31);
        Instant at = Instant.parse("2026-12-27T14:40:38Z");
        when(anomalyService.analyze(from, to)).thenReturn(new AnomalyAnalysisResponse(from, to, 1284, 1, List.of(
                new AnomalyAnalysisResponse.Finding(AnomalyType.CREDENTIAL_STUFFING, AnomalySeverity.MEDIUM, false, null,
                        "198.51.100.23", at, at, 6, "Lý do", "Theo dõi thêm", List.of()))));

        analyze("{\"from\":\"2026-12-25\",\"to\":\"2026-12-31\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.from").value("2026-12-25"))
                .andExpect(jsonPath("$.data.totalEvents").value(1284))
                .andExpect(jsonPath("$.data.findings[0].type").value("CREDENTIAL_STUFFING"))
                .andExpect(jsonPath("$.data.findings[0].severity").value("MEDIUM"))
                .andExpect(jsonPath("$.data.findings[0].ipAddress").value("198.51.100.23"));
    }

    @Test
    void analyzeAnomalies_badDateIsBadRequest() throws Exception {
        analyze("{\"from\":\"hôm qua\",\"to\":\"2026-12-31\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()));
        verifyNoInteractions(anomalyService);
    }

    @Test
    void analyzeAnomalies_aiDownIsServiceUnavailable() throws Exception {
        when(anomalyService.analyze(any(), any())).thenThrow(new AppException(ErrorCode.ANOMALY_AI_UNAVAILABLE));

        analyze("{\"from\":\"2026-12-25\",\"to\":\"2026-12-31\"}")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value(9004));
    }

    private org.springframework.test.web.servlet.ResultActions analyze(String body) throws Exception {
        return mockMvc.perform(post(BASE + "/anomaly-analysis").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void getLogs_unknownActionIsBadRequest() throws Exception {
        mockMvc.perform(get(BASE).param("action", "HACKED"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void getLogs_invalidPagingFromServiceIsBadRequest() throws Exception {
        when(service.getLogs(NO_FILTER, 1, 500)).thenThrow(new AppException(ErrorCode.INVALID_REQUEST));

        mockMvc.perform(get(BASE).param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.getCode()));
    }
}
