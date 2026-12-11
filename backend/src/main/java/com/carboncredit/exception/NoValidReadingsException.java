package com.carboncredit.exception;

/**
 * Thrown when a company has no valid emission readings during the settlement period,
 * and the configured policy does not permit treating the absence of measurements as zero emissions.
 */
public class NoValidReadingsException extends RuntimeException {

    public NoValidReadingsException(String message) {
        super(message);
    }

    public NoValidReadingsException(String message, Throwable cause) {
        super(message, cause);
    }
}
