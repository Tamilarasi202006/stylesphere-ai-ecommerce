package com.stylesphere.controller;

import com.stylesphere.dto.AnalyticsSummaryResponse;
import com.stylesphere.dto.MonthlyRevenueResponse;
import com.stylesphere.dto.OrderStatusSummaryResponse;
import com.stylesphere.dto.TopCategoryResponse;
import com.stylesphere.dto.TopProductResponse;
import com.stylesphere.service.AnalyticsService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes ADMIN-only read-only analytics endpoints under /api/admin/analytics.
 * Protected by SecurityConfig's /api/admin/** hasRole("ADMIN") rule.
 */
@RestController
@RequestMapping("/api/admin/analytics")
@RequiredArgsConstructor
public class AdminAnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/summary")
    public AnalyticsSummaryResponse getSummary() {
        return analyticsService.getSummary();
    }

    @GetMapping("/revenue/monthly")
    public List<MonthlyRevenueResponse> getMonthlyRevenue() {
        return analyticsService.getMonthlyRevenue();
    }

    @GetMapping("/products/top")
    public List<TopProductResponse> getTopProducts(@RequestParam(defaultValue = "10") int limit) {
        return analyticsService.getTopProducts(limit);
    }

    @GetMapping("/categories/top")
    public List<TopCategoryResponse> getTopCategories(@RequestParam(defaultValue = "10") int limit) {
        return analyticsService.getTopCategories(limit);
    }

    @GetMapping("/orders/status-summary")
    public OrderStatusSummaryResponse getOrderStatusSummary() {
        return analyticsService.getOrderStatusSummary();
    }
}
