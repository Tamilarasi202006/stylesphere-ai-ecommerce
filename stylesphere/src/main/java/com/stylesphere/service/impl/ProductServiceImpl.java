package com.stylesphere.service.impl;

import com.stylesphere.dto.*;
import com.stylesphere.entity.Product;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.*;
import com.stylesphere.service.ProductService;
import java.math.BigDecimal;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {
    private static final int MAX_PAGE_SIZE = 50;
    private static final String ALLOWED_SORTS =
            "newest, oldest, price_asc, price_desc, rating_desc, name_asc, name_desc";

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
    public PageResponse<ProductResponse> search(
            String q,
            Long categoryId,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            String color,
            String productSize,
            String brand,
            String sort,
            int page,
            int size) {
        if (page < 0) {
            throw new IllegalArgumentException("page must be >= 0");
        }
        if (minPrice != null && minPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("minPrice must be >= 0");
        }
        if (maxPrice != null && maxPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("maxPrice must be >= 0");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new IllegalArgumentException("minPrice must not exceed maxPrice");
        }

        int clampedSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String normalizedQ = normalize(q);
        String normalizedColor = normalize(color);
        String normalizedProductSize = normalize(productSize);
        String normalizedBrand = normalize(brand);
        String normalizedSort = normalize(sort);
        String sortKey = normalizedSort == null ? "newest" : normalizedSort.toLowerCase(Locale.ROOT);

        Page<Product> result;
        if ("rating_desc".equals(sortKey)) {
            Pageable pageable = PageRequest.of(page, clampedSize);
            result = products.searchProductsOrderByRatingDesc(
                    normalizedQ, categoryId, minPrice, maxPrice,
                    normalizedColor, normalizedProductSize, normalizedBrand, pageable);
        } else {
            Sort resolvedSort = resolveSort(sortKey);
            Pageable pageable = PageRequest.of(page, clampedSize, resolvedSort);
            result = products.searchProducts(
                    normalizedQ, categoryId, minPrice, maxPrice,
                    normalizedColor, normalizedProductSize, normalizedBrand, pageable);
        }

        return PageResponse.from(result.map(ProductResponse::from));
    }

    private Sort resolveSort(String sortKey) {
        return switch (sortKey) {
            case "price_asc" -> Sort.by(Sort.Order.asc("price"), Sort.Order.asc("id"));
            case "price_desc" -> Sort.by(Sort.Order.desc("price"), Sort.Order.desc("id"));
            case "name_asc" -> Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));
            case "name_desc" -> Sort.by(Sort.Order.desc("name"), Sort.Order.desc("id"));
            case "oldest" -> Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"));
            case "newest" -> Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
            default -> throw new IllegalArgumentException(
                    "Invalid sort value '" + sortKey + "'. Allowed values: " + ALLOWED_SORTS);
        };
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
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
