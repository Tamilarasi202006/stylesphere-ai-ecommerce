package com.stylesphere.repository;

import com.stylesphere.dto.MonthlyRevenueResponse;
import com.stylesphere.dto.TopCategoryResponse;
import com.stylesphere.dto.TopProductResponse;
import com.stylesphere.entity.Order;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.Role;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Read-only aggregate queries for admin analytics.
 * Uses JPQL constructor projections and COALESCE so empty tables return 0 rather than null.
 */
public interface AnalyticsRepository extends Repository<Order, Long> {

    @Query("select count(o) from Order o")
    long countAllOrders();

    @Query("select coalesce(sum(o.totalAmount), 0) from Order o where o.status <> :excludedStatus")
    BigDecimal sumRevenueExcludingStatus(@Param("excludedStatus") OrderStatus excludedStatus);

    @Query("select count(u) from User u where u.role = :role")
    long countUsersByRole(@Param("role") Role role);

    @Query("select count(p) from Product p")
    long countAllProducts();

    @Query("""
            select new com.stylesphere.dto.MonthlyRevenueResponse(
                year(o.createdAt),
                month(o.createdAt),
                count(o),
                coalesce(sum(o.totalAmount), 0)
            )
            from Order o
            where o.status <> :excludedStatus
            group by year(o.createdAt), month(o.createdAt)
            order by year(o.createdAt) asc, month(o.createdAt) asc
            """)
    List<MonthlyRevenueResponse> findMonthlyRevenueExcludingStatus(@Param("excludedStatus") OrderStatus excludedStatus);

    @Query("""
            select new com.stylesphere.dto.TopProductResponse(
                i.product.id,
                max(i.productName),
                coalesce(sum(i.quantity), 0L),
                coalesce(sum(i.lineTotal), 0)
            )
            from OrderItem i
            join i.order o
            where o.status <> :excludedStatus
            group by i.product.id
            order by coalesce(sum(i.lineTotal), 0) desc, coalesce(sum(i.quantity), 0L) desc
            """)
    List<TopProductResponse> findTopProductsExcludingStatus(
            @Param("excludedStatus") OrderStatus excludedStatus,
            Pageable pageable);

    @Query("""
            select new com.stylesphere.dto.TopCategoryResponse(
                c.id,
                c.name,
                coalesce(sum(i.quantity), 0L),
                coalesce(sum(i.lineTotal), 0)
            )
            from OrderItem i
            join i.order o
            join i.product p
            join p.category c
            where o.status <> :excludedStatus
            group by c.id, c.name
            order by coalesce(sum(i.lineTotal), 0) desc, coalesce(sum(i.quantity), 0L) desc
            """)
    List<TopCategoryResponse> findTopCategoriesExcludingStatus(
            @Param("excludedStatus") OrderStatus excludedStatus,
            Pageable pageable);

    @Query("select o.status, count(o) from Order o group by o.status")
    List<Object[]> countOrdersByStatus();
}
