package com.stylesphere.repository;

import com.stylesphere.entity.WishlistItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for user wishlist items.
 */
public interface WishlistItemRepository extends JpaRepository<WishlistItem, Long> {

    // Fetch product in the same query so response mapping avoids N+1 selects
    @EntityGraph(attributePaths = "product")
    List<WishlistItem> findByUserIdOrderByIdAsc(Long userId);

    @EntityGraph(attributePaths = "product")
    Optional<WishlistItem> findByUserIdAndProductId(Long userId, Long productId);

    boolean existsByUserIdAndProductId(Long userId, Long productId);
}
