package com.stylesphere.service.impl;

import com.stylesphere.dto.CartResponse;
import com.stylesphere.dto.CouponPreviewResponse;
import com.stylesphere.dto.CouponRequest;
import com.stylesphere.dto.CouponResponse;
import com.stylesphere.dto.CouponValidateRequest;
import com.stylesphere.entity.Coupon;
import com.stylesphere.entity.DiscountType;
import com.stylesphere.exception.ConflictException;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.CouponRepository;
import com.stylesphere.service.CartService;
import com.stylesphere.service.CouponCalculator;
import com.stylesphere.service.CouponService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implements coupon preview validation and admin coupon CRUD operations.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CouponServiceImpl implements CouponService {

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    private final CouponRepository couponRepository;
    private final CouponCalculator couponCalculator;
    private final CartService cartService;

    @Override
    public CouponPreviewResponse validateCoupon(String userEmail, CouponValidateRequest request) {
        String code = couponCalculator.normalizeCode(request.code());
        CartResponse cart = cartService.getCart(userEmail);

        if (cart.items() == null || cart.items().isEmpty()) {
            BigDecimal zero = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            return new CouponPreviewResponse(
                    code,
                    zero,
                    zero,
                    zero,
                    false,
                    "Your cart is empty");
        }

        // Read-only lookup: never lock the coupon row and never increment used_count here
        Coupon coupon = couponRepository.findByCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Coupon not found with code: " + code));

        BigDecimal subtotal = cart.cartTotal().setScale(2, RoundingMode.HALF_UP);
        BigDecimal zero = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        try {
            couponCalculator.validateEligibility(coupon, subtotal, LocalDateTime.now());
        } catch (ConflictException ex) {
            return new CouponPreviewResponse(
                    coupon.getCode(),
                    subtotal,
                    zero,
                    subtotal,
                    false,
                    ex.getMessage());
        }

        BigDecimal discountAmount = couponCalculator.calculateDiscount(coupon, subtotal);
        BigDecimal totalAfterDiscount = couponCalculator.calculateFinalAmount(subtotal, discountAmount);

        return new CouponPreviewResponse(
                coupon.getCode(),
                subtotal,
                discountAmount,
                totalAfterDiscount,
                true,
                "Coupon applied successfully");
    }

    @Override
    @Transactional
    public CouponResponse createCoupon(CouponRequest request) {
        String normalizedCode = couponCalculator.normalizeCode(request.code());
        validateDiscountValue(request.discountType(), request.discountValue(), request.maxDiscountAmount());

        if (couponRepository.existsByCode(normalizedCode)) {
            throw new ConflictException("Coupon code '" + normalizedCode + "' already exists");
        }

        Coupon coupon = new Coupon();
        applyRequest(coupon, normalizedCode, request);
        coupon.setUsedCount(0);
        return CouponResponse.from(couponRepository.saveAndFlush(coupon));
    }

    @Override
    @Transactional
    public CouponResponse updateCoupon(Long id, CouponRequest request) {
        Coupon coupon = findOrThrow(id);
        String normalizedCode = couponCalculator.normalizeCode(request.code());
        validateDiscountValue(request.discountType(), request.discountValue(), request.maxDiscountAmount());

        if (!coupon.getCode().equals(normalizedCode) && couponRepository.existsByCode(normalizedCode)) {
            throw new ConflictException("Coupon code '" + normalizedCode + "' already exists");
        }

        applyRequest(coupon, normalizedCode, request);
        return CouponResponse.from(couponRepository.saveAndFlush(coupon));
    }

    @Override
    public List<CouponResponse> getAllCoupons() {
        return couponRepository.findAllByOrderByCreatedAtDescIdDesc().stream()
                .map(CouponResponse::from)
                .toList();
    }

    @Override
    public CouponResponse getCouponById(Long id) {
        return CouponResponse.from(findOrThrow(id));
    }

    @Override
    @Transactional
    public CouponResponse setCouponActive(Long id, boolean active) {
        Coupon coupon = findOrThrow(id);
        coupon.setActive(active);
        return CouponResponse.from(couponRepository.saveAndFlush(coupon));
    }

    private Coupon findOrThrow(Long id) {
        return couponRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Coupon", id));
    }

    private void validateDiscountValue(DiscountType type, BigDecimal value, BigDecimal maxDiscountAmount) {
        if (type == DiscountType.PERCENTAGE && value.compareTo(ONE_HUNDRED) > 0) {
            throw new IllegalArgumentException("Percentage discount value must not exceed 100");
        }
        if (type == DiscountType.FIXED && maxDiscountAmount != null) {
            throw new IllegalArgumentException("maxDiscountAmount is not allowed for FIXED coupons");
        }
    }

    private void applyRequest(Coupon coupon, String normalizedCode, CouponRequest request) {
        coupon.setCode(normalizedCode);
        coupon.setDiscountType(request.discountType());
        coupon.setDiscountValue(request.discountValue().setScale(2, RoundingMode.HALF_UP));
        coupon.setMinOrderAmount(
                request.minOrderAmount() != null
                        ? request.minOrderAmount().setScale(2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        coupon.setMaxDiscountAmount(
                request.maxDiscountAmount() != null ? request.maxDiscountAmount().setScale(2, RoundingMode.HALF_UP) : null);
        coupon.setUsageLimit(request.usageLimit());
        coupon.setActive(request.active() != null ? request.active() : true);
        coupon.setExpiresAt(request.expiresAt());
    }
}
