package vn.elearning.backend_elearing.payments.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.elearning.backend_elearing.payments.entity.SepayTransaction;

import java.util.Optional;

public interface SepayTransactionRepository extends JpaRepository<SepayTransaction, Long> {

    boolean existsBySepayId(Long sepayId);

    Optional<SepayTransaction> findBySepayId(Long sepayId);
}
