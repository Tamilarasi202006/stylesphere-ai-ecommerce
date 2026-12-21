package com.stylesphere.service.impl;

import com.stylesphere.dto.SimulatedOutcome;
import com.stylesphere.entity.Order;
import com.stylesphere.service.PaymentGateway;
import com.stylesphere.service.PaymentGatewayResult;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Simulated payment gateway used in development/testing without card data.
 * Generates a unique "SIM-" transaction reference and honors simulatedOutcome.
 */
@Component
public class SimulatedPaymentGateway implements PaymentGateway {

    @Override
    public PaymentGatewayResult process(Order order, SimulatedOutcome outcome) {
        String transactionRef = "SIM-" + UUID.randomUUID();
        if (outcome == SimulatedOutcome.FAIL) {
            return new PaymentGatewayResult(false, transactionRef, "Simulated payment failure");
        }
        return new PaymentGatewayResult(true, transactionRef, null);
    }
}
