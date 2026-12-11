package com.carboncredit.dto;

import com.carboncredit.entity.enums.PeriodType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Request DTO for admin emission limit creation and update.
 */
public class AdminEmissionLimitRequest {

    @NotNull(message = "Company ID is required")
    private Long companyId;

    @NotNull(message = "Limit in tonnes is required")
    @DecimalMin(value = "0.0001", message = "Limit must be greater than zero")
    private BigDecimal limitTonnes;

    @NotNull(message = "Period type is required")
    private PeriodType periodType;

    @NotNull(message = "Effective from date is required")
    private Instant effectiveFrom;

    private Instant effectiveTo;

    public AdminEmissionLimitRequest() {}

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public BigDecimal getLimitTonnes() { return limitTonnes; }
    public void setLimitTonnes(BigDecimal limitTonnes) { this.limitTonnes = limitTonnes; }

    public PeriodType getPeriodType() { return periodType; }
    public void setPeriodType(PeriodType periodType) { this.periodType = periodType; }

    public Instant getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(Instant effectiveFrom) { this.effectiveFrom = effectiveFrom; }

    public Instant getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(Instant effectiveTo) { this.effectiveTo = effectiveTo; }
}
