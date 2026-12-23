package com.stylesphere.dto;

import com.stylesphere.entity.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for POST /api/orders.
 * User identity is always taken from the JWT Authentication principal.
 */
public record PlaceOrderRequest(

        @NotBlank(message = "Shipping address is required.")
        @Size(min = 5, max = 500, message = "Shipping address must be between 5 and 500 characters.")
        String shippingAddress,

        @NotNull(message = "Payment method is required.")
        PaymentMethod paymentMethod,

        @Size(max = 50, message = "Coupon code must be at most 50 characters.")
        String couponCode
) {
    /** Keeps existing callers/tests working when no coupon code is provided. */
    public PlaceOrderRequest(String shippingAddress, PaymentMethod paymentMethod) {
        this(shippingAddress, paymentMethod, null);
    }
}
