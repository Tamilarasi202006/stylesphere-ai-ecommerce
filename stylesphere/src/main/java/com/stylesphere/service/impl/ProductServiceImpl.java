package com.stylesphere.service.impl;

import com.stylesphere.dto.*;
import com.stylesphere.entity.Product;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.*;
import com.stylesphere.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {
    private final ProductRepository products;
    private final CategoryRepository categories;

    @Override
    public PageResponse<ProductResponse> findAll(Long categoryId, Pageable pageable) {
        Page<Product> page = categoryId == null
                ? products.findAll(pageable)
                : products.findByCategoryId(categoryId, pageable);
        return PageResponse.from(page.map(ProductResponse::from));
    }

    @Override
    public ProductResponse findById(Long id) {
        return ProductResponse.from(get(id));
    }

    @Override
    @Transactional
    public ProductResponse create(ProductRequest request) {
        return save(new Product(), request);
    }

    @Override
    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        return save(get(id), request);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        products.delete(get(id));
    }

    private Product get(Long id) {
        return products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product", id));
    }

    private ProductResponse save(Product p, ProductRequest r) {
        p.setCategory(categories.findById(r.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category", r.categoryId())));
        p.setName(r.name().trim());
        p.setDescription(r.description());
        p.setPrice(r.price());
        p.setDiscount(r.discount());
        p.setStock(r.stock());
        p.setBrand(r.brand().trim());
        p.setColor(r.color());
        p.setSize(r.size());
        p.setImageUrl(r.imageUrl());
        return ProductResponse.from(products.saveAndFlush(p));  // flush so timestamps are current
    }
}
