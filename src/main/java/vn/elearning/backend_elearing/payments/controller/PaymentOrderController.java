package vn.elearning.backend_elearing.payments.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import vn.elearning.backend_elearing.comon.dto.ApiResponse;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.util.JwtUser;
import vn.elearning.backend_elearing.payments.dto.request.CreatePaymentOrderRequest;
import vn.elearning.backend_elearing.payments.dto.response.CreatePaymentOrderResult;
import vn.elearning.backend_elearing.payments.dto.response.PaymentOrderResponse;
import vn.elearning.backend_elearing.payments.dto.response.PaymentHistoryItemResponse;
import vn.elearning.backend_elearing.payments.dto.response.PaymentOrderCountsResponse;
import vn.elearning.backend_elearing.payments.enums.PaymentHistoryFilter;
import vn.elearning.backend_elearing.payments.service.PaymentOrderService;

/** Đơn thanh toán khóa học có phí: tạo (kèm QR SePay), xem trạng thái, hủy, lịch sử của học viên. */
@RestController
@RequestMapping("/api/v1/payments/orders")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Thanh toán khóa học qua chuyển khoản SePay")
public class PaymentOrderController {

    private final PaymentOrderService orderService;

    @PostMapping
    @Operation(summary = "Tạo đơn thanh toán (201) hoặc trả lại đơn đang chờ còn hạn (200)")
    public ResponseEntity<ApiResponse<PaymentOrderResponse>> createOrder(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreatePaymentOrderRequest request
    ) {
        Long userId = JwtUser.userId(jwt);
        CreatePaymentOrderResult result;
        try {
            result = orderService.createOrder(userId, request.courseId());
        } catch (DataIntegrityViolationException exception) {
            // Bấm 2 lần cùng lúc: request kia đã tạo đơn chờ; lần gọi lại sẽ trả đơn đó (200)
            result = orderService.createOrder(userId, request.courseId());
        }
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(ApiResponse.<PaymentOrderResponse>builder()
                .code(status.value())
                .message(result.created() ? "Tạo đơn thanh toán thành công" : "Bạn đang có đơn thanh toán chờ chuyển khoản")
                .data(result.order())
                .build());
    }

    @GetMapping
    @Operation(summary = "Lịch sử thanh toán của tôi, mới nhất trước")
    public ApiResponse<PageResponse<PaymentHistoryItemResponse>> getMyOrders(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "ALL") PaymentHistoryFilter filter,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size
    ) {
        return ApiResponse.success("Lấy lịch sử thanh toán thành công",
                orderService.getMyOrders(JwtUser.userId(jwt), filter, page, size));
    }

    @GetMapping("/counts")
    @Operation(summary = "Số đơn thanh toán của tôi theo từng bộ lọc")
    public ApiResponse<PaymentOrderCountsResponse> countMyOrders(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.success("Lấy số đơn thanh toán thành công", orderService.countMyOrders(JwtUser.userId(jwt)));
    }

    @GetMapping("/{code}")
    @Operation(summary = "Trạng thái đơn thanh toán của tôi")
    public ApiResponse<PaymentOrderResponse> getOrder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("code") String code
    ) {
        return ApiResponse.success("Lấy đơn thanh toán thành công", orderService.getOrder(JwtUser.userId(jwt), code));
    }

    @PostMapping("/{code}/cancel")
    @Operation(summary = "Hủy đơn đang chờ thanh toán")
    public ApiResponse<PaymentOrderResponse> cancelOrder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("code") String code
    ) {
        return ApiResponse.success("Đã hủy đơn thanh toán", orderService.cancelOrder(JwtUser.userId(jwt), code));
    }
}
