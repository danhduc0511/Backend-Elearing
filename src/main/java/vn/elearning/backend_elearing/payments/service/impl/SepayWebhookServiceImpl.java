package vn.elearning.backend_elearing.payments.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.course.repository.EnrollmentRepository;
import vn.elearning.backend_elearing.course.service.EnrollService;
import vn.elearning.backend_elearing.payments.config.SepayProperties;
import vn.elearning.backend_elearing.payments.dto.request.SepayWebhookRequest;
import vn.elearning.backend_elearing.payments.entity.PaymentOrder;
import vn.elearning.backend_elearing.payments.entity.PaymentTransaction;
import vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus;
import vn.elearning.backend_elearing.payments.enums.PaymentTransactionResult;
import vn.elearning.backend_elearing.payments.enums.PaymentProvider;
import vn.elearning.backend_elearing.payments.repository.PaymentOrderRepository;
import vn.elearning.backend_elearing.payments.repository.PaymentTransactionRepository;
import vn.elearning.backend_elearing.payments.service.SepayWebhookService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class SepayWebhookServiceImpl implements SepayWebhookService {

    private static final DateTimeFormatter SEPAY_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int CONTENT_MAX = 1000;

    private final PaymentOrderRepository orderRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final EnrollService enrollService;
    private final SepayProperties sepay;
    private final Clock clock;

    @Override
    public boolean isAuthorized(String authorizationHeader) {
        String apiKey = sepay.apiKey();
        if (apiKey == null || apiKey.isBlank() || authorizationHeader == null) {
            return false;
        }
        String header = authorizationHeader.trim();
        if (!header.regionMatches(true, 0, "Apikey ", 0, 7)) {
            return false;
        }
        byte[] given = header.substring(7).trim().getBytes(StandardCharsets.UTF_8);
        // So sánh thời gian hằng, không lộ độ dài khớp qua thời gian phản hồi
        return MessageDigest.isEqual(given, apiKey.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    @Transactional
    public PaymentTransactionResult handle(SepayWebhookRequest request, String rawPayload) {
        if (request == null || request.id() == null || request.transferAmount() == null) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        String providerTransactionId = String.valueOf(request.id());
        // 1. SePay gửi lại giao dịch đã ghi nhận: bỏ qua. Hai request trùng cùng lúc thì
        //    UNIQUE(provider, provider_transaction_id) chặn ở save bên dưới (khóa IDENTITY nên INSERT chạy ngay), cả transaction kia bị hoàn tác.
        if (transactionRepository.existsByProviderAndProviderTransactionId(PaymentProvider.SEPAY, providerTransactionId)) {
            return null;
        }
        PaymentTransaction transaction = PaymentTransaction.builder()
                .provider(PaymentProvider.SEPAY)
                .providerTransactionId(providerTransactionId)
                .bankCode(request.gateway())
                .accountNumber(request.accountNumber())
                .transferType(request.transferType())
                .amount(request.transferAmount())
                .content(truncate(request.content()))
                .referenceCode(request.referenceCode())
                .transactionDate(parseDate(request.transactionDate()))
                .rawPayload(rawPayload == null ? "" : rawPayload)
                .build();

        // 2. Tiền ra khỏi tài khoản: không liên quan đơn nào
        if (!"in".equalsIgnoreCase(request.transferType())) {
            return save(transaction, PaymentTransactionResult.IGNORED, null);
        }

        // 3. Tìm mã đơn: ưu tiên trường code SePay đã tách, không có thì tìm trong nội dung
        Optional<String> code = findOrderCode(request);
        if (code.isEmpty()) {
            return save(transaction, PaymentTransactionResult.UNMATCHED, "NO_CODE");
        }

        // 4. Khóa dòng đơn: hai giao dịch cùng một đơn xử lý lần lượt, không ghi danh hai lần
        Optional<PaymentOrder> found = orderRepository.findByCodeForUpdate(code.get());
        if (found.isEmpty()) {
            return save(transaction, PaymentTransactionResult.UNMATCHED, "ORDER_NOT_FOUND");
        }
        PaymentOrder order = found.get();
        transaction.setOrder(order);

        String reason = rejectReason(order, request);
        if (reason != null) {
            log.warn("Giao dịch SePay {} cho đơn {} không cấp quyền: {}", request.id(), order.getCode(), reason);
            return save(transaction, PaymentTransactionResult.UNMATCHED, reason);
        }

        // 5. Đủ điều kiện: chốt đơn, ghi danh với số tiền của đơn, gửi thông báo (sau commit)
        //    Lưu giao dịch trước để đơn trỏ tới được
        PaymentTransactionResult result = save(transaction, PaymentTransactionResult.MATCHED, null);
        order.setStatus(PaymentOrderStatus.PAID);
        order.setPaidAt(clock.instant());
        order.setTransaction(transaction);
        orderRepository.save(order);
        enrollService.enrollPaid(order.getUser(), order.getCourse(), order.getAmount());
        return result;
    }

    // Trả null khi đơn được cấp quyền; đơn đủ tiền thì đóng luôn các đơn chờ khác của khóa đó
    private String rejectReason(PaymentOrder order, SepayWebhookRequest request) {
        if (order.getStatus() == PaymentOrderStatus.PAID) {
            return "ORDER_PAID"; // chuyển 2 lần: giữ lại để hoàn tiền tay
        }
        if (order.getStatus() == PaymentOrderStatus.CANCELLED) {
            return "ORDER_CANCELLED";
        }
        // compareTo, không equals: 499000 và 499000.00 khác scale
        if (request.transferAmount().compareTo(order.getAmount()) < 0) {
            return "AMOUNT_LOW";
        }
        // Tiền về muộn cho mã cũ khi học viên đã tạo mã mới: đóng mã mới để không chuyển tiền lần hai.
        // Làm trước khi kiểm tra ghi danh: nếu mã mới đang được webhook khác xử lý thì chờ nó xong
        orderRepository.cancelOtherPendingOrders(
                order.getUser().getId(), order.getCourse().getId(), order.getId(), clock.instant());
        if (enrollmentRepository.existsByUserIdAndCourseId(order.getUser().getId(), order.getCourse().getId())) {
            return "ALREADY_ENROLLED";
        }
        return null; // PENDING hoặc EXPIRED (tiền về muộn vẫn cấp quyền)
    }

    private Optional<String> findOrderCode(SepayWebhookRequest request) {
        Pattern pattern = Pattern.compile(Pattern.quote(sepay.codePrefix()) + "[A-Z0-9]{8}", Pattern.CASE_INSENSITIVE);
        for (String text : new String[]{request.code(), request.content(), request.description()}) {
            if (text == null) continue;
            Matcher matcher = pattern.matcher(text);
            if (matcher.find()) {
                return Optional.of(matcher.group().toUpperCase(Locale.ROOT));
            }
        }
        return Optional.empty();
    }

    private PaymentTransactionResult save(PaymentTransaction transaction, PaymentTransactionResult result, String reason) {
        transaction.setResult(result);
        transaction.setReason(reason);
        transactionRepository.save(transaction);
        return result;
    }

    private static LocalDateTime parseDate(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDateTime.parse(value.trim(), SEPAY_DATE);
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private static String truncate(String value) {
        return value == null || value.length() <= CONTENT_MAX ? value : value.substring(0, CONTENT_MAX);
    }
}
