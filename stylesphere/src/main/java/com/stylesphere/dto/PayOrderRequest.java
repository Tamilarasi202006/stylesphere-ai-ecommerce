package com.stylesphere.dto;

/**
 * Optional request body for POST /api/orders/{orderId}/pay.
 * Amount is always derived from the order total, never from the request.
 */
public record PayOrderRequest(
        SimulatedOutcome simulatedOutcome
) {
}
