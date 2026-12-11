package com.carboncredit.dto;

import java.math.BigDecimal;

/**
 * Response DTO for the admin dashboard, containing summarized operational metrics.
 */
public class AdminDashboardResponse {

    private CompanyStats companies;
    private DeviceStats devices;
    private EmissionStats emissions;
    private SettlementStats settlements;
    private CreditStats credits;
    private BlockchainStats blockchain;

    public AdminDashboardResponse() {}

    // ---- Nested stat classes ----

    public static class CompanyStats {
        private long total;
        private long active;
        private long inactive;
        private long pending;
        private long suspended;

        public CompanyStats() {}

        public long getTotal() { return total; }
        public void setTotal(long total) { this.total = total; }
        public long getActive() { return active; }
        public void setActive(long active) { this.active = active; }
        public long getInactive() { return inactive; }
        public void setInactive(long inactive) { this.inactive = inactive; }
        public long getPending() { return pending; }
        public void setPending(long pending) { this.pending = pending; }
        public long getSuspended() { return suspended; }
        public void setSuspended(long suspended) { this.suspended = suspended; }
    }

    public static class DeviceStats {
        private long total;
        private long active;
        private long inactive;
        private long online;
        private long stale;
        private long offline;

        public DeviceStats() {}

        public long getTotal() { return total; }
        public void setTotal(long total) { this.total = total; }
        public long getActive() { return active; }
        public void setActive(long active) { this.active = active; }
        public long getInactive() { return inactive; }
        public void setInactive(long inactive) { this.inactive = inactive; }
        public long getOnline() { return online; }
        public void setOnline(long online) { this.online = online; }
        public long getStale() { return stale; }
        public void setStale(long stale) { this.stale = stale; }
        public long getOffline() { return offline; }
        public void setOffline(long offline) { this.offline = offline; }
    }

    public static class EmissionStats {
        private BigDecimal recentEmissionTonnes;
        private long validReadings;
        private long invalidReadings;
        private long duplicateReadings;
        private long suspiciousReadings;
        private long totalReadings;

        public EmissionStats() {}

        public BigDecimal getRecentEmissionTonnes() { return recentEmissionTonnes; }
        public void setRecentEmissionTonnes(BigDecimal recentEmissionTonnes) { this.recentEmissionTonnes = recentEmissionTonnes; }
        public long getValidReadings() { return validReadings; }
        public void setValidReadings(long validReadings) { this.validReadings = validReadings; }
        public long getInvalidReadings() { return invalidReadings; }
        public void setInvalidReadings(long invalidReadings) { this.invalidReadings = invalidReadings; }
        public long getDuplicateReadings() { return duplicateReadings; }
        public void setDuplicateReadings(long duplicateReadings) { this.duplicateReadings = duplicateReadings; }
        public long getSuspiciousReadings() { return suspiciousReadings; }
        public void setSuspiciousReadings(long suspiciousReadings) { this.suspiciousReadings = suspiciousReadings; }
        public long getTotalReadings() { return totalReadings; }
        public void setTotalReadings(long totalReadings) { this.totalReadings = totalReadings; }
    }

    public static class SettlementStats {
        private long total;
        private long surplus;
        private long deficit;
        private long pending;
        private long issuancePending;
        private long issued;
        private long issuanceFailed;
        private long partiallyResolved;
        private long resolved;

        public SettlementStats() {}

        public long getTotal() { return total; }
        public void setTotal(long total) { this.total = total; }
        public long getSurplus() { return surplus; }
        public void setSurplus(long surplus) { this.surplus = surplus; }
        public long getDeficit() { return deficit; }
        public void setDeficit(long deficit) { this.deficit = deficit; }
        public long getPending() { return pending; }
        public void setPending(long pending) { this.pending = pending; }
        public long getIssuancePending() { return issuancePending; }
        public void setIssuancePending(long issuancePending) { this.issuancePending = issuancePending; }
        public long getIssued() { return issued; }
        public void setIssued(long issued) { this.issued = issued; }
        public long getIssuanceFailed() { return issuanceFailed; }
        public void setIssuanceFailed(long issuanceFailed) { this.issuanceFailed = issuanceFailed; }
        public long getPartiallyResolved() { return partiallyResolved; }
        public void setPartiallyResolved(long partiallyResolved) { this.partiallyResolved = partiallyResolved; }
        public long getResolved() { return resolved; }
        public void setResolved(long resolved) { this.resolved = resolved; }
    }

    public static class CreditStats {
        private Long totalIssued;
        private Long totalRetired;
        private Long totalPurchased;
        private Long totalSold;
        private Long totalTransferred;

        public CreditStats() {}

        public Long getTotalIssued() { return totalIssued; }
        public void setTotalIssued(Long totalIssued) { this.totalIssued = totalIssued; }
        public Long getTotalRetired() { return totalRetired; }
        public void setTotalRetired(Long totalRetired) { this.totalRetired = totalRetired; }
        public Long getTotalPurchased() { return totalPurchased; }
        public void setTotalPurchased(Long totalPurchased) { this.totalPurchased = totalPurchased; }
        public Long getTotalSold() { return totalSold; }
        public void setTotalSold(Long totalSold) { this.totalSold = totalSold; }
        public Long getTotalTransferred() { return totalTransferred; }
        public void setTotalTransferred(Long totalTransferred) { this.totalTransferred = totalTransferred; }
    }

    public static class BlockchainStats {
        private long pending;
        private long confirmed;
        private long failed;

        public BlockchainStats() {}

        public long getPending() { return pending; }
        public void setPending(long pending) { this.pending = pending; }
        public long getConfirmed() { return confirmed; }
        public void setConfirmed(long confirmed) { this.confirmed = confirmed; }
        public long getFailed() { return failed; }
        public void setFailed(long failed) { this.failed = failed; }
    }

    // ---- Top-level getters/setters ----

    public CompanyStats getCompanies() { return companies; }
    public void setCompanies(CompanyStats companies) { this.companies = companies; }

    public DeviceStats getDevices() { return devices; }
    public void setDevices(DeviceStats devices) { this.devices = devices; }

    public EmissionStats getEmissions() { return emissions; }
    public void setEmissions(EmissionStats emissions) { this.emissions = emissions; }

    public SettlementStats getSettlements() { return settlements; }
    public void setSettlements(SettlementStats settlements) { this.settlements = settlements; }

    public CreditStats getCredits() { return credits; }
    public void setCredits(CreditStats credits) { this.credits = credits; }

    public BlockchainStats getBlockchain() { return blockchain; }
    public void setBlockchain(BlockchainStats blockchain) { this.blockchain = blockchain; }
}
