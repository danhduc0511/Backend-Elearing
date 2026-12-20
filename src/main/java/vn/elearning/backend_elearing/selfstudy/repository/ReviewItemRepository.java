package vn.elearning.backend_elearing.selfstudy.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.elearning.backend_elearing.selfstudy.entity.ReviewItem;
import vn.elearning.backend_elearing.selfstudy.enums.ReviewStatus;

import java.util.List;
import java.util.Optional;

public interface ReviewItemRepository extends JpaRepository<ReviewItem, Long> {

    // Item của đúng học viên; của người khác coi như không có
    Optional<ReviewItem> findByIdAndUserId(Long id, Long userId);

    List<ReviewItem> findByUserIdAndStatus(Long userId, ReviewStatus status);

    // Mọi item của học viên, mọi trạng thái (dùng khi đồng bộ để không sinh lại item đã có)
    List<ReviewItem> findByUserId(Long userId);
}
