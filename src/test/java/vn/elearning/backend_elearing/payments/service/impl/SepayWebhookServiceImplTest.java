package vn.elearning.backend_elearing.payments.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.service.EnrollService;
import vn.elearning.backend_elearing.payments.config.SepayProperties;
import vn.elearning.backend_elearing.payments.dto.request.SepayWebhookRequest;
import vn.elearning.backend_elearing.payments.entity.PaymentOrder;
import vn.elearning.backend_elearing.payments.entity.PaymentTransaction;
import vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus;
import vn.elearning.backend_elearing.payments.enums.PaymentProvider;
import vn.elearning.backend_elearing.payments.enums.PaymentTransactionResult;
import vn.elearning.backend_elearing.payments.repository.PaymentOrderRepository;
import vn.elearning.backend_elearing.payments.repository.PaymentTransactionRepository;
import vn.elearning.backend_elearing.user.entity.User;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class SepayWebhookServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-21T09:05:00Z");
    private static final String CODE = "EDU7K2Q9XPA";

    private PaymentOrderRepository orderRepository;
    private PaymentTransactionRepository transactionRepository;
    private EnrollmentRepository enrollmentRepository;
    private EnrollService enrollService;
    private SepayWebhookServiceImpl service;
    private PaymentOrder order;

    @BeforeEach
    void setUp() {
        orderRepository = mock(PaymentOrderRepository.class);
        transactionRepository = mock(PaymentTransactionRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        enrollService = mock(EnrollService.class);
        service = newService("secret-key");

        User student = User.builder().id(21L).build();
        Course course = Course.builder().id(85L).title("Lập trình đa luồng Java").build();
        order = PaymentOrder.builder().id(1L).code(CODE).user(student).course(course)
                .amount(new BigDecimal("499000.00")).status(PaymentOrderStatus.PENDING)
                .expiresAt(NOW.plusSeconds(600)).build();
        when(orderRepository.findByCodeForUpdate(CODE)).thenReturn(Optional.of(order));
        when(transactionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private SepayWebhookServiceImpl newService(String apiKey) {
        SepayProperties sepay = new SepayProperties(apiKey, "0123456789", "MBBank", "NGUYEN VAN A",
                null, null, Duration.ofMinutes(15));
        return new SepayWebhookServiceImpl(orderRepository, transactionRepository, enrollmentRepository,
                enrollService, sepay, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static SepayWebhookRequest incoming(long id, String content, String amount) {
        return new SepayWebhookRequest(id, "MBBank", "2026-12-21 16:05:12", "0123456789", null, content,
                "in", new BigDecimal(amount), new BigDecimal("19077000"), null, "FT26355123456", "");
    }

    private PaymentTransaction savedTransaction() {
        ArgumentCaptor<PaymentTransaction> captor = ArgumentCaptor.forClass(PaymentTransaction.class);
        verify(transactionRepository).save(captor.capture());
        return captor.getValue();
    }

    // ---------- xác thực ----------

    @Test
    void isAuthorized_acceptsExactKeyWithAnyCaseScheme() {
        assertThat(service.isAuthorized("Apikey secret-key")).isTrue();
        assertThat(service.isAuthorized("apikey  secret-key ")).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "Apikey wrong", "Bearer secret-key", "secret-key", "Apikey ", "Apikey secret-key2"})
    void isAuthorized_rejectsMissingOrWrongKey(String header) {
        assertThat(service.isAuthorized(header)).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void isAuthorized_rejectsEverythingWhenKeyNotConfigured(String key) {
        assertThat(newService(key).isAuthorized("Apikey ")).isFalse();
        assertThat(newService(key).isAuthorized("Apikey null")).isFalse();
    }

    // ---------- khớp đơn ----------

    @Test
    void matchingCodeAndAmount_marksPaidAndEnrollsWithOrderAmount() {
        PaymentTransactionResult result = service.handle(
                incoming(92704, "NGUYEN VAN A chuyen tien " + CODE, "499000"), "{\"id\":92704}");

        assertThat(result).isEqualTo(PaymentTransactionResult.MATCHED);
        assertThat(order.getStatus()).isEqualTo(PaymentOrderStatus.PAID);
        assertThat(order.getPaidAt()).isEqualTo(NOW);
        verify(enrollService).enrollPaid(order.getUser(), order.getCourse(), order.getAmount());
        PaymentTransaction saved = savedTransaction();
        assertThat(saved.getResult()).isEqualTo(PaymentTransactionResult.MATCHED);
        assertThat(saved.getOrder()).isSameAs(order);
        assertThat(order.getTransaction()).isSameAs(saved);
        assertThat(saved.getProvider()).isEqualTo(PaymentProvider.SEPAY);
        assertThat(saved.getProviderTransactionId()).isEqualTo("92704");
        assertThat(saved.getReason()).isNull();
        assertThat(saved.getTransactionDate()).isEqualTo(LocalDateTime.of(2026, 12, 21, 16, 5, 12));
        assertThat(saved.getRawPayload()).isEqualTo("{\"id\":92704}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"499000", "499000.00", "499000.0", "500000"})
    void amountComparedByValueNotScale(String amount) {
        assertThat(service.handle(incoming(1, CODE, amount), "{}")).isEqualTo(PaymentTransactionResult.MATCHED);
    }

    @Test
    void codeFoundCaseInsensitivelyInsideContent() {
        assertThat(service.handle(incoming(1, "ck khoa hoc edu7k2q9xpa cam on", "499000"), "{}"))
                .isEqualTo(PaymentTransactionResult.MATCHED);
        verify(orderRepository).findByCodeForUpdate(CODE);
    }

    @Test
    void codeFieldFromSepayTakesPriority() {
        SepayWebhookRequest request = new SepayWebhookRequest(1L, "MBBank", null, null, CODE, "noi dung khac",
                "in", new BigDecimal("499000"), null, null, null, null);

        assertThat(service.handle(request, "{}")).isEqualTo(PaymentTransactionResult.MATCHED);
    }

    @Test
    void expiredOrderPaidLate_stillGrantsAccess() {
        order.setStatus(PaymentOrderStatus.EXPIRED);
        order.setExpiresAt(NOW.minusSeconds(3600));

        assertThat(service.handle(incoming(1, CODE, "499000"), "{}")).isEqualTo(PaymentTransactionResult.MATCHED);
        assertThat(order.getStatus()).isEqualTo(PaymentOrderStatus.PAID);
        verify(enrollService).enrollPaid(any(), any(), any());
    }

    @Test
    void latePaymentForOldCode_closesNewerPendingOrderBeforeEnrolling() {
        order.setStatus(PaymentOrderStatus.EXPIRED);

        service.handle(incoming(1, CODE, "499000"), "{}");

        var inOrder = inOrder(orderRepository, enrollmentRepository, enrollService);
        inOrder.verify(orderRepository).cancelOtherPendingOrders(21L, 85L, 1L, NOW);
        inOrder.verify(enrollmentRepository).existsByUserIdAndCourseId(21L, 85L);
        inOrder.verify(enrollService).enrollPaid(any(), any(), any());
    }

    // ---------- không cấp quyền ----------

    @Test
    void amountLow_unmatchedAndOrderStaysPending() {
        assertUnmatched(incoming(1, CODE, "498999.99"), "AMOUNT_LOW");
        verify(orderRepository, never()).cancelOtherPendingOrders(any(), any(), any(), any());
        assertThat(order.getStatus()).isEqualTo(PaymentOrderStatus.PENDING);
    }

    @Test
    void noCodeInContent_unmatched() {
        assertUnmatched(incoming(1, "chuyen tien hoc phi", "499000"), "NO_CODE");
        verify(orderRepository, never()).findByCodeForUpdate(anyString());
    }

    @Test
    void unknownCode_unmatched() {
        when(orderRepository.findByCodeForUpdate("EDUAAAAAAAA")).thenReturn(Optional.empty());

        assertUnmatched(incoming(1, "EDUAAAAAAAA", "499000"), "ORDER_NOT_FOUND");
    }

    @Test
    void cancelledOrder_unmatched() {
        order.setStatus(PaymentOrderStatus.CANCELLED);

        assertUnmatched(incoming(1, CODE, "499000"), "ORDER_CANCELLED");
        assertThat(order.getStatus()).isEqualTo(PaymentOrderStatus.CANCELLED);
    }

    @Test
    void secondTransferForPaidOrder_unmatchedForManualRefund() {
        order.setStatus(PaymentOrderStatus.PAID);
        order.setPaidAt(NOW.minusSeconds(60));
        PaymentTransaction first = PaymentTransaction.builder().providerTransactionId("111").build();
        order.setTransaction(first);

        assertUnmatched(incoming(222, CODE, "499000"), "ORDER_PAID");
        assertThat(order.getTransaction()).isSameAs(first);
    }

    @Test
    void alreadyEnrolled_unmatched() {
        when(enrollmentRepository.existsByUserIdAndCourseId(21L, 85L)).thenReturn(true);

        assertUnmatched(incoming(1, CODE, "499000"), "ALREADY_ENROLLED");
        assertThat(order.getStatus()).isEqualTo(PaymentOrderStatus.PENDING);
    }

    @Test
    void outgoingTransfer_ignored() {
        SepayWebhookRequest out = new SepayWebhookRequest(1L, "MBBank", null, null, null, CODE,
                "out", new BigDecimal("499000"), null, null, null, null);

        assertThat(service.handle(out, "{}")).isEqualTo(PaymentTransactionResult.IGNORED);
        assertThat(savedTransaction().getResult()).isEqualTo(PaymentTransactionResult.IGNORED);
        verifyNoInteractions(orderRepository, enrollService);
    }

    // ---------- chống trùng ----------

    @Test
    void sameTransactionSentAgain_skippedWithoutSaving() {
        when(transactionRepository.existsByProviderAndProviderTransactionId(PaymentProvider.SEPAY, "92704")).thenReturn(true);

        assertThat(service.handle(incoming(92704, CODE, "499000"), "{}")).isNull();
        verify(transactionRepository, never()).save(any());
        verifyNoInteractions(orderRepository, enrollService);
    }

    @ParameterizedTest
    @EnumSource(value = PaymentOrderStatus.class, names = {"PAID", "CANCELLED"})
    void neverEnrollsTwiceForClosedOrders(PaymentOrderStatus status) {
        order.setStatus(status);

        service.handle(incoming(1, CODE, "499000"), "{}");

        verifyNoInteractions(enrollService);
    }

    @Test
    void missingIdOrAmount_invalidRequest() {
        SepayWebhookRequest noId = new SepayWebhookRequest(null, null, null, null, null, CODE, "in",
                new BigDecimal("1"), null, null, null, null);
        SepayWebhookRequest noAmount = new SepayWebhookRequest(1L, null, null, null, null, CODE, "in",
                null, null, null, null, null);

        for (SepayWebhookRequest request : new SepayWebhookRequest[]{noId, noAmount, null}) {
            assertThatThrownBy(() -> service.handle(request, "{}")).isInstanceOf(AppException.class)
                    .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.INVALID_REQUEST);
        }
    }

    private void assertUnmatched(SepayWebhookRequest request, String reason) {
        assertThat(service.handle(request, "{}")).isEqualTo(PaymentTransactionResult.UNMATCHED);
        PaymentTransaction saved = savedTransaction();
        assertThat(saved.getResult()).isEqualTo(PaymentTransactionResult.UNMATCHED);
        assertThat(saved.getReason()).isEqualTo(reason);
        verifyNoInteractions(enrollService);
    }
}
