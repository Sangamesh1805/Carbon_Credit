package com.carboncredit.entity;

import com.carboncredit.entity.enums.PeriodType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Defines the emission limit for a company over a specific period.
 *
 * The architecture requires prevention of overlapping effective limits
 * for the same company — enforced at the service layer (later phase).
 * Indexes support efficient effective-period lookups.
 */
@Entity
@Table(name = "emission_limits", indexes = {
        @Index(name = "idx_limit_company", columnList = "company_id"),
        @Index(name = "idx_limit_effective", columnList = "company_id, effectiveFrom, effectiveTo")
})
public class EmissionLimit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false, precision = 12, scale = 4)
    private BigDecimal limitTonnes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PeriodType periodType;

    @Column(nullable = false)
    private Instant effectiveFrom;

    private Instant effectiveTo;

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

    public EmissionLimit() {}

    // ---- Getters and Setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }

    public BigDecimal getLimitTonnes() { return limitTonnes; }
    public void setLimitTonnes(BigDecimal limitTonnes) { this.limitTonnes = limitTonnes; }

    public PeriodType getPeriodType() { return periodType; }
    public void setPeriodType(PeriodType periodType) { this.periodType = periodType; }

    public Instant getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(Instant effectiveFrom) { this.effectiveFrom = effectiveFrom; }

    public Instant getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(Instant effectiveTo) { this.effectiveTo = effectiveTo; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
