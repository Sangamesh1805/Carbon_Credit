package com.carboncredit.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Cached application-level representation of a company's carbon credit account.
 *
 * All balances and quantities represent whole CCT values (Long / BIGINT).
 * Exactly one CarbonCreditAccount per Company (unique company relationship).
 * The blockchain remains authoritative for actual CCT ownership.
 */
@Entity
@Table(name = "carbon_credit_accounts",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_account_company", columnNames = {"company_id"})
        },
        indexes = {
                @Index(name = "idx_account_company", columnList = "company_id")
        })
public class CarbonCreditAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false, unique = true)
    private Company company;

    @Column(nullable = false)
    private Long balance = 0L;

    @Column(nullable = false)
    private Long escrowedBalance = 0L;

    @Column(nullable = false)
    private Long totalEarned = 0L;

    @Column(nullable = false)
    private Long totalPurchased = 0L;

    @Column(nullable = false)
    private Long totalSold = 0L;

    @Column(nullable = false)
    private Long totalTransferred = 0L;

    @Column(nullable = false)
    private Long totalRetired = 0L;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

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

    public CarbonCreditAccount() {}

    // ---- Getters and Setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }

    public Long getBalance() { return balance; }
    public void setBalance(Long balance) { this.balance = balance; }

    public Long getEscrowedBalance() { return escrowedBalance; }
    public void setEscrowedBalance(Long escrowedBalance) { this.escrowedBalance = escrowedBalance; }

    public Long getTotalEarned() { return totalEarned; }
    public void setTotalEarned(Long totalEarned) { this.totalEarned = totalEarned; }

    public Long getTotalPurchased() { return totalPurchased; }
    public void setTotalPurchased(Long totalPurchased) { this.totalPurchased = totalPurchased; }

    public Long getTotalSold() { return totalSold; }
    public void setTotalSold(Long totalSold) { this.totalSold = totalSold; }

    public Long getTotalTransferred() { return totalTransferred; }
    public void setTotalTransferred(Long totalTransferred) { this.totalTransferred = totalTransferred; }

    public Long getTotalRetired() { return totalRetired; }
    public void setTotalRetired(Long totalRetired) { this.totalRetired = totalRetired; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
