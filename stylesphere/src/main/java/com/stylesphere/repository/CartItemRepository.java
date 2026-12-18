package com.stylesphere.repository;

import com.stylesphere.entity.CartItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for shopping cart items belonging to users.
 */
public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    // Fetch product in the same query so CartResponse mapping avoids N+1 selects
    @EntityGraph(attributePaths = "product")
    List<CartItem> findByUserIdOrderByIdAsc(Long userId);

    @EntityGraph(attributePaths = "product")
    Optional<CartItem> findByUserIdAndProductId(Long userId, Long productId);

    // Used when clearing the entire cart for a user
    void deleteByUserId(Long userId);
}
