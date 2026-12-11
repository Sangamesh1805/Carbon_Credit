package com.carboncredit.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request DTO for enabling/disabling a company user.
 */
public class AdminUserStatusRequest {

    @NotNull(message = "Enabled status is required")
    private Boolean enabled;

    public AdminUserStatusRequest() {}

    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
}
