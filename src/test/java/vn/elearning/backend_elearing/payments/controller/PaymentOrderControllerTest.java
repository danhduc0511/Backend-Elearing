package vn.elearning.backend_elearing.payments.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.payments.dto.response.CreatePaymentOrderResult;
import vn.elearning.backend_elearing.payments.dto.response.PaymentOrderResponse;
import vn.elearning.backend_elearing.payments.dto.response.PaymentHistoryItemResponse;
import vn.elearning.backend_elearing.payments.dto.response.PaymentOrderCountsResponse;
import vn.elearning.backend_elearing.payments.enums.PaymentHistoryFilter;
import vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus;
import vn.elearning.backend_elearing.payments.service.PaymentOrderService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentOrderControllerTest {

    private static final long USER_ID = 21L;

    private PaymentOrderService service;
    private MockMvc mockMvc;

    private final PaymentOrderResponse pending = new PaymentOrderResponse("EDU7K2Q9XPA", 10L, "Lập trình Java OOP",
            "demo-java-oop", new BigDecimal("499000"), PaymentOrderStatus.PENDING, false,
            new PaymentOrderResponse.Bank("MBBank", "0123456789", "NGUYEN VAN A"), "EDU7K2Q9XPA",
            "https://qr.sepay.vn/img?acc=0123456789&bank=MBBank&amount=499000&des=EDU7K2Q9XPA",
            Instant.parse("2026-12-21T09:15:00Z"), null, null, Instant.parse("2026-12-21T09:00:00Z"));

    @BeforeEach
    void setUp() {
        service = mock(PaymentOrderService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new PaymentOrderController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS512").subject(String.valueOf(USER_ID)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void create_newOrder_returns201WithQr() throws Exception {
        when(service.createOrder(USER_ID, 10L)).thenReturn(new CreatePaymentOrderResult(pending, true));

        mockMvc.perform(post("/api/v1/payments/orders").contentType(MediaType.APPLICATION_JSON).content("{\"courseId\":10}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.data.code").value("EDU7K2Q9XPA"))
                .andExpect(jsonPath("$.data.amount").value(499000))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.bank.accountNumber").value("0123456789"))
                .andExpect(jsonPath("$.data.qrUrl").value(pending.qrUrl()));
    }

    @Test
    void create_existingPendingOrder_returns200() throws Exception {
        when(service.createOrder(USER_ID, 10L)).thenReturn(new CreatePaymentOrderResult(pending, false));

        mockMvc.perform(post("/api/v1/payments/orders").contentType(MediaType.APPLICATION_JSON).content("{\"courseId\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.code").value("EDU7K2Q9XPA"));
    }

    @Test
    void create_concurrentDoubleClick_retriesAndReturnsPendingOrder() throws Exception {
        when(service.createOrder(USER_ID, 10L))
                .thenThrow(new DataIntegrityViolationException("uq_payment_orders_pending"))
                .thenReturn(new CreatePaymentOrderResult(pending, false));

        mockMvc.perform(post("/api/v1/payments/orders").contentType(MediaType.APPLICATION_JSON).content("{\"courseId\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value("EDU7K2Q9XPA"));
        verify(service, times(2)).createOrder(USER_ID, 10L);
    }

    @Test
    void create_missingCourseId_returns400WithoutCallingService() throws Exception {
        mockMvc.perform(post("/api/v1/payments/orders").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void create_freeCourse_returns400() throws Exception {
        when(service.createOrder(USER_ID, 10L)).thenThrow(new AppException(ErrorCode.PAYMENT_COURSE_FREE));

        mockMvc.perform(post("/api/v1/payments/orders").contentType(MediaType.APPLICATION_JSON).content("{\"courseId\":10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(9602));
    }

    @Test
    void get_returnsOrderOfCaller() throws Exception {
        when(service.getOrder(USER_ID, "EDU7K2Q9XPA")).thenReturn(pending);

        mockMvc.perform(get("/api/v1/payments/orders/EDU7K2Q9XPA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    void get_unknownOrder_returns404() throws Exception {
        when(service.getOrder(USER_ID, "EDUNOPE")).thenThrow(new AppException(ErrorCode.PAYMENT_ORDER_NOT_FOUND));

        mockMvc.perform(get("/api/v1/payments/orders/EDUNOPE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(9600));
    }

    @Test
    void cancel_notPending_returns409() throws Exception {
        when(service.cancelOrder(USER_ID, "EDU7K2Q9XPA")).thenThrow(new AppException(ErrorCode.PAYMENT_ORDER_NOT_PENDING));

        mockMvc.perform(post("/api/v1/payments/orders/EDU7K2Q9XPA/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(9603));
    }

    // ---------- lịch sử thanh toán ----------

    @Test
    void history_defaultsToAllFirstPageOfTen() throws Exception {
        PaymentHistoryItemResponse item = new PaymentHistoryItemResponse("EDUM4T8WHRC", 10L, "Lập trình Java OOP",
                new BigDecimal("499000"), PaymentOrderStatus.EXPIRED, true,
                Instant.parse("2026-12-21T09:15:00Z"), null, Instant.parse("2026-12-21T09:00:00Z"));
        when(service.getMyOrders(USER_ID, PaymentHistoryFilter.ALL, 1, 10))
                .thenReturn(new PageResponse<>(List.of(item), 1, 10, 1, 1));

        mockMvc.perform(get("/api/v1/payments/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].code").value("EDUM4T8WHRC"))
                .andExpect(jsonPath("$.data.content[0].status").value("EXPIRED"))
                .andExpect(jsonPath("$.data.content[0].canRetry").value(true));
    }

    @Test
    void history_passesFilterAndPaging() throws Exception {
        mockMvc.perform(get("/api/v1/payments/orders?filter=FAILED&page=2&size=50")).andExpect(status().isOk());

        verify(service).getMyOrders(USER_ID, PaymentHistoryFilter.FAILED, 2, 50);
    }

    @ParameterizedTest
    @ValueSource(strings = {"filter=EXPIRED", "page=0", "size=0", "size=51", "page=abc"})
    void history_invalidParams_return400WithoutCallingService(String query) throws Exception {
        mockMvc.perform(get("/api/v1/payments/orders?" + query)).andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void counts_isNotTreatedAsOrderCode() throws Exception {
        when(service.countMyOrders(USER_ID)).thenReturn(new PaymentOrderCountsResponse(6, 3, 1, 2));

        mockMvc.perform(get("/api/v1/payments/orders/counts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.all").value(6))
                .andExpect(jsonPath("$.data.failed").value(2));
        verify(service, never()).getOrder(anyLong(), anyString());
    }
}
