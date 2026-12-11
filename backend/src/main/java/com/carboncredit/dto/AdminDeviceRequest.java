package com.carboncredit.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Request DTO for admin device provisioning and update.
 */
public class AdminDeviceRequest {

    @NotBlank(message = "Device ID is required")
    private String deviceId;

    private String name;

    @NotNull(message = "Company ID is required")
    private Long companyId;

    @NotNull(message = "Flow rate is required")
    @DecimalMin(value = "0.000001", message = "Flow rate must be positive")
    private BigDecimal flowRate;

    public AdminDeviceRequest() {}

    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public BigDecimal getFlowRate() { return flowRate; }
    public void setFlowRate(BigDecimal flowRate) { this.flowRate = flowRate; }
}
