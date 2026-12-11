package com.carboncredit.exception;

/**
 * Thrown when a credit operation (transfer, retirement, accounting reconciliation)
 * fails business validation or on-chain verification.
 */
public class InvalidCreditOperationException extends RuntimeException {

    public InvalidCreditOperationException(String message) {
        super(message);
    }

    public InvalidCreditOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
