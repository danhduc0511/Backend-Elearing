package vn.elearning.backend_elearing.payments.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.payments.config.SepayProperties;
import vn.elearning.backend_elearing.payments.dto.response.CreatePaymentOrderResult;
import vn.elearning.backend_elearing.payments.dto.response.PaymentOrderResponse;
import vn.elearning.backend_elearing.payments.entity.PaymentOrder;
import vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus;
import vn.elearning.backend_elearing.payments.repository.PaymentOrderRepository;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class PaymentOrderServiceImplTest {

    private static final long STUDENT_ID = 21L;
    private static final long COURSE_ID = 10L;
    private static final Instant NOW = Instant.parse("2026-12-21T09:00:00Z");

    private PaymentOrderRepository orderRepository;
    private CourseRepository courseRepository;
    private EnrollmentRepository enrollmentRepository;
    private UserRepository userRepository;
    private PaymentOrderServiceImpl service;
    private Course course;
    private User student;

    @BeforeEach
    void setUp() {
        orderRepository = mock(PaymentOrderRepository.class);
        courseRepository = mock(CourseRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        userRepository = mock(UserRepository.class);
        SepayProperties sepay = new SepayProperties("key", "0123456789", "MBBank", "NGUYEN VAN A",
                null, null, Duration.ofMinutes(15));
        service = new PaymentOrderServiceImpl(orderRepository, courseRepository, enrollmentRepository,
                userRepository, sepay, Clock.fixed(NOW, ZoneOffset.UTC));

        student = User.builder().id(STUDENT_ID).fullName("Lê Thu Hà").build();
        course = Course.builder().id(COURSE_ID).title("Lập trình Java OOP").slug("demo-java-oop")
                .courseStaus(CourseStaus.PUBLISHED).price(new BigDecimal("499000.00")).build();
        when(userRepository.findById(STUDENT_ID)).thenReturn(Optional.of(student));
        when(courseRepository.findById(COURSE_ID)).thenReturn(Optional.of(course));
        when(orderRepository.findByUserAndCourseAndStatus(STUDENT_ID, COURSE_ID, PaymentOrderStatus.PENDING))
                .thenReturn(Optional.empty());
        when(orderRepository.save(any(PaymentOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    // ---------- tạo đơn ----------

    @Test
    void createOrder_newPendingOrderWithQrAndWholeVndAmount() {
        CreatePaymentOrderResult result = service.createOrder(STUDENT_ID, COURSE_ID);

        assertThat(result.created()).isTrue();
        PaymentOrderResponse order = result.order();
        assertThat(order.code()).matches("EDU[A-HJ-NP-Z2-9]{8}");
        assertThat(order.status()).isEqualTo(PaymentOrderStatus.PENDING);
        assertThat(order.amount()).isEqualByComparingTo("499000");
        assertThat(order.amount().scale()).isZero();
        assertThat(order.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        assertThat(order.transferContent()).isEqualTo(order.code());
        assertThat(order.bank()).isEqualTo(new PaymentOrderResponse.Bank("MBBank", "0123456789", "NGUYEN VAN A"));
        assertThat(order.qrUrl()).isEqualTo("https://qr.sepay.vn/img?acc=0123456789&bank=MBBank&amount=499000&des=" + order.code());
        assertThat(order.courseSlug()).isEqualTo("demo-java-oop");
    }

    @Test
    void createOrder_fractionalPriceIsRoundedUpNeverUndercharged() {
        course.setPrice(new BigDecimal("499000.40"));

        PaymentOrderResponse order = service.createOrder(STUDENT_ID, COURSE_ID).order();

        assertThat(order.amount()).isEqualByComparingTo("499001");
    }

    @Test
    void createOrder_returnsExistingPendingOrderWhileStillValid() {
        PaymentOrder existing = pendingOrder("EDUAAAA2222", NOW.plusSeconds(60));
        when(orderRepository.findByUserAndCourseAndStatus(STUDENT_ID, COURSE_ID, PaymentOrderStatus.PENDING))
                .thenReturn(Optional.of(existing));

        CreatePaymentOrderResult result = service.createOrder(STUDENT_ID, COURSE_ID);

        assertThat(result.created()).isFalse();
        assertThat(result.order().code()).isEqualTo("EDUAAAA2222");
        verify(orderRepository, never()).save(any());
    }

    @Test
    void createOrder_expiresOldPendingOrderThenCreatesNewOne() {
        PaymentOrder old = pendingOrder("EDUAAAA2222", NOW);
        when(orderRepository.findByUserAndCourseAndStatus(STUDENT_ID, COURSE_ID, PaymentOrderStatus.PENDING))
                .thenReturn(Optional.of(old));

        CreatePaymentOrderResult result = service.createOrder(STUDENT_ID, COURSE_ID);

        assertThat(old.getStatus()).isEqualTo(PaymentOrderStatus.EXPIRED);
        assertThat(result.created()).isTrue();
        assertThat(result.order().code()).isNotEqualTo("EDUAAAA2222");
        verify(orderRepository).saveAndFlush(old);
        verify(orderRepository).save(any(PaymentOrder.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00"})
    void createOrder_freeCourse_rejected(String price) {
        course.setPrice(new BigDecimal(price));

        assertError(() -> service.createOrder(STUDENT_ID, COURSE_ID), ErrorCode.PAYMENT_COURSE_FREE);
        verify(orderRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = CourseStaus.class, names = {"DRAFT", "PENDING", "UNPUBLISHED"})
    void createOrder_unpublishedCourse_rejected(CourseStaus status) {
        course.setCourseStaus(status);

        assertError(() -> service.createOrder(STUDENT_ID, COURSE_ID), ErrorCode.COURSE_NOT_PUBLISHED);
    }

    @Test
    void createOrder_alreadyEnrolled_rejected() {
        when(enrollmentRepository.existsByUserIdAndCourseId(STUDENT_ID, COURSE_ID)).thenReturn(true);

        assertError(() -> service.createOrder(STUDENT_ID, COURSE_ID), ErrorCode.ALREADY_ENROLLED);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void createOrder_missingCourse_rejected() {
        when(courseRepository.findById(COURSE_ID)).thenReturn(Optional.empty());

        assertError(() -> service.createOrder(STUDENT_ID, COURSE_ID), ErrorCode.COURSE_NOT_FOUND);
    }

    @Test
    void createOrder_concurrentDoubleClick_uniqueViolationReachesController() {
        when(orderRepository.save(any(PaymentOrder.class)))
                .thenThrow(new DataIntegrityViolationException("uq_payment_orders_pending"));

        // Controller bắt lỗi này và gọi lại trong transaction mới
        assertThatThrownBy(() -> service.createOrder(STUDENT_ID, COURSE_ID))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- xem đơn ----------

    @Test
    void getOrder_ownPendingOrder_hasQr() {
        when(orderRepository.findByCode("EDUAAAA2222")).thenReturn(Optional.of(pendingOrder("EDUAAAA2222", NOW.plusSeconds(60))));

        PaymentOrderResponse order = service.getOrder(STUDENT_ID, " eduaaaa2222 ");

        assertThat(order.status()).isEqualTo(PaymentOrderStatus.PENDING);
        assertThat(order.qrUrl()).isNotNull();
    }

    @Test
    void getOrder_pastExpiry_markedExpiredWithoutQr() {
        PaymentOrder order = pendingOrder("EDUAAAA2222", NOW);
        when(orderRepository.findByCode("EDUAAAA2222")).thenReturn(Optional.of(order));

        PaymentOrderResponse response = service.getOrder(STUDENT_ID, "EDUAAAA2222");

        assertThat(response.status()).isEqualTo(PaymentOrderStatus.EXPIRED);
        assertThat(response.bank()).isNull();
        assertThat(response.qrUrl()).isNull();
        assertThat(response.transferContent()).isNull();
        verify(orderRepository).save(order);
    }

    @Test
    void getOrder_paidOrderStaysPaid() {
        PaymentOrder order = pendingOrder("EDUAAAA2222", NOW.minusSeconds(600));
        order.setStatus(PaymentOrderStatus.PAID);
        order.setPaidAt(NOW.minusSeconds(900));
        when(orderRepository.findByCode("EDUAAAA2222")).thenReturn(Optional.of(order));

        PaymentOrderResponse response = service.getOrder(STUDENT_ID, "EDUAAAA2222");

        assertThat(response.status()).isEqualTo(PaymentOrderStatus.PAID);
        assertThat(response.paidAt()).isEqualTo(NOW.minusSeconds(900));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void getOrder_paidThroughAnotherOrder_reportsEnrolled() {
        PaymentOrder closed = PaymentOrder.builder().id(5L).code("EDUAAAA2222").user(student).course(course)
                .amount(new BigDecimal("499000.00")).status(PaymentOrderStatus.CANCELLED)
                .expiresAt(NOW.plusSeconds(60)).build();
        when(orderRepository.findByCode("EDUAAAA2222")).thenReturn(Optional.of(closed));
        assertThat(service.getOrder(STUDENT_ID, "EDUAAAA2222").enrolled()).isFalse();

        when(enrollmentRepository.existsByUserIdAndCourseId(STUDENT_ID, COURSE_ID)).thenReturn(true);
        PaymentOrderResponse response = service.getOrder(STUDENT_ID, "EDUAAAA2222");

        assertThat(response.enrolled()).isTrue();
        assertThat(response.status()).isEqualTo(PaymentOrderStatus.CANCELLED);
        assertThat(response.qrUrl()).isNull();
    }

    @Test
    void getOrder_someoneElsesOrder_notFound() {
        PaymentOrder order = pendingOrder("EDUAAAA2222", NOW.plusSeconds(60));
        order.setUser(User.builder().id(99L).build());
        when(orderRepository.findByCode("EDUAAAA2222")).thenReturn(Optional.of(order));

        assertError(() -> service.getOrder(STUDENT_ID, "EDUAAAA2222"), ErrorCode.PAYMENT_ORDER_NOT_FOUND);
    }

    @Test
    void getOrder_unknownCode_notFound() {
        when(orderRepository.findByCode(anyString())).thenReturn(Optional.empty());

        assertError(() -> service.getOrder(STUDENT_ID, "EDUXXXX"), ErrorCode.PAYMENT_ORDER_NOT_FOUND);
    }

    // ---------- hủy đơn ----------

    @Test
    void cancelOrder_pendingOrder_cancelled() {
        PaymentOrder order = pendingOrder("EDUAAAA2222", NOW.plusSeconds(60));
        when(orderRepository.findByCode("EDUAAAA2222")).thenReturn(Optional.of(order));

        PaymentOrderResponse response = service.cancelOrder(STUDENT_ID, "EDUAAAA2222");

        assertThat(response.status()).isEqualTo(PaymentOrderStatus.CANCELLED);
        assertThat(response.qrUrl()).isNull();
        verify(orderRepository).save(order);
    }

    @Test
    void cancelOrder_expiredOrder_conflict() {
        when(orderRepository.findByCode("EDUAAAA2222")).thenReturn(Optional.of(pendingOrder("EDUAAAA2222", NOW)));

        assertError(() -> service.cancelOrder(STUDENT_ID, "EDUAAAA2222"), ErrorCode.PAYMENT_ORDER_NOT_PENDING);
    }

    @Test
    void cancelOrder_paidOrder_conflict() {
        PaymentOrder order = pendingOrder("EDUAAAA2222", NOW.plusSeconds(60));
        order.setStatus(PaymentOrderStatus.PAID);
        when(orderRepository.findByCode("EDUAAAA2222")).thenReturn(Optional.of(order));

        assertError(() -> service.cancelOrder(STUDENT_ID, "EDUAAAA2222"), ErrorCode.PAYMENT_ORDER_NOT_PENDING);
        assertThat(order.getStatus()).isEqualTo(PaymentOrderStatus.PAID);
    }

    private PaymentOrder pendingOrder(String code, Instant expiresAt) {
        PaymentOrder order = PaymentOrder.builder().id(1L).code(code).user(student).course(course)
                .amount(new BigDecimal("499000.00")).status(PaymentOrderStatus.PENDING).expiresAt(expiresAt).build();
        order.setCreatedAt(expiresAt.minus(Duration.ofMinutes(15)));
        return order;
    }

    private static void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(expected);
    }
}
