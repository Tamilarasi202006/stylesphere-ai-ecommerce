package com.stylesphere.service.impl;

import com.stylesphere.dto.AnalyticsSummaryResponse;
import com.stylesphere.dto.MonthlyRevenueResponse;
import com.stylesphere.dto.OrderStatusSummaryResponse;
import com.stylesphere.dto.TopCategoryResponse;
import com.stylesphere.dto.TopProductResponse;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.Role;
import com.stylesphere.repository.AnalyticsRepository;
import com.stylesphere.service.AnalyticsService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implements read-only database-aggregated analytics for administrators.
 * Cancelled orders are excluded from all revenue and sales metrics.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalyticsServiceImpl implements AnalyticsService {

    private static final int MIN_LIMIT = 1;
    private static final int MAX_LIMIT = 50;

    private final AnalyticsRepository analyticsRepository;

    @Override
    public AnalyticsSummaryResponse getSummary() {
        long totalOrders = analyticsRepository.countAllOrders();
        BigDecimal totalRevenue = scaleMoney(analyticsRepository.sumRevenueExcludingStatus(OrderStatus.CANCELLED));
        long totalCustomers = analyticsRepository.countUsersByRole(Role.CUSTOMER);
        long totalProducts = analyticsRepository.countAllProducts();
        return new AnalyticsSummaryResponse(totalOrders, totalRevenue, totalCustomers, totalProducts);
    }

    @Override
    public List<MonthlyRevenueResponse> getMonthlyRevenue() {
        return analyticsRepository.findMonthlyRevenueExcludingStatus(OrderStatus.CANCELLED).stream()
                .map(row -> new MonthlyRevenueResponse(
                        row.year(),
                        row.month(),
                        row.orderCount() != null ? row.orderCount() : 0L,
                        scaleMoney(row.revenue())))
                .toList();
    }

    @Override
    public List<TopProductResponse> getTopProducts(int limit) {
        validateLimit(limit);
        return analyticsRepository.findTopProductsExcludingStatus(OrderStatus.CANCELLED, PageRequest.of(0, limit))
                .stream()
                .map(row -> new TopProductResponse(
                        row.productId(),
                        row.productName(),
                        row.quantitySold() != null ? row.quantitySold() : 0L,
                        scaleMoney(row.revenue())))
                .toList();
    }

    @Override
    public List<TopCategoryResponse> getTopCategories(int limit) {
        validateLimit(limit);
        return analyticsRepository.findTopCategoriesExcludingStatus(OrderStatus.CANCELLED, PageRequest.of(0, limit))
                .stream()
                .map(row -> new TopCategoryResponse(
                        row.categoryId(),
                        row.categoryName(),
                        row.quantitySold() != null ? row.quantitySold() : 0L,
                        scaleMoney(row.revenue())))
                .toList();
    }

    @Override
    public OrderStatusSummaryResponse getOrderStatusSummary() {
        Map<OrderStatus, Long> counts = new EnumMap<>(OrderStatus.class);
        for (OrderStatus status : OrderStatus.values()) {
            counts.put(status, 0L);
        }

        for (Object[] row : analyticsRepository.countOrdersByStatus()) {
            OrderStatus status = (OrderStatus) row[0];
            Long count = (Long) row[1];
            if (status != null && count != null) {
                counts.put(status, count);
            }
        }

        return new OrderStatusSummaryResponse(
                counts.get(OrderStatus.PLACED),
                counts.get(OrderStatus.CONFIRMED),
                counts.get(OrderStatus.SHIPPED),
                counts.get(OrderStatus.DELIVERED),
                counts.get(OrderStatus.CANCELLED));
    }

    private void validateLimit(int limit) {
        if (limit < MIN_LIMIT || limit > MAX_LIMIT) {
            throw new IllegalArgumentException(
                    "limit must be between " + MIN_LIMIT + " and " + MAX_LIMIT);
        }
    }

    private BigDecimal scaleMoney(BigDecimal value) {
        return (value != null ? value : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
}
