package com.stylesphere.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.Payment;
import com.stylesphere.entity.PaymentMethod;
import com.stylesphere.entity.PaymentStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response payload representing a payment attempt for an order.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentResponse(
        Long id,
        Long orderId,
        OrderStatus orderStatus,
        BigDecimal amount,
        PaymentMethod method,
        PaymentStatus status,
        String transactionRef,
        String failureReason,
        LocalDateTime createdAt
) {
    /** Maps a Payment entity to its response DTO. */
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getOrder().getId(),
                payment.getOrder().getStatus(),
                payment.getAmount(),
                payment.getMethod(),
                payment.getStatus(),
                payment.getTransactionRef(),
                payment.getFailureReason(),
                payment.getCreatedAt()
        );
    }
}
