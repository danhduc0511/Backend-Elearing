package vn.elearning.backend_elearing.payments.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.payments.dto.request.SepayWebhookRequest;
import vn.elearning.backend_elearing.payments.service.SepayWebhookService;

import java.util.Map;

/** SePay gọi khi tài khoản nhận tiền. Không dùng JWT; xác thực bằng header "Authorization: Apikey ...". */
@Slf4j
@RestController
@RequestMapping("/api/v1/payments/sepay/webhook")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Thanh toán khóa học qua chuyển khoản SePay")
public class SepayWebhookController {

    private static final Map<String, Boolean> SUCCESS = Map.of("success", true);

    private final SepayWebhookService webhookService;
    private final JsonMapper jsonMapper;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Webhook SePay: ghi nhận giao dịch, khớp đơn, cấp quyền học")
    public Map<String, Boolean> receive(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody String rawPayload
    ) {
        if (!webhookService.isAuthorized(authorization)) {
            throw new AppException(ErrorCode.PAYMENT_WEBHOOK_UNAUTHORIZED);
        }
        SepayWebhookRequest request;
        try {
            request = jsonMapper.readValue(rawPayload, SepayWebhookRequest.class);
        } catch (JacksonException exception) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }
        try {
            webhookService.handle(request, rawPayload);
        } catch (DataIntegrityViolationException exception) {
            // Cùng giao dịch đến hai lần cùng lúc: lần kia đã ghi nhận, lần này hoàn tác
            log.info("Bỏ qua giao dịch SePay {} đến trùng", request.id());
        }
        // Luôn trả success khi đã ghi nhận để SePay không gửi lại
        return SUCCESS;
    }
}
