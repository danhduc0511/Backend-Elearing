package vn.elearning.backend_elearing.payments.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.enums.CourseStaus;
import vn.elearning.backend_elearing.course.repository.CourseRepository;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.payments.config.SepayProperties;
import vn.elearning.backend_elearing.payments.dto.response.CreatePaymentOrderResult;
import vn.elearning.backend_elearing.payments.dto.response.PaymentHistoryItemResponse;
import vn.elearning.backend_elearing.payments.dto.response.PaymentOrderCountsResponse;
import vn.elearning.backend_elearing.payments.dto.response.PaymentOrderResponse;
import vn.elearning.backend_elearing.payments.entity.PaymentOrder;
import vn.elearning.backend_elearing.payments.entity.SepayTransaction;
import vn.elearning.backend_elearing.payments.enums.PaymentHistoryFilter;
import vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus;
import vn.elearning.backend_elearing.payments.repository.PaymentOrderRepository;
import vn.elearning.backend_elearing.payments.repository.SepayTransactionRepository;
import vn.elearning.backend_elearing.payments.service.PaymentOrderService;
import vn.elearning.backend_elearing.user.entity.User;
import vn.elearning.backend_elearing.user.repository.UserRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PaymentOrderServiceImpl implements PaymentOrderService {

    // Bỏ 0/O, 1/I để học viên không gõ nhầm khi chuyển khoản tay
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;
    private static final int CODE_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PaymentOrderRepository orderRepository;
    private final SepayTransactionRepository transactionRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository;
    private final SepayProperties sepay;
    private final Clock clock;

    @Override
    @Transactional
    public CreatePaymentOrderResult createOrder(Long userId, Long courseId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new AppException(ErrorCode.COURSE_NOT_FOUND));
        if (course.getCourseStaus() != CourseStaus.PUBLISHED) {
            throw new AppException(ErrorCode.COURSE_NOT_PUBLISHED);
        }
        if (course.getPrice() == null || course.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new AppException(ErrorCode.PAYMENT_COURSE_FREE);
        }
        if (enrollmentRepository.existsByUserIdAndCourseId(userId, courseId)) {
            throw new AppException(ErrorCode.ALREADY_ENROLLED);
        }

        Instant now = clock.instant();
        Optional<PaymentOrder> pending = orderRepository
                .findByUserAndCourseAndStatus(userId, courseId, PaymentOrderStatus.PENDING);
        if (pending.isPresent()) {
            PaymentOrder order = pending.get();
            if (now.isBefore(order.getExpiresAt())) {
                return new CreatePaymentOrderResult(toResponse(order, false), false);
            }
            // Đơn cũ quá hạn: đóng lại để index "1 đơn PENDING / người / khóa" nhận đơn mới.
            // Phải flush: UPDATE này cần chạy trước INSERT đơn mới, nếu không sẽ vướng index đó
            order.setStatus(PaymentOrderStatus.EXPIRED);
            orderRepository.saveAndFlush(order);
        }

        PaymentOrder order = PaymentOrder.builder()
                .code(newCode())
                .user(user)
                .course(course)
                .amount(wholeVnd(course.getPrice()))
                .status(PaymentOrderStatus.PENDING)
                .expiresAt(now.plus(sepay.orderTtl()))
                .build();
        // Hai lần bấm cùng lúc: index "1 đơn PENDING" ném DataIntegrityViolationException,
        // controller gọi lại trong transaction mới để trả đơn request kia vừa tạo
        orderRepository.save(order);
        return new CreatePaymentOrderResult(toResponse(order, false), true);
    }

    @Override
    @Transactional
    public PaymentOrderResponse getOrder(Long userId, String code) {
        PaymentOrder order = findOwnOrder(userId, code);
        expireIfDue(order);
        return toResponse(order, enrollmentRepository.existsByUserIdAndCourseId(userId, order.getCourse().getId()));
    }

    @Override
    @Transactional
    public PaymentOrderResponse cancelOrder(Long userId, String code) {
        PaymentOrder order = findOwnOrder(userId, code);
        expireIfDue(order);
        if (order.getStatus() != PaymentOrderStatus.PENDING) {
            throw new AppException(ErrorCode.PAYMENT_ORDER_NOT_PENDING);
        }
        order.setStatus(PaymentOrderStatus.CANCELLED);
        orderRepository.save(order);
        return toResponse(order, enrollmentRepository.existsByUserIdAndCourseId(userId, order.getCourse().getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PaymentHistoryItemResponse> getMyOrders(Long userId, PaymentHistoryFilter filter, int page, int size) {
        Instant now = clock.instant();
        Page<PaymentOrder> orders = orderRepository
                .findHistory(userId, filter.name(), now, PageRequest.of(page - 1, size));

        // Chỉ khóa có đơn hết hạn mới cần xét mua lại; tính cho cả trang, không query từng dòng
        Set<Long> retryCourseIds = orders.stream()
                .filter(order -> statusAt(order, now) == PaymentOrderStatus.EXPIRED && isOnSale(order.getCourse()))
                .map(order -> order.getCourse().getId())
                .collect(Collectors.toSet());
        Set<Long> enrolledCourseIds = retryCourseIds.isEmpty() ? Set.of()
                : Set.copyOf(enrollmentRepository.findEnrolledCourseIds(userId, retryCourseIds));
        Set<Long> latestOrderIds = retryCourseIds.isEmpty() ? Set.of()
                : Set.copyOf(orderRepository.findLatestIdsByCourse(userId, retryCourseIds));

        List<PaymentHistoryItemResponse> items = orders.stream().map(order -> {
            Course course = order.getCourse();
            PaymentOrderStatus status = statusAt(order, now);
            boolean canRetry = status == PaymentOrderStatus.EXPIRED
                    && retryCourseIds.contains(course.getId())
                    && !enrolledCourseIds.contains(course.getId())
                    && latestOrderIds.contains(order.getId());
            return new PaymentHistoryItemResponse(order.getCode(), course.getId(), course.getTitle(),
                    wholeVnd(order.getAmount()), status, canRetry,
                    order.getExpiresAt(), order.getPaidAt(), order.getCreatedAt());
        }).toList();
        return PageResponse.from(orders, items);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentOrderCountsResponse countMyOrders(Long userId) {
        return orderRepository.countHistory(userId, clock.instant());
    }

    private static boolean isOnSale(Course course) {
        return course.getCourseStaus() == CourseStaus.PUBLISHED
                && course.getPrice() != null && course.getPrice().compareTo(BigDecimal.ZERO) > 0;
    }

    // Trạng thái thật tại thời điểm now, không ghi DB
    private static PaymentOrderStatus statusAt(PaymentOrder order, Instant now) {
        return order.getStatus() == PaymentOrderStatus.PENDING && !now.isBefore(order.getExpiresAt())
                ? PaymentOrderStatus.EXPIRED : order.getStatus();
    }

    // VND không có phần lẻ; làm tròn lên để không bao giờ thu thiếu
    private static BigDecimal wholeVnd(BigDecimal amount) {
        return amount.setScale(0, RoundingMode.CEILING);
    }

    private PaymentOrder findOwnOrder(Long userId, String code) {
        String normalized = code == null ? "" : code.trim().toUpperCase();
        return orderRepository.findByCode(normalized)
                .filter(order -> order.getUser().getId().equals(userId))
                .orElseThrow(() -> new AppException(ErrorCode.PAYMENT_ORDER_NOT_FOUND));
    }

    // Hết hạn tính khi đọc, không có job chạy nền
    private void expireIfDue(PaymentOrder order) {
        PaymentOrderStatus status = statusAt(order, clock.instant());
        if (status != order.getStatus()) {
            order.setStatus(status);
            orderRepository.save(order);
        }
    }

    private String newCode() {
        for (int attempt = 0; attempt < CODE_ATTEMPTS; attempt++) {
            StringBuilder code = new StringBuilder(sepay.codePrefix());
            for (int i = 0; i < CODE_LENGTH; i++) {
                code.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            }
            if (!orderRepository.existsByCode(code.toString())) {
                return code.toString();
            }
        }
        throw new IllegalStateException("Không sinh được mã đơn thanh toán duy nhất");
    }

    private PaymentOrderResponse toResponse(PaymentOrder order, boolean enrolled) {
        Course course = order.getCourse();
        BigDecimal amount = wholeVnd(order.getAmount());
        boolean pending = order.getStatus() == PaymentOrderStatus.PENDING;
        return new PaymentOrderResponse(
                order.getCode(),
                course.getId(),
                course.getTitle(),
                course.getSlug(),
                amount,
                order.getStatus(),
                enrolled,
                pending ? new PaymentOrderResponse.Bank(sepay.bankCode(), sepay.bankAccount(), sepay.accountName()) : null,
                pending ? order.getCode() : null,
                pending ? qrUrl(amount, order.getCode()) : null,
                order.getExpiresAt(),
                order.getPaidAt(),
                bankReference(order),
                order.getCreatedAt()
        );
    }

    // Chỉ tra khi đơn đã trả: lúc chờ tiền FE hỏi mỗi 3 giây, không tốn thêm query
    private String bankReference(PaymentOrder order) {
        if (order.getStatus() != PaymentOrderStatus.PAID || order.getSepayTransactionId() == null) {
            return null;
        }
        return transactionRepository.findBySepayId(order.getSepayTransactionId())
                .map(SepayTransaction::getReferenceCode)
                .filter(reference -> !reference.isBlank())
                .orElse(null);
    }

    private String qrUrl(BigDecimal amount, String content) {
        return sepay.qrBaseUrl()
                + "?acc=" + encode(sepay.bankAccount())
                + "&bank=" + encode(sepay.bankCode())
                + "&amount=" + amount.toPlainString()
                + "&des=" + encode(content);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
