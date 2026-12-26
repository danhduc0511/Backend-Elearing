package vn.elearning.backend_elearing.payments.entity;

import jakarta.persistence.*;
import lombok.*;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.payments.enums.PaymentProvider;
import vn.elearning.backend_elearing.payments.enums.PaymentTransactionResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Giao dịch cổng thanh toán báo về, lưu cả khi không khớp đơn để đối soát
@Entity
@Table(name = "payment_transactions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentTransaction extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 20)
    private PaymentProvider provider;

    // Mã giao dịch phía cổng, duy nhất trong cùng một cổng: cổng gửi lại thì bỏ qua
    @Column(name = "provider_transaction_id", nullable = false, length = 100)
    private String providerTransactionId;

    @Column(name = "bank_code", length = 100)
    private String bankCode;

    @Column(name = "account_number", length = 50)
    private String accountNumber;

    @Column(name = "transfer_type", length = 10)
    private String transferType;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "content", length = 1000)
    private String content;

    @Column(name = "reference_code", length = 100)
    private String referenceCode;

    // Giờ Việt Nam
    @Column(name = "transaction_date")
    private LocalDateTime transactionDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private PaymentOrder order;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false, length = 20)
    private PaymentTransactionResult result;

    @Column(name = "reason", length = 30)
    private String reason;

    @Column(name = "raw_payload", nullable = false, columnDefinition = "TEXT")
    private String rawPayload;
}
