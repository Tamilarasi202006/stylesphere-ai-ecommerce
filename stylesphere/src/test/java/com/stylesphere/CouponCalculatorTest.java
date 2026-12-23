package com.stylesphere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.stylesphere.entity.Coupon;
import com.stylesphere.entity.DiscountType;
import com.stylesphere.exception.ConflictException;
import com.stylesphere.service.CouponCalculator;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for CouponCalculator covering discount math, caps, rounding,
 * code normalization, and all eligibility rules.
 */
class CouponCalculatorTest {

    private final CouponCalculator calculator = new CouponCalculator();
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 23, 13, 0);

    @Test
    void normalizeCodeTrimsAndUppercases() {
        assertEquals("SAVE20", calculator.normalizeCode("  save20  "));
        assertNull(calculator.normalizeCode("   "));
        assertNull(calculator.normalizeCode(null));
    }

    @Test
    void percentageDiscountCalculatesAndRoundsHalfUp() {
        Coupon c = percentageCoupon("SAVE15", "15.00", null);
        assertEquals(new BigDecimal("15.00"), calculator.calculateDiscount(c, new BigDecimal("100.00")));
        // 33.33 * 15% = 4.9995 -> 5.00 (HALF_UP)
        assertEquals(new BigDecimal("5.00"), calculator.calculateDiscount(c, new BigDecimal("33.33")));
    }

    @Test
    void percentageDiscountRespectsMaxDiscountCap() {
        Coupon c = percentageCoupon("CAP50", "50.00", new BigDecimal("40.00"));
        assertEquals(new BigDecimal("40.00"), calculator.calculateDiscount(c, new BigDecimal("200.00")));
        assertEquals(new BigDecimal("160.00"),
                calculator.calculateFinalAmount(new BigDecimal("200.00"), new BigDecimal("40.00")));
    }

    @Test
    void fixedDiscountLargerThanSubtotalClampsToZeroTotal() {
        Coupon c = new Coupon();
        c.setCode("FLAT500");
        c.setDiscountType(DiscountType.FIXED);
        c.setDiscountValue(new BigDecimal("500.00"));

        BigDecimal discount = calculator.calculateDiscount(c, new BigDecimal("120.00"));
        assertEquals(new BigDecimal("120.00"), discount);
        assertEquals(new BigDecimal("0.00"),
                calculator.calculateFinalAmount(new BigDecimal("120.00"), discount));
    }

    @Test
    void hundredPercentCouponProducesZeroTotal() {
        Coupon c = percentageCoupon("FREE100", "100.00", null);
        BigDecimal discount = calculator.calculateDiscount(c, new BigDecimal("89.99"));
        assertEquals(new BigDecimal("89.99"), discount);
        assertEquals(new BigDecimal("0.00"),
                calculator.calculateFinalAmount(new BigDecimal("89.99"), discount));
    }

    @Test
    void validateEligibilityRejectsExpiredInactiveExhaustedAndBelowMinimum() {
        Coupon expired = percentageCoupon("OLD", "10.00", null);
        expired.setExpiresAt(now.minusMinutes(1));
        assertThrows(ConflictException.class,
                () -> calculator.validateEligibility(expired, new BigDecimal("100.00"), now));

        Coupon inactive = percentageCoupon("OFF", "10.00", null);
        inactive.setActive(false);
        assertThrows(ConflictException.class,
                () -> calculator.validateEligibility(inactive, new BigDecimal("100.00"), now));

        Coupon exhausted = percentageCoupon("MAXED", "10.00", null);
        exhausted.setUsageLimit(5);
        exhausted.setUsedCount(5);
        assertThrows(ConflictException.class,
                () -> calculator.validateEligibility(exhausted, new BigDecimal("100.00"), now));

        Coupon minOrder = percentageCoupon("MIN200", "10.00", null);
        minOrder.setMinOrderAmount(new BigDecimal("200.00"));
        assertThrows(ConflictException.class,
                () -> calculator.validateEligibility(minOrder, new BigDecimal("199.99"), now));
    }

    private Coupon percentageCoupon(String code, String value, BigDecimal maxDiscount) {
        Coupon c = new Coupon();
        c.setCode(code);
        c.setDiscountType(DiscountType.PERCENTAGE);
        c.setDiscountValue(new BigDecimal(value));
        c.setMaxDiscountAmount(maxDiscount);
        c.setActive(true);
        c.setUsedCount(0);
        return c;
    }
}
