package com.carboncredit.exception;

/**
 * Thrown when no applicable monthly emission limit is found for a company
 * covering the required settlement period.
 */
public class EmissionLimitNotFoundException extends RuntimeException {

    public EmissionLimitNotFoundException(String message) {
        super(message);
    }

    public EmissionLimitNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
