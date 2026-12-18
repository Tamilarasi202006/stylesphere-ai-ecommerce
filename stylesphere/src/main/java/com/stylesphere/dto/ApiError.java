package com.stylesphere.dto;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Standard error body returned by every failed API call.
 * A record is an immutable data holder: once created, it can't change.
 * It is only a data carrier; the logic that builds it lives in GlobalExceptionHandler.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)   // leave out fields that are null
public record ApiError(
        Instant timestamp,        // when the error happened
        int status,               // HTTP status code, e.g. 404
        String error,             // status text, e.g. "Not Found"
        String message,           // human-readable explanation
        String path,              // which URL was called
        List<String> details      // per-field problems for validation errors, else null
) {
    /** Shortcut for errors without per-field details. */
    public static ApiError of(int status, String error, String message, String path) {
        return new ApiError(Instant.now(), status, error, message, path, null);
    }
}