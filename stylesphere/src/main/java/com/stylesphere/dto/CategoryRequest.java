package com.stylesphere.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// The body a client sends when creating or updating a category.
// It is not the entity: the client never sends id, so it can't be set from outside.
@Getter @Setter @NoArgsConstructor
public class CategoryRequest {

    // Required. @NotBlank rejects null, "" and "   " (spaces only).
    @NotBlank(message = "name is required")
    @Size(max = 80, message = "name must be at most 80 characters")
    private String name;

    // Optional. Null is allowed, so only the length is checked.
    @Size(max = 500, message = "description must be at most 500 characters")
    private String description;

    // Optional. Jakarta has no built-in URL check, so this regex accepts
    // only text starting with http:// or https://. Null passes.
    @Size(max = 500, message = "imageUrl must be at most 500 characters")
    @Pattern(regexp = "^https?://\\S+$", message = "imageUrl must be a valid http or https URL")
    private String imageUrl;
}