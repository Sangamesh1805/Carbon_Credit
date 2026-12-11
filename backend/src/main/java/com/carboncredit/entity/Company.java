package com.carboncredit.entity;

import com.carboncredit.entity.enums.CompanyStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a registered company on the Carbon Credit Platform.
 *
 * Each company has exactly one canonical primary verified wallet address.
 * The blockchain remains authoritative for token ownership.
 */
@Entity
@Table(name = "companies", indexes = {
        @Index(name = "idx_company_registration", columnList = "registrationNumber"),
        @Index(name = "idx_company_wallet", columnList = "walletAddress")
})
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String registrationNumber;

    private String industryType;

    private String contactEmail;

    @Column(unique = true)
    private String walletAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CompanyStatus status;

    private String walletVerificationNonce;

    private Instant walletVerificationExpiresAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    // ---- Relationships (all lazy-loaded) ----

    @OneToMany(mappedBy = "company", fetch = FetchType.LAZY)
    private List<User> users = new ArrayList<>();

    @OneToMany(mappedBy = "company", fetch = FetchType.LAZY)
    private List<IoTDevice> iotDevices = new ArrayList<>();

    @OneToMany(mappedBy = "company", fetch = FetchType.LAZY)
    private List<EmissionLimit> emissionLimits = new ArrayList<>();

    @OneToMany(mappedBy = "company", fetch = FetchType.LAZY)
    private List<MonthlySettlement> monthlySettlements = new ArrayList<>();

    @OneToOne(mappedBy = "company", fetch = FetchType.LAZY)
    private CarbonCreditAccount carbonCreditAccount;

    @OneToMany(mappedBy = "company", fetch = FetchType.LAZY)
    private List<MarketplaceListing> marketplaceListings = new ArrayList<>();

    @OneToMany(mappedBy = "company", fetch = FetchType.LAZY)
    private List<CreditTransaction> creditTransactions = new ArrayList<>();

    @OneToMany(mappedBy = "company", fetch = FetchType.LAZY)
    private List<BlockchainTransaction> blockchainTransactions = new ArrayList<>();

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

    public Company() {}

    // ---- Getters and Setters ----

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

    public String getWalletVerificationNonce() { return walletVerificationNonce; }
    public void setWalletVerificationNonce(String walletVerificationNonce) { this.walletVerificationNonce = walletVerificationNonce; }

    public Instant getWalletVerificationExpiresAt() { return walletVerificationExpiresAt; }
    public void setWalletVerificationExpiresAt(Instant walletVerificationExpiresAt) { this.walletVerificationExpiresAt = walletVerificationExpiresAt; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public List<User> getUsers() { return users; }
    public void setUsers(List<User> users) { this.users = users; }

    public List<IoTDevice> getIotDevices() { return iotDevices; }
    public void setIotDevices(List<IoTDevice> iotDevices) { this.iotDevices = iotDevices; }

    public List<EmissionLimit> getEmissionLimits() { return emissionLimits; }
    public void setEmissionLimits(List<EmissionLimit> emissionLimits) { this.emissionLimits = emissionLimits; }

    public List<MonthlySettlement> getMonthlySettlements() { return monthlySettlements; }
    public void setMonthlySettlements(List<MonthlySettlement> monthlySettlements) { this.monthlySettlements = monthlySettlements; }

    public CarbonCreditAccount getCarbonCreditAccount() { return carbonCreditAccount; }
    public void setCarbonCreditAccount(CarbonCreditAccount carbonCreditAccount) { this.carbonCreditAccount = carbonCreditAccount; }

    public List<MarketplaceListing> getMarketplaceListings() { return marketplaceListings; }
    public void setMarketplaceListings(List<MarketplaceListing> marketplaceListings) { this.marketplaceListings = marketplaceListings; }

    public List<CreditTransaction> getCreditTransactions() { return creditTransactions; }
    public void setCreditTransactions(List<CreditTransaction> creditTransactions) { this.creditTransactions = creditTransactions; }

    public List<BlockchainTransaction> getBlockchainTransactions() { return blockchainTransactions; }
    public void setBlockchainTransactions(List<BlockchainTransaction> blockchainTransactions) { this.blockchainTransactions = blockchainTransactions; }
}
