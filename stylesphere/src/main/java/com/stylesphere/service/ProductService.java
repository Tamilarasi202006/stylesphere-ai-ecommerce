package com.stylesphere.service;

import com.stylesphere.dto.*;
import org.springframework.data.domain.Pageable;

public interface ProductService {
    PageResponse<ProductResponse> findAll(Long categoryId, Pageable pageable);
    ProductResponse findById(Long id);
    ProductResponse create(ProductRequest request);
    ProductResponse update(Long id, ProductRequest request);
    void delete(Long id);
}