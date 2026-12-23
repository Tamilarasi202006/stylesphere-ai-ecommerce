package com.stylesphere.exception;

/**
 * Thrown when the FastAPI AI microservice is unreachable, times out, or returns a 5xx error.
 */
public class AiServiceUnavailableException extends RuntimeException {

    public AiServiceUnavailableException(String message) {
        super(message);
    }

    public AiServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
