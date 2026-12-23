package com.stylesphere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stylesphere.dto.CartItemResponse;
import com.stylesphere.dto.CartResponse;
import com.stylesphere.dto.CouponPreviewResponse;
import com.stylesphere.dto.CouponValidateRequest;
import com.stylesphere.entity.Coupon;
import com.stylesphere.entity.DiscountType;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.CouponRepository;
import com.stylesphere.service.CartService;
import com.stylesphere.service.CouponCalculator;
import com.stylesphere.service.impl.CouponServiceImpl;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for CouponServiceImpl proving validateCoupon uses the server-side cart subtotal,
 * never locks the coupon row, returns valid=false on empty cart / invalid rules, and throws 404 when missing.
 */
@ExtendWith(MockitoExtension.class)
class CouponServiceImplTest {

    @Mock
    private CouponRepository couponRepository;

    @Mock
    private CartService cartService;

    @Spy
    private CouponCalculator couponCalculator = new CouponCalculator();

    @InjectMocks
    private CouponServiceImpl couponService;

    @Test
    void validateCouponUsesServerSideCartTotalAndNeverLocksOrIncrements() {
        Coupon c = activePercentageCoupon("SAVE20", "20.00");
        c.setMinOrderAmount(new BigDecimal("100.00"));
        when(cartService.getCart("alice@example.com")).thenReturn(cartWithTotal("200.00"));
        when(couponRepository.findByCode("SAVE20")).thenReturn(Optional.of(c));

        CouponPreviewResponse preview = couponService.validateCoupon(
                "alice@example.com",
                new CouponValidateRequest("  save20  "));

        assertTrue(preview.valid());
        assertEquals("SAVE20", preview.code());
        assertEquals(new BigDecimal("200.00"), preview.subtotal());
        assertEquals(new BigDecimal("40.00"), preview.discountAmount());
        assertEquals(new BigDecimal("160.00"), preview.totalAfterDiscount());
        assertEquals(0, c.getUsedCount());
        verify(couponRepository, never()).findByCodeForUpdate("SAVE20");
    }

    @Test
    void validateCouponReturnsInvalidPreviewWhenCartIsEmpty() {
        when(cartService.getCart("alice@example.com"))
                .thenReturn(new CartResponse(List.of(), 0, new BigDecimal("0.00")));

        CouponPreviewResponse preview = couponService.validateCoupon(
                "alice@example.com",
                new CouponValidateRequest("SAVE20"));

        assertFalse(preview.valid());
        assertEquals(new BigDecimal("0.00"), preview.subtotal());
        assertEquals(new BigDecimal("0.00"), preview.discountAmount());
        assertEquals(new BigDecimal("0.00"), preview.totalAfterDiscount());
        assertEquals("Your cart is empty", preview.message());
        verify(couponRepository, never()).findByCode("SAVE20");
    }

    @Test
    void validateCouponReturnsInvalidPreviewForExpiredInactiveExhaustedAndBelowMin() {
        when(cartService.getCart("alice@example.com")).thenReturn(cartWithTotal("200.00"));

        Coupon expired = activePercentageCoupon("EXPIRED10", "10.00");
        expired.setExpiresAt(LocalDateTime.now().minusDays(1));
        when(couponRepository.findByCode("EXPIRED10")).thenReturn(Optional.of(expired));
        assertFalse(couponService.validateCoupon("alice@example.com", new CouponValidateRequest("EXPIRED10")).valid());

        Coupon inactive = activePercentageCoupon("OFF10", "10.00");
        inactive.setActive(false);
        when(couponRepository.findByCode("OFF10")).thenReturn(Optional.of(inactive));
        assertFalse(couponService.validateCoupon("alice@example.com", new CouponValidateRequest("OFF10")).valid());

        Coupon exhausted = activePercentageCoupon("MAXED", "10.00");
        exhausted.setUsageLimit(3);
        exhausted.setUsedCount(3);
        when(couponRepository.findByCode("MAXED")).thenReturn(Optional.of(exhausted));
        assertFalse(couponService.validateCoupon("alice@example.com", new CouponValidateRequest("MAXED")).valid());

        Coupon minOrder = activePercentageCoupon("MIN500", "15.00");
        minOrder.setMinOrderAmount(new BigDecimal("500.00"));
        when(couponRepository.findByCode("MIN500")).thenReturn(Optional.of(minOrder));
        assertFalse(couponService.validateCoupon("alice@example.com", new CouponValidateRequest("MIN500")).valid());
    }

    @Test
    void validateCouponThrowsNotFoundWhenCodeMissing() {
        when(cartService.getCart("alice@example.com")).thenReturn(cartWithTotal("100.00"));
        when(couponRepository.findByCode("NOPE")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                couponService.validateCoupon("alice@example.com", new CouponValidateRequest("NOPE")));
    }

    private CartResponse cartWithTotal(String total) {
        BigDecimal amount = new BigDecimal(total);
        CartItemResponse item = new CartItemResponse(
                10L, "Linen Blazer", amount, BigDecimal.ZERO, 1, amount);
        return new CartResponse(List.of(item), 1, amount);
    }

    private Coupon activePercentageCoupon(String code, String value) {
        Coupon c = new Coupon();
        c.setId(1L);
        c.setCode(code);
        c.setDiscountType(DiscountType.PERCENTAGE);
        c.setDiscountValue(new BigDecimal(value));
        c.setMinOrderAmount(BigDecimal.ZERO);
        c.setUsedCount(0);
        c.setActive(true);
        return c;
    }
}
