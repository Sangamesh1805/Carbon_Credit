package com.carboncredit.dto;

import com.carboncredit.entity.enums.CompanyStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTO for changing a company's status.
 */
public class AdminCompanyStatusRequest {

    @NotNull(message = "Status is required")
    private CompanyStatus status;

    public AdminCompanyStatusRequest() {}

    public CompanyStatus getStatus() { return status; }
    public void setStatus(CompanyStatus status) { this.status = status; }
}
