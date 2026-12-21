package com.stylesphere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stylesphere.dto.OrderResponse;
import com.stylesphere.dto.PlaceOrderRequest;
import com.stylesphere.entity.CartItem;
import com.stylesphere.entity.Order;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.PaymentMethod;
import com.stylesphere.entity.Product;
import com.stylesphere.entity.Role;
import com.stylesphere.entity.User;
import com.stylesphere.exception.ConflictException;
import com.stylesphere.repository.CartItemRepository;
import com.stylesphere.repository.OrderRepository;
import com.stylesphere.repository.PaymentRepository;
import com.stylesphere.repository.ProductRepository;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.service.impl.OrderServiceImpl;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for OrderServiceImpl proving product stock is reduced on order placement,
 * cart is cleared, and stock is restored upon cancellation.
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @InjectMocks
    private OrderServiceImpl orderService;

    private User user;
    private Product product;

    @BeforeEach
    void setUp() {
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
        product.setStock(10);
    }

    @Test
    void placeOrderReducesStockComputesBigDecimalTotalsAndCancelRestoresStock() {
        CartItem cartItem = new CartItem();
        cartItem.setId(5L);
        cartItem.setUser(user);
        cartItem.setProduct(product);
        cartItem.setQuantity(3);

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(cartItemRepository.findByUserIdOrderByIdAsc(1L)).thenReturn(List.of(cartItem));
        when(productRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(product));
        when(orderRepository.saveAndFlush(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(100L);
            return o;
        });

        OrderResponse placed = orderService.placeOrder(
                "alice@example.com",
                new PlaceOrderRequest("221B Baker Street, London", PaymentMethod.COD));

        // Stock reduced from 10 to 7, cart cleared, totals computed with BigDecimal
        assertEquals(7, product.getStock());
        assertEquals(OrderStatus.PLACED, placed.status());
        assertEquals(new BigDecimal("270.00"), placed.totalAmount());
        assertEquals(1, placed.items().size());
        assertEquals("Linen Blazer", placed.items().get(0).productName());
        assertEquals(new BigDecimal("270.00"), placed.items().get(0).lineTotal());
        verify(productRepository).findByIdForUpdate(10L);
        verify(cartItemRepository).deleteByUserId(1L);

        // Build saved Order entity for cancel test
        Order savedOrder = new Order();
        savedOrder.setId(100L);
        savedOrder.setUser(user);
        savedOrder.setStatus(OrderStatus.PLACED);
        savedOrder.setTotalAmount(new BigDecimal("270.00"));
        savedOrder.setShippingAddress("221B Baker Street, London");
        savedOrder.setPaymentMethod(PaymentMethod.COD);
        com.stylesphere.entity.OrderItem orderItem = new com.stylesphere.entity.OrderItem();
        orderItem.setProduct(product);
        orderItem.setProductName("Linen Blazer");
        orderItem.setUnitPrice(new BigDecimal("100.00"));
        orderItem.setDiscount(new BigDecimal("10.00"));
        orderItem.setQuantity(3);
        orderItem.setLineTotal(new BigDecimal("270.00"));
        savedOrder.addItem(orderItem);

        when(orderRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(savedOrder));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse cancelled = orderService.cancelOrder("alice@example.com", 100L);

        // Stock restored from 7 back to 10
        assertEquals(10, product.getStock());
        assertEquals(OrderStatus.CANCELLED, cancelled.status());
    }

    @Test
    void placeOrderRejectsEmptyCartAndCancelRejectsShippedOrder() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(cartItemRepository.findByUserIdOrderByIdAsc(1L)).thenReturn(List.of());

        assertThrows(ConflictException.class, () -> orderService.placeOrder(
                "alice@example.com",
                new PlaceOrderRequest("221B Baker Street, London", PaymentMethod.COD)));
        verify(orderRepository, never()).saveAndFlush(any());

        Order shippedOrder = new Order();
        shippedOrder.setId(101L);
        shippedOrder.setUser(user);
        shippedOrder.setStatus(OrderStatus.SHIPPED);

        when(orderRepository.findByIdAndUserId(101L, 1L)).thenReturn(Optional.of(shippedOrder));

        assertThrows(ConflictException.class, () -> orderService.cancelOrder("alice@example.com", 101L));
    }
}
