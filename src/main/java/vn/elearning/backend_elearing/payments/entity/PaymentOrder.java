package vn.elearning.backend_elearing.payments.entity;

import jakarta.persistence.*;
import lombok.*;
import vn.elearning.backend_elearing.comon.entity.BaseEntity;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus;
import vn.elearning.backend_elearing.user.entity.User;

import java.math.BigDecimal;
import java.time.Instant;

// Đơn thanh toán khóa học có phí; mã đơn là nội dung chuyển khoản
@Entity
@Table(name = "payment_orders")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentOrder extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, unique = true, length = 20)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    // Số tiền VND phải chuyển, chốt theo giá khóa lúc tạo đơn
    @Column(name = "amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PaymentOrderStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    // Giao dịch đã chốt đơn này
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id")
    private PaymentTransaction transaction;
}
