package com.stylesphere.service;

import com.stylesphere.dto.AddToCartRequest;
import com.stylesphere.dto.CartResponse;
import com.stylesphere.dto.UpdateCartItemRequest;

/**
 * Business operations for the authenticated user's shopping cart.
 */
public interface CartService {

    CartResponse getCart(String userEmail);

    CartResponse addItem(String userEmail, AddToCartRequest request);

    CartResponse updateItem(String userEmail, Long productId, UpdateCartItemRequest request);

    void removeItem(String userEmail, Long productId);

    void clearCart(String userEmail);
}
