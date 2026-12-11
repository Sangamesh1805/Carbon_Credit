package com.carboncredit.dto;

import com.carboncredit.entity.Company;

/**
 * Safe DTO exposing company profile and wallet verification status.
 * Never exposes wallet verification nonces, expiration timestamps, or private keys.
 */
public class CompanyWalletResponse {

    private Long companyId;
    private String companyName;
    private String registrationNumber;
    private String industryType;
    private String contactEmail;
    private String walletAddress;
    private boolean walletVerified;

    public CompanyWalletResponse() {}

    public CompanyWalletResponse(Long companyId, String companyName, String registrationNumber,
                                 String industryType, String contactEmail, String walletAddress,
                                 boolean walletVerified) {
        this.companyId = companyId;
        this.companyName = companyName;
        this.registrationNumber = registrationNumber;
        this.industryType = industryType;
        this.contactEmail = contactEmail;
        this.walletAddress = walletAddress;
        this.walletVerified = walletVerified;
    }

    public static CompanyWalletResponse fromEntity(Company company) {
        if (company == null) {
            return null;
        }
        boolean verified = company.getWalletAddress() != null && !company.getWalletAddress().isBlank();
        return new CompanyWalletResponse(
                company.getId(),
                company.getName(),
                company.getRegistrationNumber(),
                company.getIndustryType(),
                company.getContactEmail(),
                company.getWalletAddress(),
                verified
        );
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public String getIndustryType() {
        return industryType;
    }

    public void setIndustryType(String industryType) {
        this.industryType = industryType;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public String getWalletAddress() {
        return walletAddress;
    }

    public void setWalletAddress(String walletAddress) {
        this.walletAddress = walletAddress;
    }

    public boolean isWalletVerified() {
        return walletVerified;
    }

    public void setWalletVerified(boolean walletVerified) {
        this.walletVerified = walletVerified;
    }
}
