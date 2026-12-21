package com.stylesphere.repository;

import com.stylesphere.entity.Payment;
import com.stylesphere.entity.PaymentStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for order payment attempts and statuses.
 */
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findTopByOrderIdOrderByCreatedAtDescIdDesc(Long orderId);

    boolean existsByOrderIdAndStatus(Long orderId, PaymentStatus status);

    Optional<Payment> findTopByOrderIdAndStatusOrderByCreatedAtDescIdDesc(Long orderId, PaymentStatus status);
}
