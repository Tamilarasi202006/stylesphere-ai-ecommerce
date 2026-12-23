package com.stylesphere.service;

import com.stylesphere.dto.ProductResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * Business operation for uploading and replacing a product's image.
 */
public interface ProductImageService {

    ProductResponse uploadProductImage(Long productId, MultipartFile file);
}
