package com.carboncredit.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Payload sent by IoT device (ESP32 / simulator) for emission ingestion.
 *
 * NOTE: The request MUST NOT accept client-supplied values for:
 * - companyId
 * - flowRate
 * - estimatedKgCo2
 * - emissionKg
 * - emissionTonnes
 * These are resolved or calculated authoritatively on the backend.
 * JsonIgnoreProperties(ignoreUnknown = true) ensures unknown client fields are safely ignored.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class IoTReadingRequest {

    private String deviceId;

    private String deviceSecret;

    private BigDecimal co2Ppm;

    private Integer rawAdc;

    private Integer voltageMv;

    private Instant timestamp;

    public IoTReadingRequest() {}

    public IoTReadingRequest(String deviceId, String deviceSecret, BigDecimal co2Ppm, Instant timestamp) {
        this.deviceId = deviceId;
        this.deviceSecret = deviceSecret;
        this.co2Ppm = co2Ppm;
        this.timestamp = timestamp;
    }

    public IoTReadingRequest(String deviceId, String deviceSecret, BigDecimal co2Ppm, Integer rawAdc, Integer voltageMv, Instant timestamp) {
        this.deviceId = deviceId;
        this.deviceSecret = deviceSecret;
        this.co2Ppm = co2Ppm;
        this.rawAdc = rawAdc;
        this.voltageMv = voltageMv;
        this.timestamp = timestamp;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public String getDeviceSecret() {
        return deviceSecret;
    }

    public void setDeviceSecret(String deviceSecret) {
        this.deviceSecret = deviceSecret;
    }

    public BigDecimal getCo2Ppm() {
        return co2Ppm;
    }

    public void setCo2Ppm(BigDecimal co2Ppm) {
        this.co2Ppm = co2Ppm;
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

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
}
