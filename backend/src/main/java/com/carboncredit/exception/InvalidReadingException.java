package com.carboncredit.exception;

/**
 * Exception thrown when an incoming IoT reading request contains malformed
 * or invalid input that violates basic protocol contracts.
 *
 * Mapped to HTTP 400 Bad Request.
 */
public class InvalidReadingException extends RuntimeException {

    public InvalidReadingException(String message) {
        super(message);
    }

    public InvalidReadingException(String message, Throwable cause) {
        super(message, cause);
    }
}
