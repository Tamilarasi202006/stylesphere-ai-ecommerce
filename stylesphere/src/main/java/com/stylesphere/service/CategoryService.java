package com.stylesphere.service;

import com.stylesphere.dto.CategoryRequest;
import com.stylesphere.dto.CategoryResponse;
import java.util.List;

// The contract for category business operations.
// Controllers call these methods; CategoryServiceImpl does the actual work.
public interface CategoryService {

    List<CategoryResponse> findAll();

    CategoryResponse findById(Long id);

    CategoryResponse create(CategoryRequest request);

    CategoryResponse update(Long id, CategoryRequest request);

    void delete(Long id);
}