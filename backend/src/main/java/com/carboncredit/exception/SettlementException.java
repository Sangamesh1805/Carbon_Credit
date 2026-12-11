package com.carboncredit.exception;

/**
 * Thrown when an error occurs during settlement calculation or processing.
 */
public class SettlementException extends RuntimeException {

    public SettlementException(String message) {
        super(message);
    }

    public SettlementException(String message, Throwable cause) {
        super(message, cause);
    }
}
