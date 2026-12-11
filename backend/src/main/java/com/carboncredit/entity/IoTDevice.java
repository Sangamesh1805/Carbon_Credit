package com.carboncredit.entity;

import com.carboncredit.entity.enums.IoTDeviceStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents an IoT sensor device (ESP32 + MQ-135) registered to a company.
 *
 * The backend-owned flowRate is authoritative — the ESP32 is NOT trusted
 * to provide its own flow rate.
 * deviceSecretHash stores only the hashed device secret; plaintext is never stored.
 */
@Entity
@Table(name = "iot_devices", indexes = {
        @Index(name = "idx_device_device_id", columnList = "deviceId"),
        @Index(name = "idx_device_company", columnList = "company_id")
})
public class IoTDevice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String deviceId;

    private String deviceSecretHash;

    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false, precision = 10, scale = 6)
    private BigDecimal flowRate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IoTDeviceStatus status;

    private Instant lastSeenAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    // ---- Relationships ----

    @OneToMany(mappedBy = "device", fetch = FetchType.LAZY)
    private List<EmissionReading> emissionReadings = new ArrayList<>();

    // ---- Lifecycle callbacks ----

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    // ---- Constructors ----

    public IoTDevice() {}

    // ---- Getters and Setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    public String getDeviceSecretHash() { return deviceSecretHash; }
    public void setDeviceSecretHash(String deviceSecretHash) { this.deviceSecretHash = deviceSecretHash; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }

    public BigDecimal getFlowRate() { return flowRate; }
    public void setFlowRate(BigDecimal flowRate) { this.flowRate = flowRate; }

    public IoTDeviceStatus getStatus() { return status; }
    public void setStatus(IoTDeviceStatus status) { this.status = status; }

    public Instant getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(Instant lastSeenAt) { this.lastSeenAt = lastSeenAt; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public List<EmissionReading> getEmissionReadings() { return emissionReadings; }
    public void setEmissionReadings(List<EmissionReading> emissionReadings) { this.emissionReadings = emissionReadings; }
}
