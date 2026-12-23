package com.stylesphere.controller;

import com.stylesphere.dto.CouponActiveRequest;
import com.stylesphere.dto.CouponRequest;
import com.stylesphere.dto.CouponResponse;
import com.stylesphere.service.CouponService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes ADMIN-only coupon management endpoints under /api/admin/coupons.
 * Protected by SecurityConfig's /api/admin/** hasRole("ADMIN") rule.
 */
@RestController
@RequestMapping("/api/admin/coupons")
@RequiredArgsConstructor
public class AdminCouponController {

    private final CouponService couponService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CouponResponse create(@Valid @RequestBody CouponRequest request) {
        return couponService.createCoupon(request);
    }

    @GetMapping
    public List<CouponResponse> listAll() {
        return couponService.getAllCoupons();
    }

    @GetMapping("/{id}")
    public CouponResponse getOne(@PathVariable Long id) {
        return couponService.getCouponById(id);
    }

    @PutMapping("/{id}")
    public CouponResponse update(@PathVariable Long id, @Valid @RequestBody CouponRequest request) {
        return couponService.updateCoupon(id, request);
    }

    @PatchMapping("/{id}/active")
    public CouponResponse setActive(@PathVariable Long id, @Valid @RequestBody CouponActiveRequest request) {
        return couponService.setCouponActive(id, request.active());
    }
}
