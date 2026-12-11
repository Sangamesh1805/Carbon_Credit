package com.carboncredit.dto;

import com.carboncredit.entity.enums.ValidationStatus;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Safe response returned to IoT devices / callers after ingestion.
 *
 * Never exposes:
 * - deviceSecret
 * - deviceSecretHash
 * - internal credentials
 * - internal company identifiers/secrets
 */
public class IoTReadingResponse {

    private Long readingId;
    private String deviceId;
    private Instant timestamp;
    private ValidationStatus validationStatus;
    private BigDecimal estimatedKgCo2;
    private String validationReason;
    private Integer rawAdc;
    private Integer voltageMv;

    public IoTReadingResponse() {}

    public IoTReadingResponse(Long readingId, String deviceId, Instant timestamp,
                              ValidationStatus validationStatus, BigDecimal estimatedKgCo2,
                              String validationReason) {
        this(readingId, deviceId, timestamp, validationStatus, estimatedKgCo2, validationReason, null, null);
    }

    public IoTReadingResponse(Long readingId, String deviceId, Instant timestamp,
                              ValidationStatus validationStatus, BigDecimal estimatedKgCo2,
                              String validationReason, Integer rawAdc, Integer voltageMv) {
        this.readingId = readingId;
        this.deviceId = deviceId;
        this.timestamp = timestamp;
        this.validationStatus = validationStatus;
        this.estimatedKgCo2 = estimatedKgCo2;
        this.validationReason = validationReason;
        this.rawAdc = rawAdc;
        this.voltageMv = voltageMv;
    }

    public Long getReadingId() {
        return readingId;
    }

    public void setReadingId(Long readingId) {
        this.readingId = readingId;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public ValidationStatus getValidationStatus() {
        return validationStatus;
    }

    public void setValidationStatus(ValidationStatus validationStatus) {
        this.validationStatus = validationStatus;
    }

    public BigDecimal getEstimatedKgCo2() {
        return estimatedKgCo2;
    }

    public void setEstimatedKgCo2(BigDecimal estimatedKgCo2) {
        this.estimatedKgCo2 = estimatedKgCo2;
    }

    public String getValidationReason() {
        return validationReason;
    }

    public void setValidationReason(String validationReason) {
        this.validationReason = validationReason;
    }

    public Integer getRawAdc() {
        return rawAdc;
    }

    public void setRawAdc(Integer rawAdc) {
        this.rawAdc = rawAdc;
    }

    public Integer getVoltageMv() {
        return voltageMv;
    }

    public void setVoltageMv(Integer voltageMv) {
        this.voltageMv = voltageMv;
    }
}
