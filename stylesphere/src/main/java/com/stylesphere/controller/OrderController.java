package com.stylesphere.controller;

import com.stylesphere.dto.OrderResponse;
import com.stylesphere.dto.OrderTrackingResponse;
import com.stylesphere.dto.PlaceOrderRequest;
import com.stylesphere.service.OrderService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes authenticated customer order endpoints under /api/orders.
 * User identity is always taken from the JWT Authentication principal.
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    /** POST /api/orders -> converts the logged-in user's cart into an order (201 Created). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse placeOrder(
            Authentication authentication,
            @Valid @RequestBody PlaceOrderRequest request) {
        return orderService.placeOrder(authentication.getName(), request);
    }

    /** GET /api/orders -> lists the logged-in user's orders, newest first. */
    @GetMapping
    public List<OrderResponse> getMyOrders(Authentication authentication) {
        return orderService.getMyOrders(authentication.getName());
    }

    /** GET /api/orders/{id} -> returns one order owned by the logged-in user (404 otherwise). */
    @GetMapping("/{id}")
    public OrderResponse getMyOrder(Authentication authentication, @PathVariable Long id) {
        return orderService.getMyOrder(authentication.getName(), id);
    }

    /** GET /api/orders/{id}/tracking -> returns current status and history (owner or ADMIN; 404 otherwise). */
    @GetMapping("/{id}/tracking")
    public OrderTrackingResponse getOrderTracking(Authentication authentication, @PathVariable Long id) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return orderService.getOrderTracking(authentication.getName(), id, isAdmin);
    }

    /** POST /api/orders/{id}/cancel -> cancels a PLACED or CONFIRMED order and restores stock. */
    @PostMapping("/{id}/cancel")
    public OrderResponse cancelOrder(Authentication authentication, @PathVariable Long id) {
        return orderService.cancelOrder(authentication.getName(), id);
    }
}
