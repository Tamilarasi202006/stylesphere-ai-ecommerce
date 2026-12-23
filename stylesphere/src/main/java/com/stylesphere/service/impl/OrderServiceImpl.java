package com.stylesphere.service.impl;

import com.stylesphere.dto.OrderResponse;
import com.stylesphere.dto.OrderStatusHistoryResponse;
import com.stylesphere.dto.OrderTrackingResponse;
import com.stylesphere.dto.PlaceOrderRequest;
import com.stylesphere.entity.CartItem;
import com.stylesphere.entity.Coupon;
import com.stylesphere.entity.Order;
import com.stylesphere.entity.OrderItem;
import com.stylesphere.entity.OrderStatus;
import com.stylesphere.entity.OrderStatusHistory;
import com.stylesphere.entity.Payment;
import com.stylesphere.entity.PaymentStatus;
import com.stylesphere.entity.Product;
import com.stylesphere.entity.User;
import com.stylesphere.exception.ConflictException;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.CartItemRepository;
import com.stylesphere.repository.CouponRepository;
import com.stylesphere.repository.OrderRepository;
import com.stylesphere.repository.OrderStatusHistoryRepository;
import com.stylesphere.repository.PaymentRepository;
import com.stylesphere.repository.ProductRepository;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.service.CouponCalculator;
import com.stylesphere.service.OrderService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implements transactional order placement (with pessimistic product row locking),
 * order history retrieval, customer cancellation with stock restoration, and admin status updates.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderServiceImpl implements OrderService {

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository orderStatusHistoryRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final CouponRepository couponRepository;
    private final CouponCalculator couponCalculator;

    @Override
    @Transactional
    public OrderResponse placeOrder(String userEmail, PlaceOrderRequest request) {
        User user = getUser(userEmail);
        List<CartItem> cartItems = cartItemRepository.findByUserIdOrderByIdAsc(user.getId());

        if (cartItems.isEmpty()) {
            throw new ConflictException("Cannot place an order with an empty cart");
        }

        // Lock products in consistent ID order to prevent deadlocks across concurrent checkouts
        List<CartItem> sortedCartItems = cartItems.stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();

        Order order = new Order();
        order.setUser(user);
        order.setStatus(OrderStatus.PLACED);
        order.setShippingAddress(request.shippingAddress().trim());
        order.setPaymentMethod(request.paymentMethod());

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (CartItem cartItem : sortedCartItems) {
            Long productId = cartItem.getProduct().getId();
            Product product = productRepository.findByIdForUpdate(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product", productId));

            int quantity = cartItem.getQuantity();
            int available = product.getStock() != null ? product.getStock() : 0;
            if (quantity > available) {
                throw new ConflictException(
                        "Insufficient stock for product '" + product.getName() + "'. Available: " + available);
            }

            product.setStock(available - quantity);
            productRepository.save(product);

            BigDecimal unitPrice = product.getPrice();
            BigDecimal discount = product.getDiscount() != null ? product.getDiscount() : BigDecimal.ZERO;
            BigDecimal lineTotal = computeLineTotal(unitPrice, discount, quantity);

            OrderItem orderItem = new OrderItem();
            orderItem.setProduct(product);
            orderItem.setProductName(product.getName());
            orderItem.setUnitPrice(unitPrice);
            orderItem.setDiscount(discount);
            orderItem.setQuantity(quantity);
            orderItem.setLineTotal(lineTotal);

            order.addItem(orderItem);
            totalAmount = totalAmount.add(lineTotal);
        }

        BigDecimal subtotal = totalAmount.setScale(2, RoundingMode.HALF_UP);
        order.setSubtotalAmount(subtotal);
        applyCouponIfPresent(order, request.couponCode(), subtotal);

        Order saved = orderRepository.saveAndFlush(order);
        cartItemRepository.deleteByUserId(user.getId());
        return OrderResponse.from(saved);
    }

    private void applyCouponIfPresent(Order order, String rawCouponCode, BigDecimal subtotal) {
        String normalizedCode = couponCalculator.normalizeCode(rawCouponCode);
        if (normalizedCode == null) {
            order.setDiscountAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            order.setCouponCode(null);
            order.setTotalAmount(subtotal);
            return;
        }

        // Lock coupon row so concurrent orders cannot exceed usageLimit
        Coupon coupon = couponRepository.findByCodeForUpdate(normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException("Coupon not found with code: " + normalizedCode));

        couponCalculator.validateEligibility(coupon, subtotal, LocalDateTime.now());
        BigDecimal discount = couponCalculator.calculateDiscount(coupon, subtotal);
        BigDecimal finalTotal = couponCalculator.calculateFinalAmount(subtotal, discount);

        int usedCount = coupon.getUsedCount() != null ? coupon.getUsedCount() : 0;
        coupon.setUsedCount(usedCount + 1);
        couponRepository.save(coupon);

        order.setDiscountAmount(discount);
        order.setCouponCode(normalizedCode);
        order.setTotalAmount(finalTotal);
    }

    private void releaseCouponIfPresent(String couponCode) {
        String normalizedCode = couponCalculator.normalizeCode(couponCode);
        if (normalizedCode == null) {
            return;
        }

        // If the coupon row no longer exists, skip silently
        couponRepository.findByCodeForUpdate(normalizedCode).ifPresent(coupon -> {
            int usedCount = coupon.getUsedCount() != null ? coupon.getUsedCount() : 0;
            coupon.setUsedCount(Math.max(0, usedCount - 1));
            couponRepository.save(coupon);
        });
    }

    @Override
    public List<OrderResponse> getMyOrders(String userEmail) {
        User user = getUser(userEmail);
        return orderRepository.findByUserIdOrderByCreatedAtDescIdDesc(user.getId()).stream()
                .map(this::toOrderResponse)
                .toList();
    }

    @Override
    public OrderResponse getMyOrder(String userEmail, Long orderId) {
        User user = getUser(userEmail);
        Order order = orderRepository.findByIdAndUserId(orderId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        return toOrderResponse(order);
    }

    @Override
    public OrderTrackingResponse getOrderTracking(String userEmail, Long orderId, boolean isAdmin) {
        Order order;
        if (isAdmin) {
            order = orderRepository.findById(orderId)
                    .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        } else {
            User user = getUser(userEmail);
            order = orderRepository.findByIdAndUserId(orderId, user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        }

        List<OrderStatusHistoryResponse> history = orderStatusHistoryRepository
                .findByOrderIdOrderByCreatedAtAscIdAsc(order.getId())
                .stream()
                .map(OrderStatusHistoryResponse::from)
                .toList();

        return new OrderTrackingResponse(order.getId(), order.getStatus(), history);
    }

    @Override
    @Transactional
    public OrderResponse cancelOrder(String userEmail, Long orderId) {
        User user = getUser(userEmail);
        Order order = orderRepository.findByIdAndUserId(orderId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

        if (order.getStatus() != OrderStatus.PLACED && order.getStatus() != OrderStatus.CONFIRMED) {
            throw new ConflictException("Only PLACED or CONFIRMED orders can be cancelled");
        }

        OrderStatus previousStatus = order.getStatus();
        restoreStock(order);
        releaseCouponIfPresent(order.getCouponCode());
        PaymentStatus refundedStatus = refundPaidPaymentIfPresent(order.getId());
        order.setStatus(OrderStatus.CANCELLED);
        Order saved = orderRepository.save(order);
        recordStatusHistory(saved, previousStatus, OrderStatus.CANCELLED, userEmail, "Cancelled by customer");
        return refundedStatus != null
                ? OrderResponse.from(saved, refundedStatus)
                : toOrderResponse(saved);
    }

    @Override
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAllByOrderByCreatedAtDescIdDesc().stream()
                .map(this::toOrderResponse)
                .toList();
    }

    @Override
    @Transactional
    public OrderResponse updateOrderStatus(Long orderId, OrderStatus status, String changedByEmail) {
        Order order = orderRepository.findWithDetailsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));

        if (order.getStatus() == status) {
            return toOrderResponse(order);
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException("Cancelled order status cannot be changed");
        }
        OrderStatus previousStatus = order.getStatus();
        PaymentStatus refundedStatus = null;
        if (status == OrderStatus.CANCELLED) {
            restoreStock(order);
            refundedStatus = refundPaidPaymentIfPresent(order.getId());
        }

        order.setStatus(status);
        Order saved = orderRepository.save(order);
        recordStatusHistory(saved, previousStatus, status, changedByEmail, "Updated by admin");
        return refundedStatus != null
                ? OrderResponse.from(saved, refundedStatus)
                : toOrderResponse(saved);
    }

    private void recordStatusHistory(
            Order order,
            OrderStatus fromStatus,
            OrderStatus toStatus,
            String changedByEmail,
            String note) {
        OrderStatusHistory history = new OrderStatusHistory();
        history.setOrder(order);
        history.setFromStatus(fromStatus);
        history.setToStatus(toStatus);
        history.setChangedBy(changedByEmail);
        history.setNote(note);
        orderStatusHistoryRepository.save(history);
    }

    private PaymentStatus refundPaidPaymentIfPresent(Long orderId) {
        return paymentRepository
                .findTopByOrderIdAndStatusOrderByCreatedAtDescIdDesc(orderId, PaymentStatus.SUCCESS)
                .map(payment -> {
                    payment.setStatus(PaymentStatus.REFUNDED);
                    paymentRepository.save(payment);
                    return PaymentStatus.REFUNDED;
                })
                .orElse(null);
    }

    private OrderResponse toOrderResponse(Order order) {
        PaymentStatus paymentStatus = paymentRepository
                .findTopByOrderIdOrderByCreatedAtDescIdDesc(order.getId())
                .map(Payment::getStatus)
                .orElse(null);
        return OrderResponse.from(order, paymentStatus);
    }

    private void restoreStock(Order order) {
        List<OrderItem> sortedItems = order.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();

        for (OrderItem item : sortedItems) {
            Long productId = item.getProduct().getId();
            Product product = productRepository.findByIdForUpdate(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product", productId));
            int currentStock = product.getStock() != null ? product.getStock() : 0;
            product.setStock(currentStock + item.getQuantity());
            productRepository.save(product);
        }
    }

    private BigDecimal computeLineTotal(BigDecimal unitPrice, BigDecimal discount, int quantity) {
        BigDecimal effectivePercent = ONE_HUNDRED.subtract(discount);
        return unitPrice
                .multiply(effectivePercent)
                .multiply(BigDecimal.valueOf(quantity))
                .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
    }
}
