package com.stylesphere.service;

import com.stylesphere.dto.SimulatedOutcome;
import com.stylesphere.entity.Order;

/**
 * Abstraction for processing an order payment.
 */
public interface PaymentGateway {

    PaymentGatewayResult process(Order order, SimulatedOutcome outcome);
}
