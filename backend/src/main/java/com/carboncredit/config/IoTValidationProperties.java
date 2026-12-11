package com.carboncredit.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

/**
 * Configuration properties for IoT sensor reading validation.
 * Configured under app.iot.validation in application.yml.
 */
@Configuration
@ConfigurationProperties(prefix = "app.iot.validation")
public class IoTValidationProperties {

    /**
     * Minimum acceptable prototype CO2 ppm bound (default: 300.0).
     */
    private BigDecimal co2MinPpm = new BigDecimal("300.0");

    /**
     * Maximum acceptable prototype CO2 ppm bound (default: 10000.0).
     */
    private BigDecimal co2MaxPpm = new BigDecimal("10000.0");

    /**
     * Maximum allowable sudden jump in CO2 ppm between consecutive readings (default: 1000.0).
     */
    private BigDecimal maxCo2JumpPpm = new BigDecimal("1000.0");

    /**
     * Clock skew tolerance for incoming future timestamps in seconds (default: 60s).
     */
    private long clockSkewToleranceSeconds = 60L;

    /**
     * Maximum age for an incoming reading in seconds (default: 86400s / 24h).
     */
    private long maxAgeSeconds = 86400L;

    /**
     * Minimum allowable reading interval in seconds (default: 5s, detects flood/burst).
     */
    private long minIntervalSeconds = 5L;

    /**
     * Maximum allowable reading interval in seconds (default: 300s / 5m, flags large gap/disconnection).
     */
    private long maxIntervalSeconds = 300L;

    public BigDecimal getCo2MinPpm() {
        return co2MinPpm;
    }

    public void setCo2MinPpm(BigDecimal co2MinPpm) {
        this.co2MinPpm = co2MinPpm;
    }

    public BigDecimal getCo2MaxPpm() {
        return co2MaxPpm;
    }

    public void setCo2MaxPpm(BigDecimal co2MaxPpm) {
        this.co2MaxPpm = co2MaxPpm;
    }

    public BigDecimal getMaxCo2JumpPpm() {
        return maxCo2JumpPpm;
    }

    public void setMaxCo2JumpPpm(BigDecimal maxCo2JumpPpm) {
        this.maxCo2JumpPpm = maxCo2JumpPpm;
    }

    public long getClockSkewToleranceSeconds() {
        return clockSkewToleranceSeconds;
    }

    public void setClockSkewToleranceSeconds(long clockSkewToleranceSeconds) {
        this.clockSkewToleranceSeconds = clockSkewToleranceSeconds;
    }

    public long getMaxAgeSeconds() {
        return maxAgeSeconds;
    }

    public void setMaxAgeSeconds(long maxAgeSeconds) {
        this.maxAgeSeconds = maxAgeSeconds;
    }

    public long getMinIntervalSeconds() {
        return minIntervalSeconds;
    }

    public void setMinIntervalSeconds(long minIntervalSeconds) {
        this.minIntervalSeconds = minIntervalSeconds;
    }

    public long getMaxIntervalSeconds() {
        return maxIntervalSeconds;
    }

    public void setMaxIntervalSeconds(long maxIntervalSeconds) {
        this.maxIntervalSeconds = maxIntervalSeconds;
    }
}
