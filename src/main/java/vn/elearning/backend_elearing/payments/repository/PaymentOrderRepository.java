package vn.elearning.backend_elearing.payments.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.elearning.backend_elearing.payments.entity.PaymentOrder;
import vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus;

import java.time.Instant;
import java.util.Optional;

public interface PaymentOrderRepository extends JpaRepository<PaymentOrder, Long> {

    // Đơn kèm khóa học (dựng response không phải nạp lười)
    @Query("SELECT o FROM PaymentOrder o JOIN FETCH o.course WHERE o.code = :code")
    Optional<PaymentOrder> findByCode(@Param("code") String code);

    boolean existsByCode(String code);

    // Đơn đang chờ của một người cho một khóa (tối đa 1 nhờ index uq_payment_orders_pending)
    @Query("""
            SELECT o FROM PaymentOrder o JOIN FETCH o.course
            WHERE o.user.id = :userId AND o.course.id = :courseId AND o.status = :status
            """)
    Optional<PaymentOrder> findByUserAndCourseAndStatus(@Param("userId") Long userId,
                                                        @Param("courseId") Long courseId,
                                                        @Param("status") PaymentOrderStatus status);

    // Khóa dòng đơn trước khi webhook đổi trạng thái (SELECT ... FOR UPDATE)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PaymentOrder o WHERE o.code = :code")
    Optional<PaymentOrder> findByCodeForUpdate(@Param("code") String code);

    // Đóng đơn chờ khác của cùng người, cùng khóa. UPDATE có điều kiện (không đọc rồi ghi):
    // đơn kia vừa được webhook khác chốt PAID thì không bị ghi đè
    @Modifying
    @Query("""
            UPDATE PaymentOrder o
            SET o.status = vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.CANCELLED, o.updatedAt = :now
            WHERE o.user.id = :userId AND o.course.id = :courseId AND o.id <> :paidOrderId
              AND o.status = vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.PENDING
            """)
    int cancelOtherPendingOrders(@Param("userId") Long userId,
                                 @Param("courseId") Long courseId,
                                 @Param("paidOrderId") Long paidOrderId,
                                 @Param("now") Instant now);
}
