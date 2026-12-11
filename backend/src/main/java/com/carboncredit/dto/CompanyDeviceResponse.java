package com.carboncredit.dto;

import com.carboncredit.entity.IoTDevice;
import com.carboncredit.entity.enums.IoTDeviceStatus;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Read-only DTO for IoT devices assigned to a company.
 * Never exposes device secrets or internal authentication credentials.
 */
public class CompanyDeviceResponse {

    private Long id;
    private String deviceId;
    private String name;
    private BigDecimal flowRate;
    private IoTDeviceStatus status;
    private Instant lastSeenAt;
    private String healthStatus;
    private CompanyEmissionReadingResponse latestReading;
    private Instant createdAt;

    public CompanyDeviceResponse() {}

    public static CompanyDeviceResponse fromEntity(IoTDevice device) {
        if (device == null) return null;
        CompanyDeviceResponse r = new CompanyDeviceResponse();
        r.id = device.getId();
        r.deviceId = device.getDeviceId();
        r.name = device.getName();
        r.flowRate = device.getFlowRate();
        r.status = device.getStatus();
        r.lastSeenAt = device.getLastSeenAt();
        r.healthStatus = AdminDeviceResponse.computeHealth(device.getLastSeenAt(), device.getStatus());
        r.createdAt = device.getCreatedAt();
        return r;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public BigDecimal getFlowRate() { return flowRate; }
    public void setFlowRate(BigDecimal flowRate) { this.flowRate = flowRate; }

    public IoTDeviceStatus getStatus() { return status; }
    public void setStatus(IoTDeviceStatus status) { this.status = status; }

    public Instant getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(Instant lastSeenAt) { this.lastSeenAt = lastSeenAt; }

    public String getHealthStatus() { return healthStatus; }
    public void setHealthStatus(String healthStatus) { this.healthStatus = healthStatus; }

    public CompanyEmissionReadingResponse getLatestReading() { return latestReading; }
    public void setLatestReading(CompanyEmissionReadingResponse latestReading) { this.latestReading = latestReading; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
