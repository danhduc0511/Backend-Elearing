package vn.elearning.backend_elearing.payments.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.payments.dto.request.SepayWebhookRequest;
import vn.elearning.backend_elearing.payments.enums.PaymentTransactionResult;
import vn.elearning.backend_elearing.payments.service.SepayWebhookService;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SepayWebhookControllerTest {

    private static final String BODY = """
            {"id":92704,"gateway":"MBBank","transactionDate":"2026-12-21 16:05:12","accountNumber":"0123456789",
             "code":null,"content":"NGUYEN VAN A chuyen tien EDU7K2Q9XPA","transferType":"in",
             "transferAmount":499000.10,"accumulated":19077000,"subAccount":null,"referenceCode":"FT26355123456",
             "description":"","newFieldFromSepay":1}
            """;

    private SepayWebhookService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(SepayWebhookService.class);
        when(service.isAuthorized("Apikey good")).thenReturn(true);
        mockMvc = MockMvcBuilders.standaloneSetup(new SepayWebhookController(service, JsonMapper.builder().build()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void validKey_passesParsedPayloadAndRawBody_returnsSuccess() throws Exception {
        when(service.handle(any(), anyString())).thenReturn(PaymentTransactionResult.MATCHED);

        mockMvc.perform(post("/api/v1/payments/sepay/webhook").header("Authorization", "Apikey good")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        ArgumentCaptor<SepayWebhookRequest> captor = ArgumentCaptor.forClass(SepayWebhookRequest.class);
        verify(service).handle(captor.capture(), eq(BODY));
        SepayWebhookRequest request = captor.getValue();
        assertThat(request.id()).isEqualTo(92704L);
        assertThat(request.transferType()).isEqualTo("in");
        // BigDecimal giữ đúng phần lẻ, không qua double
        assertThat(request.transferAmount()).isEqualByComparingTo(new BigDecimal("499000.10"));
    }

    @Test
    void unmatchedTransfer_stillReturnsSuccessSoSepayDoesNotRetry() throws Exception {
        when(service.handle(any(), anyString())).thenReturn(PaymentTransactionResult.UNMATCHED);

        mockMvc.perform(post("/api/v1/payments/sepay/webhook").header("Authorization", "Apikey good")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void concurrentDuplicate_uniqueViolationSwallowed() throws Exception {
        when(service.handle(any(), anyString())).thenThrow(new DataIntegrityViolationException("uq_payment_transactions_provider"));

        mockMvc.perform(post("/api/v1/payments/sepay/webhook").header("Authorization", "Apikey good")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void wrongOrMissingKey_returns401WithoutProcessing() throws Exception {
        mockMvc.perform(post("/api/v1/payments/sepay/webhook").header("Authorization", "Apikey bad")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(9604));
        mockMvc.perform(post("/api/v1/payments/sepay/webhook")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());

        verify(service, never()).handle(any(), anyString());
    }

    @Test
    void malformedJson_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/payments/sepay/webhook").header("Authorization", "Apikey good")
                        .contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1002));

        verify(service, never()).handle(any(), anyString());
    }
}
