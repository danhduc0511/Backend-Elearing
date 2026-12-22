package vn.elearning.backend_elearing.payments.service;

import vn.elearning.backend_elearing.payments.dto.response.CreatePaymentOrderResult;
import vn.elearning.backend_elearing.payments.dto.response.PaymentOrderResponse;

public interface PaymentOrderService {

    CreatePaymentOrderResult createOrder(Long userId, Long courseId);

    PaymentOrderResponse getOrder(Long userId, String code);

    PaymentOrderResponse cancelOrder(Long userId, String code);
}
