package vn.elearning.backend_elearing.payments.service;

import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.payments.dto.response.CreatePaymentOrderResult;
import vn.elearning.backend_elearing.payments.dto.response.PaymentHistoryItemResponse;
import vn.elearning.backend_elearing.payments.dto.response.PaymentOrderCountsResponse;
import vn.elearning.backend_elearing.payments.dto.response.PaymentOrderResponse;
import vn.elearning.backend_elearing.payments.enums.PaymentHistoryFilter;

public interface PaymentOrderService {

    CreatePaymentOrderResult createOrder(Long userId, Long courseId);

    PaymentOrderResponse getOrder(Long userId, String code);

    PaymentOrderResponse cancelOrder(Long userId, String code);

    /** Lịch sử thanh toán của học viên, mới nhất trước; page từ 1. */
    PageResponse<PaymentHistoryItemResponse> getMyOrders(Long userId, PaymentHistoryFilter filter, int page, int size);

    PaymentOrderCountsResponse countMyOrders(Long userId);
}
