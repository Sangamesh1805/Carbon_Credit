package com.carboncredit.dto;

import com.carboncredit.entity.EmissionReading;
import com.carboncredit.entity.enums.ValidationStatus;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * DTO for company emission readings.
 * Contains reading values and validation status.
 */
public class CompanyEmissionReadingResponse {

    private Long id;
    private Long deviceInternalId;
    private String deviceId;
    private String deviceName;
    private BigDecimal co2Ppm;
    private Integer rawAdc;
    private Integer voltageMv;
    private BigDecimal flowRate;
    private BigDecimal estimatedKgCo2;
    private Instant timestamp;
    private ValidationStatus validationStatus;
    private String validationReason;

    public CompanyEmissionReadingResponse() {}

    public static CompanyEmissionReadingResponse fromEntity(EmissionReading reading) {
        if (reading == null) return null;
        CompanyEmissionReadingResponse r = new CompanyEmissionReadingResponse();
        r.id = reading.getId();
        if (reading.getDevice() != null) {
            r.deviceInternalId = reading.getDevice().getId();
            r.deviceId = reading.getDevice().getDeviceId();
            r.deviceName = reading.getDevice().getName();
        }
        r.co2Ppm = reading.getCo2Ppm();
        r.rawAdc = reading.getRawAdc();
        r.voltageMv = reading.getVoltageMv();
        r.flowRate = reading.getFlowRate();
        r.estimatedKgCo2 = reading.getEstimatedKgCo2();
        r.timestamp = reading.getTimestamp();
        r.validationStatus = reading.getValidationStatus();
        r.validationReason = reading.getValidationReason();
        return r;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getDeviceInternalId() { return deviceInternalId; }
    public void setDeviceInternalId(Long deviceInternalId) { this.deviceInternalId = deviceInternalId; }

    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    public String getDeviceName() { return deviceName; }
    public void setDeviceName(String deviceName) { this.deviceName = deviceName; }

    public BigDecimal getCo2Ppm() { return co2Ppm; }
    public void setCo2Ppm(BigDecimal co2Ppm) { this.co2Ppm = co2Ppm; }

    public Integer getRawAdc() { return rawAdc; }
    public void setRawAdc(Integer rawAdc) { this.rawAdc = rawAdc; }

    public Integer getVoltageMv() { return voltageMv; }
    public void setVoltageMv(Integer voltageMv) { this.voltageMv = voltageMv; }

    public BigDecimal getFlowRate() { return flowRate; }
    public void setFlowRate(BigDecimal flowRate) { this.flowRate = flowRate; }

    public BigDecimal getEstimatedKgCo2() { return estimatedKgCo2; }
    public void setEstimatedKgCo2(BigDecimal estimatedKgCo2) { this.estimatedKgCo2 = estimatedKgCo2; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }

    public ValidationStatus getValidationStatus() { return validationStatus; }
    public void setValidationStatus(ValidationStatus validationStatus) { this.validationStatus = validationStatus; }

    public String getValidationReason() { return validationReason; }
    public void setValidationReason(String validationReason) { this.validationReason = validationReason; }
}
