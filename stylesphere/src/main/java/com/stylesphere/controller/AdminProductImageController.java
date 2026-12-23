package com.stylesphere.controller;

import com.stylesphere.dto.ProductResponse;
import com.stylesphere.service.ProductImageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * ADMIN-only endpoint for uploading product images.
 * Protected by SecurityConfig's /api/admin/** hasRole("ADMIN") rule.
 */
@RestController
@RequestMapping("/api/admin/products")
@RequiredArgsConstructor
public class AdminProductImageController {

    private final ProductImageService productImageService;

    @PostMapping(value = "/{productId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProductResponse uploadImage(
            @PathVariable Long productId,
            @RequestParam("file") MultipartFile file) {
        return productImageService.uploadProductImage(productId, file);
    }
}
