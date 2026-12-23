package com.stylesphere.controller;

import com.stylesphere.dto.OrderResponse;
import com.stylesphere.dto.UpdateOrderStatusRequest;
import com.stylesphere.service.OrderService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes ADMIN-only order management endpoints under /api/admin/orders.
 */
@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {

    private final OrderService orderService;

    /** GET /api/admin/orders -> lists all customer orders, newest first. */
    @GetMapping
    public List<OrderResponse> getAllOrders() {
        return orderService.getAllOrders();
    }

    /** PUT /api/admin/orders/{id}/status -> updates an order's status. */
    @PutMapping("/{id}/status")
    public OrderResponse updateStatus(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody UpdateOrderStatusRequest request) {
        return orderService.updateOrderStatus(id, request.status(), authentication.getName());
    }
}
