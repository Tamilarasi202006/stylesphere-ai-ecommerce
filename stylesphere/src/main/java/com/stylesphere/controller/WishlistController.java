package com.stylesphere.controller;

import com.stylesphere.dto.CartResponse;
import com.stylesphere.dto.WishlistItemResponse;
import com.stylesphere.service.WishlistService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes authenticated wishlist endpoints under /api/wishlist.
 * The active user is always resolved from the JWT Authentication principal.
 */
@RestController
@RequestMapping("/api/wishlist")
@RequiredArgsConstructor
public class WishlistController {

    private final WishlistService wishlistService;

    /** GET /api/wishlist -> returns the logged-in user's wishlist items. */
    @GetMapping
    public List<WishlistItemResponse> getWishlist(Authentication authentication) {
        return wishlistService.getWishlist(authentication.getName());
    }

    /** POST /api/wishlist/{productId} -> adds a product to the wishlist (201 Created). */
    @PostMapping("/{productId}")
    @ResponseStatus(HttpStatus.CREATED)
    public WishlistItemResponse addItem(Authentication authentication, @PathVariable Long productId) {
        return wishlistService.addItem(authentication.getName(), productId);
    }

    /** DELETE /api/wishlist/{productId} -> removes a product from the wishlist (204 No Content). */
    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeItem(Authentication authentication, @PathVariable Long productId) {
        wishlistService.removeItem(authentication.getName(), productId);
    }

    /** POST /api/wishlist/{productId}/move-to-cart -> moves 1 unit to the cart and removes from wishlist. */
    @PostMapping("/{productId}/move-to-cart")
    public CartResponse moveToCart(Authentication authentication, @PathVariable Long productId) {
        return wishlistService.moveToCart(authentication.getName(), productId);
    }
}
