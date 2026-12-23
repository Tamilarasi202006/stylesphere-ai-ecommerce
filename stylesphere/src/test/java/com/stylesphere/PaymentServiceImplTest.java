package com.stylesphere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stylesphere.dto.OrderResponse;
import com.stylesphere.dto.PayOrderRequest;
import com.stylesphere.dto.PaymentResponse;
import com.stylesphere.dto.SimulatedOutcome;
import com.stylesphere.entity.Order;
import com.stylesphere.entity.OrderItem;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.Payment;
import com.stylesphere.entity.PaymentMethod;
import com.stylesphere.entity.PaymentStatus;
import com.stylesphere.entity.Product;
import com.stylesphere.entity.Role;
import com.stylesphere.entity.User;
import com.stylesphere.exception.ConflictException;
import com.stylesphere.exception.PaymentFailedException;
import com.stylesphere.repository.CartItemRepository;
import com.stylesphere.repository.CouponRepository;
import com.stylesphere.repository.OrderRepository;
import com.stylesphere.repository.OrderStatusHistoryRepository;
import com.stylesphere.repository.PaymentRepository;
import com.stylesphere.repository.ProductRepository;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.service.CouponCalculator;
import com.stylesphere.service.impl.OrderServiceImpl;
import com.stylesphere.service.impl.PaymentServiceImpl;
import com.stylesphere.service.impl.SimulatedPaymentGateway;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Service unit tests proving:
 * - Successful payment confirms the PLACED order and uses order.getTotalAmount()
 * - Failed payment persists FAILED status while leaving the order PLACED
 * - Cancelling a paid CONFIRMED order restores stock and marks the payment REFUNDED
 */
@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CouponRepository couponRepository;

    private PaymentServiceImpl paymentService;
    private OrderServiceImpl orderService;

    private User user;
    private Product product;
    private Order order;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentServiceImpl(
                orderRepository,
                paymentRepository,
                userRepository,
                new SimulatedPaymentGateway());

        orderService = new OrderServiceImpl(
                orderRepository,
                orderStatusHistoryRepository,
                cartItemRepository,
                productRepository,
                userRepository,
                paymentRepository,
                couponRepository,
                new CouponCalculator());

        user = new User();
        user.setId(1L);
        user.setName("Alice");
        user.setEmail("alice@example.com");
        user.setRole(Role.CUSTOMER);

        product = new Product();
        product.setId(10L);
        product.setName("Linen Blazer");
        product.setPrice(new BigDecimal("100.00"));
        product.setDiscount(new BigDecimal("10.00"));
        product.setStock(8);

        order = new Order();
        order.setId(100L);
        order.setUser(user);
        order.setStatus(OrderStatus.PLACED);
        order.setTotalAmount(new BigDecimal("180.00"));
        order.setShippingAddress("221B Baker Street, London");
        order.setPaymentMethod(PaymentMethod.COD);

        OrderItem item = new OrderItem();
        item.setProduct(product);
        item.setProductName("Linen Blazer");
        item.setUnitPrice(new BigDecimal("100.00"));
        item.setDiscount(new BigDecimal("10.00"));
        item.setQuantity(2);
        item.setLineTotal(new BigDecimal("180.00"));
        order.addItem(item);
    }

    @Test
    void payOrderSuccessConfirmsOrderAndCancelRefundsPayment() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(orderRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(order));
        when(paymentRepository.existsByOrderIdAndStatus(100L, PaymentStatus.SUCCESS)).thenReturn(false);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.saveAndFlush(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            p.setId(1L);
            return p;
        });

        PaymentResponse paid = paymentService.payOrder(
                "alice@example.com",
                100L,
                new PayOrderRequest(SimulatedOutcome.SUCCESS));

        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(OrderStatus.CONFIRMED, paid.orderStatus());
        assertEquals(PaymentStatus.SUCCESS, paid.status());
        assertEquals(new BigDecimal("180.00"), paid.amount());
        assertTrue(paid.transactionRef().startsWith("SIM-"));

        // Now cancel the CONFIRMED order and verify stock restoration + payment REFUNDED
        Payment successPayment = new Payment();
        successPayment.setId(1L);
        successPayment.setOrder(order);
        successPayment.setAmount(new BigDecimal("180.00"));
        successPayment.setMethod(PaymentMethod.COD);
        successPayment.setStatus(PaymentStatus.SUCCESS);
        successPayment.setTransactionRef(paid.transactionRef());

        when(productRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(product));
        when(paymentRepository.findTopByOrderIdAndStatusOrderByCreatedAtDescIdDesc(100L, PaymentStatus.SUCCESS))
                .thenReturn(Optional.of(successPayment));

        OrderResponse cancelled = orderService.cancelOrder("alice@example.com", 100L);

        assertEquals(OrderStatus.CANCELLED, cancelled.status());
        assertEquals(PaymentStatus.REFUNDED, cancelled.paymentStatus());
        assertEquals(PaymentStatus.REFUNDED, successPayment.getStatus());
        assertEquals(10, product.getStock());
        verify(paymentRepository).save(successPayment);
    }

    @Test
    void payOrderFailureSavesFailedPaymentAndLeavesOrderPlaced() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(orderRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(order));
        when(paymentRepository.existsByOrderIdAndStatus(100L, PaymentStatus.SUCCESS)).thenReturn(false);
        when(paymentRepository.saveAndFlush(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(PaymentFailedException.class, () -> paymentService.payOrder(
                "alice@example.com",
                100L,
                new PayOrderRequest(SimulatedOutcome.FAIL)));

        ArgumentCaptor<Payment> captor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).saveAndFlush(captor.capture());

        Payment saved = captor.getValue();
        assertEquals(PaymentStatus.FAILED, saved.getStatus());
        assertEquals("Simulated payment failure", saved.getFailureReason());
        assertEquals(OrderStatus.PLACED, order.getStatus());
    }

    @Test
    void payOrderRejectsDoublePaymentAndCancelledOrder() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(orderRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(order));
        when(paymentRepository.existsByOrderIdAndStatus(100L, PaymentStatus.SUCCESS)).thenReturn(true);

        assertThrows(ConflictException.class, () -> paymentService.payOrder("alice@example.com", 100L, null));

        order.setStatus(OrderStatus.CANCELLED);
        when(paymentRepository.existsByOrderIdAndStatus(100L, PaymentStatus.SUCCESS)).thenReturn(false);

        assertThrows(ConflictException.class, () -> paymentService.payOrder("alice@example.com", 100L, null));
    }
}
