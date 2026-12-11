package com.carboncredit.dto;

import java.math.BigDecimal;

/**
 * Summary DTO for company emissions in the current operational period.
 */
public class CompanyEmissionSummaryResponse {

    private int year;
    private int month;
    private BigDecimal verifiedTonnes;
    private BigDecimal limitTonnes;
    private BigDecimal remainingAllowanceTonnes;
    private BigDecimal deficitTonnes;
    private boolean hasLimit;
    private boolean deficit;
    private CompanyEmissionReadingResponse latestReading;
    private long validCount;
    private long invalidCount;
    private long duplicateCount;
    private long suspiciousCount;
    private long totalReadingsThisMonth;

    public CompanyEmissionSummaryResponse() {}

    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }

    public int getMonth() { return month; }
    public void setMonth(int month) { this.month = month; }

    public BigDecimal getVerifiedTonnes() { return verifiedTonnes; }
    public void setVerifiedTonnes(BigDecimal verifiedTonnes) { this.verifiedTonnes = verifiedTonnes; }

    public BigDecimal getLimitTonnes() { return limitTonnes; }
    public void setLimitTonnes(BigDecimal limitTonnes) { this.limitTonnes = limitTonnes; }

    public BigDecimal getRemainingAllowanceTonnes() { return remainingAllowanceTonnes; }
    public void setRemainingAllowanceTonnes(BigDecimal remainingAllowanceTonnes) { this.remainingAllowanceTonnes = remainingAllowanceTonnes; }

    public BigDecimal getDeficitTonnes() { return deficitTonnes; }
    public void setDeficitTonnes(BigDecimal deficitTonnes) { this.deficitTonnes = deficitTonnes; }

    @com.fasterxml.jackson.annotation.JsonProperty("hasLimit")
    public boolean isHasLimit() { return hasLimit; }
    public void setHasLimit(boolean hasLimit) { this.hasLimit = hasLimit; }

    @com.fasterxml.jackson.annotation.JsonProperty("deficit")
    public boolean isDeficit() { return deficit; }
    public void setDeficit(boolean deficit) { this.deficit = deficit; }

    public CompanyEmissionReadingResponse getLatestReading() { return latestReading; }
    public void setLatestReading(CompanyEmissionReadingResponse latestReading) { this.latestReading = latestReading; }

    public long getValidCount() { return validCount; }
    public void setValidCount(long validCount) { this.validCount = validCount; }

    public long getInvalidCount() { return invalidCount; }
    public void setInvalidCount(long invalidCount) { this.invalidCount = invalidCount; }

    public long getDuplicateCount() { return duplicateCount; }
    public void setDuplicateCount(long duplicateCount) { this.duplicateCount = duplicateCount; }

    public long getSuspiciousCount() { return suspiciousCount; }
    public void setSuspiciousCount(long suspiciousCount) { this.suspiciousCount = suspiciousCount; }

    public long getTotalReadingsThisMonth() { return totalReadingsThisMonth; }
    public void setTotalReadingsThisMonth(long totalReadingsThisMonth) { this.totalReadingsThisMonth = totalReadingsThisMonth; }
}
