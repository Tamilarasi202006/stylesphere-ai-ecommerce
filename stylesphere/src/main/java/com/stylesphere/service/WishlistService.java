package com.stylesphere.service;

import com.stylesphere.dto.CartResponse;
import com.stylesphere.dto.WishlistItemResponse;
import java.util.List;

/**
 * Business operations for the authenticated user's wishlist.
 */
public interface WishlistService {

    List<WishlistItemResponse> getWishlist(String userEmail);

    WishlistItemResponse addItem(String userEmail, Long productId);

    void removeItem(String userEmail, Long productId);

    CartResponse moveToCart(String userEmail, Long productId);
}
