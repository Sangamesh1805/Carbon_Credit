package com.carboncredit.dto;

import com.carboncredit.entity.enums.IoTDeviceStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTO for changing a device's status.
 */
public class AdminDeviceStatusRequest {

    @NotNull(message = "Status is required")
    private IoTDeviceStatus status;

    public AdminDeviceStatusRequest() {}

    public IoTDeviceStatus getStatus() { return status; }
    public void setStatus(IoTDeviceStatus status) { this.status = status; }
}
