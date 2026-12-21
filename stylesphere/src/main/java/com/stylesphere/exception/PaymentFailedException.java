package com.stylesphere.exception;

/**
 * Thrown when a simulated payment attempt fails, mapped to HTTP 402 Payment Required.
 */
public class PaymentFailedException extends RuntimeException {
    public PaymentFailedException(String message) {
        super(message);
    }
}
