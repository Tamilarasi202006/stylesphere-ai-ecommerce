package com.stylesphere.service.impl;

import com.stylesphere.dto.ProductResponse;
import com.stylesphere.entity.Product;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.ProductRepository;
import com.stylesphere.service.ProductImageService;
import com.stylesphere.service.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Handles storing a new product image, updating Product.imageUrl,
 * and removing the previous local file (only if it starts with /uploads/).
 */
@Service
@RequiredArgsConstructor
public class ProductImageServiceImpl implements ProductImageService {

    private static final String PRODUCTS_FOLDER = "products";

    private final ProductRepository productRepository;
    private final StorageService storageService;

    @Override
    @Transactional
    public ProductResponse uploadProductImage(Long productId, MultipartFile file) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", productId));

        String oldImageUrl = product.getImageUrl();
        String newImageUrl = storageService.store(file, PRODUCTS_FOLDER);

        product.setImageUrl(newImageUrl);
        Product saved;
        try {
            saved = productRepository.saveAndFlush(product);
        } catch (RuntimeException ex) {
            // Avoid leaving an orphaned file on disk if the DB update fails
            storageService.deleteByUrl(newImageUrl);
            throw ex;
        }

        // Delete the old file only if it was stored locally under /uploads/
        if (oldImageUrl != null && oldImageUrl.startsWith(LocalStorageService.LOCAL_URL_PREFIX)) {
            storageService.deleteByUrl(oldImageUrl);
        }

        return ProductResponse.from(saved);
    }
}
