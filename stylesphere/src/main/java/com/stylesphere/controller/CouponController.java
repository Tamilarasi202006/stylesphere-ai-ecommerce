package com.stylesphere.controller;

import com.stylesphere.dto.CouponPreviewResponse;
import com.stylesphere.dto.CouponValidateRequest;
import com.stylesphere.service.CouponService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes authenticated customer coupon preview endpoint under /api/coupons.
 */
@RestController
@RequestMapping("/api/coupons")
@RequiredArgsConstructor
public class CouponController {

    private final CouponService couponService;

    /** POST /api/coupons/validate -> previews discount and final amount without consuming usage. */
    @PostMapping("/validate")
    public CouponPreviewResponse validate(@Valid @RequestBody CouponValidateRequest request) {
        return couponService.validateCoupon(request);
    }
}
