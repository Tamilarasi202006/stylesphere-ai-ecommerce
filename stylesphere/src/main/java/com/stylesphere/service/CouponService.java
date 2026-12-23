package com.stylesphere.service;

import com.stylesphere.dto.CouponPreviewResponse;
import com.stylesphere.dto.CouponRequest;
import com.stylesphere.dto.CouponResponse;
import com.stylesphere.dto.CouponValidateRequest;
import java.util.List;

/**
 * Business operations for validating customer coupons and managing admin coupons.
 */
public interface CouponService {

    CouponPreviewResponse validateCoupon(String userEmail, CouponValidateRequest request);

    CouponResponse createCoupon(CouponRequest request);

    CouponResponse updateCoupon(Long id, CouponRequest request);

    List<CouponResponse> getAllCoupons();

    CouponResponse getCouponById(Long id);

    CouponResponse setCouponActive(Long id, boolean active);
}
