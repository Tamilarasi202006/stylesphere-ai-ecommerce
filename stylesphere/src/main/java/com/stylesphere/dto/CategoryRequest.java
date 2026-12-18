package com.stylesphere.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * DTO used when creating or updating a category.
 * The client sends only the required data, not the entity itself.
 */
@Getter
@Setter
@NoArgsConstructor
public class CategoryRequest {

    @NotBlank(message = "Category name is required.")
    @Size(min = 2, max = 80, message = "Category name must be between 2 and 80 characters.")
    private String name;

    @Size(max = 500, message = "Description cannot exceed 500 characters.")
    private String description;

    @Size(max = 500, message = "Image URL cannot exceed 500 characters.")
    @Pattern(
        regexp = "^(https?://\\S+)?$",
        message = "Image URL must be a valid HTTP or HTTPS URL."
    )
    private String imageUrl;
}