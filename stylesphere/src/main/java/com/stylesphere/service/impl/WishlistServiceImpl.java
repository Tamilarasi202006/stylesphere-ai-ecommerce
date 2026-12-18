package com.stylesphere.service.impl;

import com.stylesphere.dto.AddToCartRequest;
import com.stylesphere.dto.CartResponse;
import com.stylesphere.dto.WishlistItemResponse;
import com.stylesphere.entity.Product;
import com.stylesphere.entity.User;
import com.stylesphere.entity.WishlistItem;
import com.stylesphere.exception.ConflictException;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.ProductRepository;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.repository.WishlistItemRepository;
import com.stylesphere.service.CartService;
import com.stylesphere.service.WishlistService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implements wishlist operations scoped to the authenticated user.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WishlistServiceImpl implements WishlistService {

    private final WishlistItemRepository wishlistItemRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final CartService cartService;

    @Override
    public List<WishlistItemResponse> getWishlist(String userEmail) {
        User user = getUser(userEmail);
        return wishlistItemRepository.findByUserIdOrderByIdAsc(user.getId()).stream()
                .map(WishlistItemResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public WishlistItemResponse addItem(String userEmail, Long productId) {
        User user = getUser(userEmail);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", productId));

        if (wishlistItemRepository.existsByUserIdAndProductId(user.getId(), productId)) {
            throw new ConflictException("Product is already in your wishlist");
        }

        WishlistItem item = new WishlistItem();
        item.setUser(user);
        item.setProduct(product);

        WishlistItem saved = wishlistItemRepository.saveAndFlush(item);
        return WishlistItemResponse.from(saved);
    }

    @Override
    @Transactional
    public void removeItem(String userEmail, Long productId) {
        User user = getUser(userEmail);
        WishlistItem item = wishlistItemRepository.findByUserIdAndProductId(user.getId(), productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Wishlist item not found for product id " + productId));

        wishlistItemRepository.delete(item);
    }

    @Override
    @Transactional
    public CartResponse moveToCart(String userEmail, Long productId) {
        User user = getUser(userEmail);
        WishlistItem item = wishlistItemRepository.findByUserIdAndProductId(user.getId(), productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Wishlist item not found for product id " + productId));

        // Validates stock and cart quantity limits via CartService; rolls back if it throws
        CartResponse cart = cartService.addItem(userEmail, new AddToCartRequest(productId, 1));
        wishlistItemRepository.delete(item);
        return cart;
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
    }
}
