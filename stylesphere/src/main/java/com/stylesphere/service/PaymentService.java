package com.stylesphere.service;

import com.stylesphere.dto.PayOrderRequest;
import com.stylesphere.dto.PaymentResponse;

/**
 * Business operations for paying an order and inspecting its latest payment.
 */
public interface PaymentService {

    PaymentResponse payOrder(String userEmail, Long orderId, PayOrderRequest request);

    PaymentResponse getLatestPayment(String userEmail, Long orderId);
}
