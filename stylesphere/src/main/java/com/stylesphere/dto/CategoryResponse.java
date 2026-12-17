package com.stylesphere.dto;

import com.stylesphere.entity.Category;

// The data sent back to the client. It has no validation,
// because it describes output, not input.
public record CategoryResponse(Long id, String name, String description, String imageUrl) {

    // Converts a database entity into the response shape.
    // The entity is never sent directly, so internal fields stay private.
    public static CategoryResponse from(Category c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getDescription(), c.getImageUrl());
    }
}