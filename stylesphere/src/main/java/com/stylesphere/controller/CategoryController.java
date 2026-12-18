package com.stylesphere.controller;

import com.stylesphere.dto.CategoryRequest;
import com.stylesphere.dto.CategoryResponse;
import com.stylesphere.service.CategoryService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;


// Handles HTTP requests under /api/categories.
// It only translates between HTTP and the service; the rules live in the service.
@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService service;

    // GET /api/categories -> list all categories
    @GetMapping
    public List<CategoryResponse> all() {
        return service.findAll();
    }

    // GET /api/categories/5 -> one category
    @GetMapping("/{id}")
    public CategoryResponse one(@PathVariable Long id) {
        return service.findById(id);
    }

    // POST /api/categories -> create; returns 201 Created
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse create(@Valid @RequestBody CategoryRequest request) {
        return service.create(request);
    }

    // PUT /api/categories/5 -> replace the category's details
    @PutMapping("/{id}")
    public CategoryResponse update(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        return service.update(id, request);
    }

    // DELETE /api/categories/5 -> remove; returns 204 No Content
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}