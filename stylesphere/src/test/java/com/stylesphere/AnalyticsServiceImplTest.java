package com.stylesphere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stylesphere.dto.AnalyticsSummaryResponse;
import com.stylesphere.dto.OrderStatusSummaryResponse;
import com.stylesphere.dto.TopProductResponse;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.Role;
import com.stylesphere.repository.AnalyticsRepository;
import com.stylesphere.service.impl.AnalyticsServiceImpl;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * Unit tests for AnalyticsServiceImpl verifying CANCELLED exclusion,
 * top-product ordering, zero defaults on status summary, and limit validation.
 */
@ExtendWith(MockitoExtension.class)
class AnalyticsServiceImplTest {

    @Mock
    private AnalyticsRepository analyticsRepository;

    @InjectMocks
    private AnalyticsServiceImpl analyticsService;

    @Test
    void getSummaryExcludesCancelledFromRevenue() {
        when(analyticsRepository.countAllOrders()).thenReturn(12L);
        when(analyticsRepository.sumRevenueExcludingStatus(OrderStatus.CANCELLED))
                .thenReturn(new BigDecimal("1540.5"));
        when(analyticsRepository.countUsersByRole(Role.CUSTOMER)).thenReturn(7L);
        when(analyticsRepository.countAllProducts()).thenReturn(25L);

        AnalyticsSummaryResponse summary = analyticsService.getSummary();

        assertEquals(12L, summary.totalOrders());
        assertEquals(new BigDecimal("1540.50"), summary.totalRevenue());
        assertEquals(7L, summary.totalCustomers());
        assertEquals(25L, summary.totalProducts());
        verify(analyticsRepository).sumRevenueExcludingStatus(OrderStatus.CANCELLED);
    }

    @Test
    void getTopProductsUsesCancelledExclusionAndValidLimit() {
        List<TopProductResponse> rows = List.of(
                new TopProductResponse(10L, "Silk Dress", 5L, new BigDecimal("500.00")),
                new TopProductResponse(11L, "Linen Shirt", 8L, new BigDecimal("320.00")));
        when(analyticsRepository.findTopProductsExcludingStatus(eq(OrderStatus.CANCELLED), any(Pageable.class)))
                .thenReturn(rows);

        List<TopProductResponse> result = analyticsService.getTopProducts(5);

        assertEquals(2, result.size());
        assertEquals(10L, result.get(0).productId());
        assertEquals(new BigDecimal("500.00"), result.get(0).revenue());
        verify(analyticsRepository).findTopProductsExcludingStatus(OrderStatus.CANCELLED, PageRequest.of(0, 5));
    }

    @Test
    void limitOutOfRangeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> analyticsService.getTopProducts(0));
        assertThrows(IllegalArgumentException.class, () -> analyticsService.getTopProducts(51));
        assertThrows(IllegalArgumentException.class, () -> analyticsService.getTopCategories(-1));
        assertThrows(IllegalArgumentException.class, () -> analyticsService.getTopCategories(100));
    }

    @Test
    void orderStatusSummaryDefaultsMissingStatusesToZero() {
        when(analyticsRepository.countOrdersByStatus()).thenReturn(List.of(
                new Object[] { OrderStatus.PLACED, 4L },
                new Object[] { OrderStatus.DELIVERED, 3L }));

        OrderStatusSummaryResponse summary = analyticsService.getOrderStatusSummary();

        assertEquals(4L, summary.placed());
        assertEquals(0L, summary.confirmed());
        assertEquals(0L, summary.shipped());
        assertEquals(3L, summary.delivered());
        assertEquals(0L, summary.cancelled());
    }
}
