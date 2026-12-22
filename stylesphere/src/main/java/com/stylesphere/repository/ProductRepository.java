package com.stylesphere.repository;

import com.stylesphere.entity.Product;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @Override
    @EntityGraph(attributePaths = "category")   // fetch categories in the same query
    Page<Product> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Page<Product> findByCategoryId(Long categoryId, Pageable pageable);

    boolean existsByCategoryId(Long categoryId);

    // Locks the product row during order placement/cancellation to prevent overselling
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    // Dynamic search & filters with eager category fetch to prevent N+1 queries
    @EntityGraph(attributePaths = "category")
    @Query(
            value = """
                    select p from Product p
                    where (:q is null
                           or lower(p.name) like lower(concat('%', :q, '%'))
                           or lower(p.brand) like lower(concat('%', :q, '%')))
                      and (:categoryId is null or p.category.id = :categoryId)
                      and (:minPrice is null or p.price >= :minPrice)
                      and (:maxPrice is null or p.price <= :maxPrice)
                      and (:color is null or lower(p.color) = lower(:color))
                      and (:productSize is null or lower(p.size) = lower(:productSize))
                      and (:brand is null or lower(p.brand) = lower(:brand))
                    """,
            countQuery = """
                    select count(p) from Product p
                    where (:q is null
                           or lower(p.name) like lower(concat('%', :q, '%'))
                           or lower(p.brand) like lower(concat('%', :q, '%')))
                      and (:categoryId is null or p.category.id = :categoryId)
                      and (:minPrice is null or p.price >= :minPrice)
                      and (:maxPrice is null or p.price <= :maxPrice)
                      and (:color is null or lower(p.color) = lower(:color))
                      and (:productSize is null or lower(p.size) = lower(:productSize))
                      and (:brand is null or lower(p.brand) = lower(:brand))
                    """)
    Page<Product> searchProducts(
            @Param("q") String q,
            @Param("categoryId") Long categoryId,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("color") String color,
            @Param("productSize") String productSize,
            @Param("brand") String brand,
            Pageable pageable);

    // Same filters sorted by average review rating descending; unreviewed products appear last
    @EntityGraph(attributePaths = "category")
    @Query(
            value = """
                    select p from Product p
                    where (:q is null
                           or lower(p.name) like lower(concat('%', :q, '%'))
                           or lower(p.brand) like lower(concat('%', :q, '%')))
                      and (:categoryId is null or p.category.id = :categoryId)
                      and (:minPrice is null or p.price >= :minPrice)
                      and (:maxPrice is null or p.price <= :maxPrice)
                      and (:color is null or lower(p.color) = lower(:color))
                      and (:productSize is null or lower(p.size) = lower(:productSize))
                      and (:brand is null or lower(p.brand) = lower(:brand))
                    order by coalesce((select avg(r.rating) from Review r where r.product = p), -1.0) desc,
                             p.id desc
                    """,
            countQuery = """
                    select count(p) from Product p
                    where (:q is null
                           or lower(p.name) like lower(concat('%', :q, '%'))
                           or lower(p.brand) like lower(concat('%', :q, '%')))
                      and (:categoryId is null or p.category.id = :categoryId)
                      and (:minPrice is null or p.price >= :minPrice)
                      and (:maxPrice is null or p.price <= :maxPrice)
                      and (:color is null or lower(p.color) = lower(:color))
                      and (:productSize is null or lower(p.size) = lower(:productSize))
                      and (:brand is null or lower(p.brand) = lower(:brand))
                    """)
    Page<Product> searchProductsOrderByRatingDesc(
            @Param("q") String q,
            @Param("categoryId") Long categoryId,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("color") String color,
            @Param("productSize") String productSize,
            @Param("brand") String brand,
            Pageable pageable);
}