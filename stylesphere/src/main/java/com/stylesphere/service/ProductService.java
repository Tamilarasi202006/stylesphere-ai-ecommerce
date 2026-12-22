package com.stylesphere.service;

import com.stylesphere.dto.*;
import java.math.BigDecimal;
import org.springframework.data.domain.Pageable;

public interface ProductService {
    PageResponse<ProductResponse> findAll(Long categoryId, Pageable pageable);

    PageResponse<ProductResponse> search(
            String q,
            Long categoryId,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String color,
            String productSize,
            String brand,
            String sort,
            int page,
            int size);

    ProductResponse findById(Long id);
    ProductResponse create(ProductRequest request);
    ProductResponse update(Long id, ProductRequest request);
    void delete(Long id);
}