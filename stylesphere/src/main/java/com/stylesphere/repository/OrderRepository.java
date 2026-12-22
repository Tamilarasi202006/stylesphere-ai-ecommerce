package com.stylesphere.repository;

import com.stylesphere.entity.Order;
import com.stylesphere.entity.OrderStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Data access for customer and admin order queries.
 */
public interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = "items")
    List<Order> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    @EntityGraph(attributePaths = "items")
    Optional<Order> findByIdAndUserId(Long id, Long userId);

    @EntityGraph(attributePaths = {"items", "user"})
    List<Order> findAllByOrderByCreatedAtDescIdDesc();

    @EntityGraph(attributePaths = {"items", "user"})
    Optional<Order> findWithDetailsById(Long id);

    // Checks whether the user has at least one order in the given status containing the product
    @Query("""
            select count(o) > 0
            from Order o
            join o.items i
            where o.user.id = :userId
              and i.product.id = :productId
              and o.status = :status
            """)
    boolean existsByUserIdAndProductIdAndStatus(
            @Param("userId") Long userId,
            @Param("productId") Long productId,
            @Param("status") OrderStatus status);
}
