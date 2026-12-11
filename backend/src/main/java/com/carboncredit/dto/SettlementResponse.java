package com.carboncredit.dto;

import com.carboncredit.entity.MonthlySettlement;
import com.carboncredit.entity.enums.SettlementStatus;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Data Transfer Object representing a monthly emission settlement result.
 * Exposes safe business fields without leaking JPA entity relationships.
 */
public class SettlementResponse {

    private Long id;
    private Long companyId;
    private String companyName;
    private int year;
    private int month;
    private BigDecimal emissionLimit;
    private BigDecimal verifiedEmission;
    private BigDecimal surplus;
    private BigDecimal deficit;
    private Long creditsIssued;
    private Long creditsRequired;
    private Long creditsRetired;
    private SettlementStatus status;
    private Instant settledAt;
    private Instant createdAt;

    public SettlementResponse() {}

    public SettlementResponse(Long id, Long companyId, String companyName, int year, int month,
                              BigDecimal emissionLimit, BigDecimal verifiedEmission,
                              BigDecimal surplus, BigDecimal deficit,
                              Long creditsIssued, Long creditsRequired, Long creditsRetired,
                              SettlementStatus status, Instant settledAt, Instant createdAt) {
        this.id = id;
        this.companyId = companyId;
        this.companyName = companyName;
        this.year = year;
        this.month = month;
        this.emissionLimit = emissionLimit;
        this.verifiedEmission = verifiedEmission;
        this.surplus = surplus;
        this.deficit = deficit;
        this.creditsIssued = creditsIssued;
        this.creditsRequired = creditsRequired;
        this.creditsRetired = creditsRetired;
        this.status = status;
        this.settledAt = settledAt;
        this.createdAt = createdAt;
    }

    public static SettlementResponse fromEntity(MonthlySettlement settlement) {
        if (settlement == null) {
            return null;
        }
        Long compId = settlement.getCompany() != null ? settlement.getCompany().getId() : null;
        String compName = settlement.getCompany() != null ? settlement.getCompany().getName() : null;

        return new SettlementResponse(
                settlement.getId(),
                compId,
                compName,
                settlement.getYear(),
                settlement.getMonth(),
                settlement.getEmissionLimit(),
                settlement.getVerifiedEmission(),
                settlement.getSurplus(),
                settlement.getDeficit(),
                settlement.getCreditsIssued(),
                settlement.getCreditsRequired(),
                settlement.getCreditsRetired(),
                settlement.getStatus(),
                settlement.getSettledAt(),
                settlement.getCreatedAt()
        );
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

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
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
