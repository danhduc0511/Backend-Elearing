package vn.elearning.backend_elearing.payments.entity;

import jakarta.persistence.*;
import lombok.*;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.payments.enums.SepayTransactionResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Giao dịch SePay báo về qua webhook, lưu cả khi không khớp đơn để đối soát
@Entity
@Table(name = "sepay_transactions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SepayTransaction extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // id giao dịch phía SePay, duy nhất: SePay gửi lại thì bỏ qua
    @Column(name = "sepay_id", nullable = false, unique = true)
    private Long sepayId;

    @Column(name = "gateway", length = 100)
    private String gateway;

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

    // Giờ Việt Nam như SePay gửi
    @Column(name = "transaction_date")
    private LocalDateTime transactionDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private PaymentOrder order;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false, length = 20)
    private SepayTransactionResult result;

    @Column(name = "reason", length = 30)
    private String reason;

    @Column(name = "raw_payload", nullable = false, columnDefinition = "TEXT")
    private String rawPayload;
}
