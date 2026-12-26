package vn.elearning.backend_elearing.payments.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.elearning.backend_elearing.payments.dto.response.PaymentOrderCountsResponse;
import vn.elearning.backend_elearing.payments.entity.PaymentOrder;
import vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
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

    // Lịch sử thanh toán, mới nhất trước. filter là tên PaymentHistoryFilter;
    // đơn PENDING quá hạn thuộc FAILED (hết hạn chỉ được ghi xuống DB khi đọc từng đơn)
    @Query(value = """
            SELECT o FROM PaymentOrder o JOIN FETCH o.course
            WHERE o.user.id = :userId AND (
                 :filter = 'ALL'
              OR (:filter = 'PAID' AND o.status = vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.PAID)
              OR (:filter = 'PENDING' AND o.status = vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.PENDING AND o.expiresAt > :now)
              OR (:filter = 'FAILED' AND (
                     o.status IN (vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.EXPIRED, vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.CANCELLED)
                  OR (o.status = vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.PENDING AND o.expiresAt <= :now))))
            ORDER BY o.createdAt DESC, o.id DESC
            """,
            countQuery = """
            SELECT COUNT(o) FROM PaymentOrder o
            WHERE o.user.id = :userId AND (
                 :filter = 'ALL'
              OR (:filter = 'PAID' AND o.status = vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.PAID)
              OR (:filter = 'PENDING' AND o.status = vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.PENDING AND o.expiresAt > :now)
              OR (:filter = 'FAILED' AND (
                     o.status IN (vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.EXPIRED, vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.CANCELLED)
                  OR (o.status = vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.PENDING AND o.expiresAt <= :now))))
            """)
    Page<PaymentOrder> findHistory(@Param("userId") Long userId,
                                   @Param("filter") String filter,
                                   @Param("now") Instant now,
                                   Pageable pageable);

    // Số đơn theo từng trạng thái; PENDING chỉ tính đơn còn hạn
    @Query("""
            SELECT new vn.elearning.backend_elearing.payments.dto.response.PaymentOrderCountsResponse(
                COUNT(o),
                COUNT(CASE WHEN o.status = vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.PAID THEN 1 END),
                COUNT(CASE WHEN o.status = vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.PENDING AND o.expiresAt > :now THEN 1 END),
                COUNT(CASE WHEN o.status IN (vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.EXPIRED, vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.CANCELLED)
                             OR (o.status = vn.elearning.backend_elearing.payments.enums.PaymentOrderStatus.PENDING AND o.expiresAt <= :now) THEN 1 END))
            FROM PaymentOrder o WHERE o.user.id = :userId
            """)
    PaymentOrderCountsResponse countHistory(@Param("userId") Long userId, @Param("now") Instant now);

    // Đơn mới nhất của học viên cho từng khóa
    @Query("""
            SELECT MAX(o.id) FROM PaymentOrder o
            WHERE o.user.id = :userId AND o.course.id IN :courseIds
            GROUP BY o.course.id
            """)
    List<Long> findLatestIdsByCourse(@Param("userId") Long userId, @Param("courseIds") Collection<Long> courseIds);
}
