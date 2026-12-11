package com.carboncredit.exception;

/**
 * Thrown when wallet verification fails due to missing, expired, or invalid challenge,
 * signature mismatch, or address collision.
 */
public class InvalidWalletVerificationException extends RuntimeException {

    public InvalidWalletVerificationException(String message) {
        super(message);
    }

    public InvalidWalletVerificationException(String message, Throwable cause) {
        super(message, cause);
    }
}
