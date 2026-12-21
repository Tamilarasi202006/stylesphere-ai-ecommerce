package com.stylesphere.service.impl;

import com.stylesphere.dto.PayOrderRequest;
import com.stylesphere.dto.PaymentResponse;
import com.stylesphere.dto.SimulatedOutcome;
import com.stylesphere.entity.Order;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.Payment;
import com.stylesphere.entity.PaymentStatus;
import com.stylesphere.entity.User;
import com.stylesphere.exception.ConflictException;
import com.stylesphere.exception.PaymentFailedException;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.OrderRepository;
import com.stylesphere.repository.PaymentRepository;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.service.PaymentGateway;
import com.stylesphere.service.PaymentGatewayResult;
import com.stylesphere.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implements simulated order payment and latest-payment lookup for the order owner.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentServiceImpl implements PaymentService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final PaymentGateway paymentGateway;

    /**
     * Processes a payment attempt for a PLACED order owned by the user.
     * Keep FAILED payment rows persisted even when throwing PaymentFailedException (402).
     */
    @Override
    @Transactional(noRollbackFor = PaymentFailedException.class)
    public PaymentResponse payOrder(String userEmail, Long orderId, PayOrderRequest request) {
        User user = getUser(userEmail);
        Order order = orderRepository.findByIdAndUserId(orderId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

        if (paymentRepository.existsByOrderIdAndStatus(order.getId(), PaymentStatus.SUCCESS)) {
            throw new ConflictException("Order has already been paid");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException("Cancelled order cannot be paid");
        }
        if (order.getStatus() != OrderStatus.PLACED) {
            throw new ConflictException("Only PLACED orders can be paid");
        }

        SimulatedOutcome outcome = (request != null && request.simulatedOutcome() != null)
                ? request.simulatedOutcome()
                : SimulatedOutcome.SUCCESS;

        PaymentGatewayResult result = paymentGateway.process(order, outcome);

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setAmount(order.getTotalAmount());
        payment.setMethod(order.getPaymentMethod());
        payment.setTransactionRef(result.transactionRef());

        if (result.success()) {
            payment.setStatus(PaymentStatus.SUCCESS);
            order.setStatus(OrderStatus.CONFIRMED);
            orderRepository.save(order);
            Payment saved = paymentRepository.saveAndFlush(payment);
            return PaymentResponse.from(saved);
        }

        // Persist the FAILED attempt and keep order PLACED so the customer can retry
        payment.setStatus(PaymentStatus.FAILED);
        payment.setFailureReason(result.failureReason());
        paymentRepository.saveAndFlush(payment);
        throw new PaymentFailedException(result.failureReason());
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponse getLatestPayment(String userEmail, Long orderId) {
        User user = getUser(userEmail);
        Order order = orderRepository.findByIdAndUserId(orderId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

        Payment payment = paymentRepository.findTopByOrderIdOrderByCreatedAtDescIdDesc(order.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment not found for order id " + orderId));
        return PaymentResponse.from(payment);
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
    }
}
