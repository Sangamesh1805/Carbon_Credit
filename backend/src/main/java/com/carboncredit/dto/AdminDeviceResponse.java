package com.carboncredit.dto;

import com.carboncredit.entity.IoTDevice;
import com.carboncredit.entity.enums.IoTDeviceStatus;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

/**
 * Response DTO for admin device operations.
 * Never exposes deviceSecretHash.
 * Computes health status based on lastSeenAt threshold.
 */
public class AdminDeviceResponse {

    private static final Duration ONLINE_THRESHOLD = Duration.ofMinutes(5);
    private static final Duration STALE_THRESHOLD = Duration.ofMinutes(30);

    private Long id;
    private String deviceId;
    private String name;
    private Long companyId;
    private String companyName;
    private BigDecimal flowRate;
    private IoTDeviceStatus status;
    private Instant lastSeenAt;
    private String healthStatus;
    private Instant createdAt;
    private Instant updatedAt;

    public AdminDeviceResponse() {}

    public static AdminDeviceResponse fromEntity(IoTDevice device) {
        if (device == null) return null;
        AdminDeviceResponse r = new AdminDeviceResponse();
        r.id = device.getId();
        r.deviceId = device.getDeviceId();
        r.name = device.getName();
        r.companyId = device.getCompany() != null ? device.getCompany().getId() : null;
        r.companyName = device.getCompany() != null ? device.getCompany().getName() : null;
        r.flowRate = device.getFlowRate();
        r.status = device.getStatus();
        r.lastSeenAt = device.getLastSeenAt();
        r.healthStatus = computeHealth(device.getLastSeenAt(), device.getStatus());
        r.createdAt = device.getCreatedAt();
        r.updatedAt = device.getUpdatedAt();
        return r;
    }

    /**
     * Computes device health based on lastSeenAt and status.
     * ONLINE: seen within 5 minutes
     * STALE: seen within 30 minutes
     * OFFLINE: not seen in 30+ minutes or never seen
     */
    public static String computeHealth(Instant lastSeenAt, IoTDeviceStatus status) {
        if (status != IoTDeviceStatus.ACTIVE) {
            return "OFFLINE";
        }
        if (lastSeenAt == null) {
            return "OFFLINE";
        }
        Duration sinceLastSeen = Duration.between(lastSeenAt, Instant.now());
        if (sinceLastSeen.compareTo(ONLINE_THRESHOLD) <= 0) {
            return "ONLINE";
        } else if (sinceLastSeen.compareTo(STALE_THRESHOLD) <= 0) {
            return "STALE";
        }
        return "OFFLINE";
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public BigDecimal getFlowRate() { return flowRate; }
    public void setFlowRate(BigDecimal flowRate) { this.flowRate = flowRate; }

    public IoTDeviceStatus getStatus() { return status; }
    public void setStatus(IoTDeviceStatus status) { this.status = status; }

    public Instant getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(Instant lastSeenAt) { this.lastSeenAt = lastSeenAt; }

    public String getHealthStatus() { return healthStatus; }
    public void setHealthStatus(String healthStatus) { this.healthStatus = healthStatus; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
