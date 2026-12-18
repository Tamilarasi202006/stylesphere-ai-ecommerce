package com.stylesphere.service;

import com.stylesphere.dto.OrderResponse;
import com.stylesphere.dto.PlaceOrderRequest;
import com.stylesphere.entity.OrderStatus;
import java.util.List;

/**
 * Business operations for customer orders and admin order management.
 */
public interface OrderService {

    OrderResponse placeOrder(String userEmail, PlaceOrderRequest request);

    List<OrderResponse> getMyOrders(String userEmail);

    OrderResponse getMyOrder(String userEmail, Long orderId);

    OrderResponse cancelOrder(String userEmail, Long orderId);

    List<OrderResponse> getAllOrders();

    OrderResponse updateOrderStatus(Long orderId, OrderStatus status);
}
