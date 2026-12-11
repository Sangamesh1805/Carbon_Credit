package com.carboncredit.entity;

import com.carboncredit.entity.enums.ValidationStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Represents a single emission reading from an IoT device.
 *
 * Uses BigDecimal for all emission/measurement values — never double/float.
 * The stored flowRate is the backend-resolved authoritative device flow rate.
 * Invalid/duplicate/suspicious readings are retained for audit but excluded
 * from settlement calculations (by service layer logic added later).
 *
 * Unique constraint on (device_id, timestamp) for replay/duplicate protection.
 */
@Entity
@Table(name = "emission_readings",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_reading_device_timestamp",
                        columnNames = {"device_id", "timestamp"})
        },
        indexes = {
                @Index(name = "idx_reading_device", columnList = "device_id"),
                @Index(name = "idx_reading_timestamp", columnList = "timestamp")
        })
public class EmissionReading {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_id", nullable = false)
    private IoTDevice device;

    @Column(nullable = false, precision = 10, scale = 4)
    private BigDecimal co2Ppm;

    @Column(nullable = false, precision = 10, scale = 6)
    private BigDecimal flowRate;

    @Column(nullable = false, precision = 12, scale = 6)
    private BigDecimal estimatedKgCo2;

    @Column(nullable = false)
    private Instant timestamp;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ValidationStatus validationStatus;

    private String validationReason;

    @Column(name = "raw_adc")
    private Integer rawAdc;

    @Column(name = "voltage_mv")
    private Integer voltageMv;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    // ---- Lifecycle callbacks ----

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    // ---- Constructors ----

    public EmissionReading() {}

    // ---- Getters and Setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public IoTDevice getDevice() { return device; }
    public void setDevice(IoTDevice device) { this.device = device; }

    public BigDecimal getCo2Ppm() { return co2Ppm; }
    public void setCo2Ppm(BigDecimal co2Ppm) { this.co2Ppm = co2Ppm; }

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

    public Integer getRawAdc() { return rawAdc; }
    public void setRawAdc(Integer rawAdc) { this.rawAdc = rawAdc; }

    public Integer getVoltageMv() { return voltageMv; }
    public void setVoltageMv(Integer voltageMv) { this.voltageMv = voltageMv; }

    public Instant getCreatedAt() { return createdAt; }
}
