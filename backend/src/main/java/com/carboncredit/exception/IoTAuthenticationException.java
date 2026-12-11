package com.carboncredit.exception;

import org.springframework.security.core.AuthenticationException;

/**
 * Exception thrown when IoT device authentication fails.
 *
 * Mapped to HTTP 401 Unauthorized.
 * The message should remain generic to prevent leaking whether a deviceId exists
 * or which specific check failed.
 */
public class IoTAuthenticationException extends AuthenticationException {

    public IoTAuthenticationException(String message) {
        super(message);
    }

    public IoTAuthenticationException(String message, Throwable cause) {
        super(message, cause);
    }
}
