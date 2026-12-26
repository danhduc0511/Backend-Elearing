package vn.elearning.backend_elearing.payments.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.elearning.backend_elearing.payments.entity.PaymentTransaction;
import vn.elearning.backend_elearing.payments.enums.PaymentProvider;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    boolean existsByProviderAndProviderTransactionId(PaymentProvider provider, String providerTransactionId);
}
