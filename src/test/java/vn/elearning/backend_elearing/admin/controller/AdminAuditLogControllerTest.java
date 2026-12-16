package vn.elearning.backend_elearing.admin.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.audit.dto.AuditLogQuery;
import vn.elearning.backend_elearing.audit.dto.AuditLogResponse;
import vn.elearning.backend_elearing.audit.enums.AuditAction;
import vn.elearning.backend_elearing.audit.enums.AuditTargetType;
import vn.elearning.backend_elearing.audit.service.AuditLogService;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminAuditLogControllerTest {

    private static final String BASE = "/api/v1/admin/audit-logs";
    private static final AuditLogQuery NO_FILTER = new AuditLogQuery(null, null, null, null, null, null, null);

    private AuditLogService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(AuditLogService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminAuditLogController(service))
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
