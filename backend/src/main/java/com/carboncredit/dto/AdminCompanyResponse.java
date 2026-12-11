package com.carboncredit.dto;

import com.carboncredit.entity.Company;
import com.carboncredit.entity.enums.CompanyStatus;

import java.time.Instant;

/**
 * Response DTO for admin company operations.
 * Excludes walletVerificationNonce and walletVerificationExpiresAt.
 */
public class AdminCompanyResponse {

    private Long id;
    private String name;
    private String registrationNumber;
    private String industryType;
    private String contactEmail;
    private String walletAddress;
    private CompanyStatus status;
    private Instant createdAt;
    private Instant updatedAt;

    public AdminCompanyResponse() {}

    public AdminCompanyResponse(Long id, String name, String registrationNumber,
                                String industryType, String contactEmail,
                                String walletAddress, CompanyStatus status,
                                Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.name = name;
        this.registrationNumber = registrationNumber;
        this.industryType = industryType;
        this.contactEmail = contactEmail;
        this.walletAddress = walletAddress;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static AdminCompanyResponse fromEntity(Company company) {
        if (company == null) return null;
        return new AdminCompanyResponse(
                company.getId(),
                company.getName(),
                company.getRegistrationNumber(),
                company.getIndustryType(),
                company.getContactEmail(),
                company.getWalletAddress(),
                company.getStatus(),
                company.getCreatedAt(),
                company.getUpdatedAt()
        );
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getRegistrationNumber() { return registrationNumber; }
    public void setRegistrationNumber(String registrationNumber) { this.registrationNumber = registrationNumber; }

    public String getIndustryType() { return industryType; }
    public void setIndustryType(String industryType) { this.industryType = industryType; }

    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }

    public String getWalletAddress() { return walletAddress; }
    public void setWalletAddress(String walletAddress) { this.walletAddress = walletAddress; }

    public CompanyStatus getStatus() { return status; }
    public void setStatus(CompanyStatus status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
