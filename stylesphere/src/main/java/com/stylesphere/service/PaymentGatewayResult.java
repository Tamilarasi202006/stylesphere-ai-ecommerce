package com.stylesphere.service;

/**
 * Outcome returned by a PaymentGateway charge attempt.
 */
public record PaymentGatewayResult(
        boolean success,
        String transactionRef,
        String failureReason
) {
}
