package com.carboncredit.entity;

import com.carboncredit.entity.enums.SettlementStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Represents the monthly emission settlement for a company.
 *
 * BigDecimal for emission/limit values; Long (BIGINT) for CCT credit quantities.
 * Unique constraint on (company_id, year, month) — one settlement per period.
 * Settlement calculation logic is NOT implemented here (entities = persisted state only).
 */
@Entity
@Table(name = "monthly_settlements",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_settlement_company_period",
                        columnNames = {"company_id", "year", "month"})
        },
        indexes = {
                @Index(name = "idx_settlement_company", columnList = "company_id")
        })
public class MonthlySettlement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false)
    private int year;

    @Column(nullable = false)
    private int month;

    @Column(precision = 12, scale = 4)
    private BigDecimal emissionLimit;

    @Column(precision = 12, scale = 4)
    private BigDecimal verifiedEmission;

    @Column(precision = 12, scale = 4)
    private BigDecimal surplus;

    @Column(precision = 12, scale = 4)
    private BigDecimal deficit;

    private Long creditsIssued;

    private Long creditsRequired;

    private Long creditsRetired;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SettlementStatus status;

    private Instant settledAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    // ---- Lifecycle callbacks ----

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    // ---- Constructors ----

    public MonthlySettlement() {}

    // ---- Getters and Setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }

    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }

    public int getMonth() { return month; }
    public void setMonth(int month) { this.month = month; }

    public BigDecimal getEmissionLimit() { return emissionLimit; }
    public void setEmissionLimit(BigDecimal emissionLimit) { this.emissionLimit = emissionLimit; }

    public BigDecimal getVerifiedEmission() { return verifiedEmission; }
    public void setVerifiedEmission(BigDecimal verifiedEmission) { this.verifiedEmission = verifiedEmission; }

    public BigDecimal getSurplus() { return surplus; }
    public void setSurplus(BigDecimal surplus) { this.surplus = surplus; }

    public BigDecimal getDeficit() { return deficit; }
    public void setDeficit(BigDecimal deficit) { this.deficit = deficit; }

    public Long getCreditsIssued() { return creditsIssued; }
    public void setCreditsIssued(Long creditsIssued) { this.creditsIssued = creditsIssued; }

    public Long getCreditsRequired() { return creditsRequired; }
    public void setCreditsRequired(Long creditsRequired) { this.creditsRequired = creditsRequired; }

    public Long getCreditsRetired() { return creditsRetired; }
    public void setCreditsRetired(Long creditsRetired) { this.creditsRetired = creditsRetired; }

    public SettlementStatus getStatus() { return status; }
    public void setStatus(SettlementStatus status) { this.status = status; }

    public Instant getSettledAt() { return settledAt; }
    public void setSettledAt(Instant settledAt) { this.settledAt = settledAt; }

    public Instant getCreatedAt() { return createdAt; }
}
