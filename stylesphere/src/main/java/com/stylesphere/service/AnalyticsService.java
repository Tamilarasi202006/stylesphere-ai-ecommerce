package com.stylesphere.service;

import com.stylesphere.dto.AnalyticsSummaryResponse;
import com.stylesphere.dto.MonthlyRevenueResponse;
import com.stylesphere.dto.OrderStatusSummaryResponse;
import com.stylesphere.dto.TopCategoryResponse;
import com.stylesphere.dto.TopProductResponse;
import java.util.List;

/**
 * Read-only business metrics for the ADMIN analytics dashboard.
 */
public interface AnalyticsService {

    AnalyticsSummaryResponse getSummary();

    List<MonthlyRevenueResponse> getMonthlyRevenue();

    List<TopProductResponse> getTopProducts(int limit);

    List<TopCategoryResponse> getTopCategories(int limit);

    OrderStatusSummaryResponse getOrderStatusSummary();
}
