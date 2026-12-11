package com.carboncredit.dto;

import com.carboncredit.entity.EmissionLimit;
import com.carboncredit.entity.enums.PeriodType;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Response DTO for admin emission limit operations.
 */
public class AdminEmissionLimitResponse {

    private Long id;
    private Long companyId;
    private String companyName;
    private BigDecimal limitTonnes;
    private PeriodType periodType;
    private Instant effectiveFrom;
    private Instant effectiveTo;
    private Instant createdAt;
    private Instant updatedAt;

    public AdminEmissionLimitResponse() {}

    public static AdminEmissionLimitResponse fromEntity(EmissionLimit limit) {
        if (limit == null) return null;
        AdminEmissionLimitResponse r = new AdminEmissionLimitResponse();
        r.id = limit.getId();
        r.companyId = limit.getCompany() != null ? limit.getCompany().getId() : null;
        r.companyName = limit.getCompany() != null ? limit.getCompany().getName() : null;
        r.limitTonnes = limit.getLimitTonnes();
        r.periodType = limit.getPeriodType();
        r.effectiveFrom = limit.getEffectiveFrom();
        r.effectiveTo = limit.getEffectiveTo();
        r.createdAt = limit.getCreatedAt();
        r.updatedAt = limit.getUpdatedAt();
        return r;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public BigDecimal getLimitTonnes() { return limitTonnes; }
    public void setLimitTonnes(BigDecimal limitTonnes) { this.limitTonnes = limitTonnes; }

    public PeriodType getPeriodType() { return periodType; }
    public void setPeriodType(PeriodType periodType) { this.periodType = periodType; }

    public Instant getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(Instant effectiveFrom) { this.effectiveFrom = effectiveFrom; }

    public Instant getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(Instant effectiveTo) { this.effectiveTo = effectiveTo; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
