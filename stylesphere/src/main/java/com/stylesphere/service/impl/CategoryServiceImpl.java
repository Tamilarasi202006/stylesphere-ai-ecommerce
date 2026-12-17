package com.stylesphere.service.impl;

import com.stylesphere.dto.*;
import com.stylesphere.entity.Category;
import com.stylesphere.exception.*;
import com.stylesphere.repository.*;
import com.stylesphere.service.CategoryService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor                 // constructor injection
@Transactional(readOnly = true)
public class CategoryServiceImpl implements CategoryService {
    private final CategoryRepository categories;
    private final ProductRepository products;

    @Override
    public List<CategoryResponse> findAll() {
        return categories.findAll().stream().map(CategoryResponse::from).toList();
    }

    @Override
    public CategoryResponse findById(Long id) {
        return CategoryResponse.from(get(id));
    }

    @Override
    @Transactional
    public CategoryResponse create(CategoryRequest r) {
        if (categories.existsByNameIgnoreCase(r.getName().trim())) {
            throw new ConflictException("Category already exists");
        }
        Category c = new Category();
        apply(c, r);
        return CategoryResponse.from(categories.save(c));
    }

    @Override
    @Transactional
    public CategoryResponse update(Long id, CategoryRequest r) {
        Category c = get(id);
        if (categories.existsByNameIgnoreCaseAndIdNot(r.getName().trim(), id)) {
            throw new ConflictException("Category already exists");
        }
        apply(c, r);
        return CategoryResponse.from(c);   // saved automatically at commit
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Category c = get(id);
        if (products.existsByCategoryId(id)) {
            throw new ConflictException("Category still has products");
        }
        categories.delete(c);
    }

    private Category get(Long id) {
        return categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Category", id));
    }

    private void apply(Category c, CategoryRequest r) {
        c.setName(r.getName().trim());
        c.setDescription(r.getDescription());
        c.setImageUrl(r.getImageUrl());
    }
}