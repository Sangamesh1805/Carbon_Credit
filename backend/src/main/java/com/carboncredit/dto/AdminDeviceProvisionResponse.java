package com.carboncredit.dto;

import com.carboncredit.entity.IoTDevice;

/**
 * Response DTO returned ONCE during device provisioning.
 * Contains the raw device secret that will never be retrievable again.
 *
 * WARNING: Store this device secret securely. It will not be shown again.
 */
public class AdminDeviceProvisionResponse {

    private AdminDeviceResponse device;
    private String rawDeviceSecret;
    private String warning;

    public AdminDeviceProvisionResponse() {}

    public AdminDeviceProvisionResponse(AdminDeviceResponse device, String rawDeviceSecret) {
        this.device = device;
        this.rawDeviceSecret = rawDeviceSecret;
        this.warning = "Store this device secret securely. It will not be shown again.";
    }

    public static AdminDeviceProvisionResponse create(IoTDevice device, String rawSecret) {
        return new AdminDeviceProvisionResponse(
                AdminDeviceResponse.fromEntity(device),
                rawSecret
        );
    }

    public AdminDeviceResponse getDevice() { return device; }
    public void setDevice(AdminDeviceResponse device) { this.device = device; }

    public String getRawDeviceSecret() { return rawDeviceSecret; }
    public void setRawDeviceSecret(String rawDeviceSecret) { this.rawDeviceSecret = rawDeviceSecret; }

    public String getWarning() { return warning; }
    public void setWarning(String warning) { this.warning = warning; }
}
