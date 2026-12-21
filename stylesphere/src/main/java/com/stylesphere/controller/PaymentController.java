package com.stylesphere.controller;

import com.stylesphere.dto.PayOrderRequest;
import com.stylesphere.dto.PaymentResponse;
import com.stylesphere.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes authenticated simulated payment endpoints for customer orders.
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /** POST /api/orders/{orderId}/pay -> simulates payment for a PLACED order owned by the user. */
    @PostMapping("/{orderId}/pay")
    public PaymentResponse payOrder(
            Authentication authentication,
            @PathVariable Long orderId,
            @RequestBody(required = false) PayOrderRequest request) {
        return paymentService.payOrder(authentication.getName(), orderId, request);
    }

    /** GET /api/orders/{orderId}/payment -> returns the latest payment attempt for the user's order. */
    @GetMapping("/{orderId}/payment")
    public PaymentResponse getLatestPayment(
            Authentication authentication,
            @PathVariable Long orderId) {
        return paymentService.getLatestPayment(authentication.getName(), orderId);
    }
}
