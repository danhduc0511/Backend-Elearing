package vn.elearning.backend_elearing.payments.service;

import vn.elearning.backend_elearing.payments.dto.request.SepayWebhookRequest;
import vn.elearning.backend_elearing.payments.enums.PaymentTransactionResult;

public interface SepayWebhookService {

    /** Header Authorization có đúng "Apikey &lt;SEPAY_API_KEY&gt;" không. Chưa cấu hình khóa thì luôn sai. */
    boolean isAuthorized(String authorizationHeader);

    /**
     * Ghi nhận một giao dịch SePay báo về; khớp đơn thì cấp quyền học.
     * Trả null khi giao dịch đã xử lý trước đó (SePay gửi lại).
     */
    PaymentTransactionResult handle(SepayWebhookRequest request, String rawPayload);
}
