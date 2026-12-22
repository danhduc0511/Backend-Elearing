package vn.elearning.backend_elearing.payments.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Cấu hình sepay.* trong application.yaml (giá trị thật đọc từ .env).
 *
 * @param apiKey        khóa SePay gửi kèm header "Authorization: Apikey ..." khi gọi webhook
 * @param bankAccount   số tài khoản nhận tiền
 * @param bankCode      tên ngân hàng theo danh sách của qr.sepay.vn, vd. MBBank
 * @param accountName   tên chủ tài khoản
 * @param qrBaseUrl     địa chỉ ảnh QR của SePay
 * @param codePrefix    tiền tố mã đơn (khớp cấu hình mã thanh toán trên SePay)
 * @param orderTtl      thời hạn một đơn chờ thanh toán
 */
@ConfigurationProperties(prefix = "sepay")
public record SepayProperties(String apiKey, String bankAccount, String bankCode, String accountName,
                              String qrBaseUrl, String codePrefix, Duration orderTtl) {

    public SepayProperties {
        if (qrBaseUrl == null || qrBaseUrl.isBlank()) qrBaseUrl = "https://qr.sepay.vn/img";
        if (codePrefix == null || codePrefix.isBlank()) codePrefix = "EDU";
        codePrefix = codePrefix.toUpperCase();
        if (orderTtl == null || orderTtl.isNegative() || orderTtl.isZero()) orderTtl = Duration.ofMinutes(15);
    }
}
