package com.stylesphere.service.impl;

import com.stylesphere.dto.AddToCartRequest;
import com.stylesphere.dto.CartResponse;
import com.stylesphere.dto.UpdateCartItemRequest;
import com.stylesphere.entity.CartItem;
import com.stylesphere.entity.Product;
import com.stylesphere.entity.User;
import com.stylesphere.exception.ConflictException;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.CartItemRepository;
import com.stylesphere.repository.ProductRepository;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.service.CartService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implements shopping cart operations scoped to the authenticated user.
 * Enforces quantity bounds (1..10 per product) and available product stock.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CartServiceImpl implements CartService {

    private static final int MAX_QUANTITY_PER_ITEM = 10;

    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    @Override
    public CartResponse getCart(String userEmail) {
        User user = getUser(userEmail);
        return CartResponse.from(cartItemRepository.findByUserIdOrderByIdAsc(user.getId()));
    }

    @Override
    @Transactional
    public CartResponse addItem(String userEmail, AddToCartRequest request) {
        User user = getUser(userEmail);
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product", request.productId()));

        CartItem item = cartItemRepository.findByUserIdAndProductId(user.getId(), product.getId())
                .orElse(null);

        if (item != null) {
            int newQuantity = item.getQuantity() + request.quantity();
            if (newQuantity > MAX_QUANTITY_PER_ITEM) {
                throw new ConflictException(
                        "Cannot have more than " + MAX_QUANTITY_PER_ITEM + " units of a product in the cart");
            }
            validateStock(product, newQuantity);
            item.setQuantity(newQuantity);
            cartItemRepository.save(item);
        } else {
            validateStock(product, request.quantity());
            CartItem newItem = new CartItem();
            newItem.setUser(user);
            newItem.setProduct(product);
            newItem.setQuantity(request.quantity());
            cartItemRepository.save(newItem);
        }

        return CartResponse.from(cartItemRepository.findByUserIdOrderByIdAsc(user.getId()));
    }

    @Override
    @Transactional
    public CartResponse updateItem(String userEmail, Long productId, UpdateCartItemRequest request) {
        User user = getUser(userEmail);
        CartItem item = cartItemRepository.findByUserIdAndProductId(user.getId(), productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Cart item not found for product id " + productId));

        validateStock(item.getProduct(), request.quantity());
        item.setQuantity(request.quantity());
        cartItemRepository.save(item);

        return CartResponse.from(cartItemRepository.findByUserIdOrderByIdAsc(user.getId()));
    }

    @Override
    @Transactional
    public void removeItem(String userEmail, Long productId) {
        User user = getUser(userEmail);
        CartItem item = cartItemRepository.findByUserIdAndProductId(user.getId(), productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Cart item not found for product id " + productId));

        cartItemRepository.delete(item);
    }

    @Override
    @Transactional
    public void clearCart(String userEmail) {
        User user = getUser(userEmail);
        cartItemRepository.deleteByUserId(user.getId());
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
    }

    private void validateStock(Product product, int requestedQuantity) {
        int available = product.getStock() != null ? product.getStock() : 0;
        if (requestedQuantity > available) {
            throw new ConflictException(
                    "Insufficient stock for product '" + product.getName() + "'. Available: " + available);
        }
    }
}
