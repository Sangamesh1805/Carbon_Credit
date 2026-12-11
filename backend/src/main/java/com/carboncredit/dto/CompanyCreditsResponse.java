package com.carboncredit.dto;

/**
 * Safe DTO exposing company carbon credit account statistics and balances.
 * Never exposes sensitive internal entity relationships.
 */
public class CompanyCreditsResponse {

    private Long balance;
    private Long escrowedBalance;
    private Long totalEarned;
    private Long totalPurchased;
    private Long totalSold;
    private Long totalTransferred;
    private Long totalRetired;
    private String walletAddress;
    private boolean walletVerified;

    public CompanyCreditsResponse() {}

    public CompanyCreditsResponse(Long balance, Long escrowedBalance, Long totalEarned,
                                  Long totalPurchased, Long totalSold, Long totalTransferred,
                                  Long totalRetired, String walletAddress, boolean walletVerified) {
        this.balance = balance != null ? balance : 0L;
        this.escrowedBalance = escrowedBalance != null ? escrowedBalance : 0L;
        this.totalEarned = totalEarned != null ? totalEarned : 0L;
        this.totalPurchased = totalPurchased != null ? totalPurchased : 0L;
        this.totalSold = totalSold != null ? totalSold : 0L;
        this.totalTransferred = totalTransferred != null ? totalTransferred : 0L;
        this.totalRetired = totalRetired != null ? totalRetired : 0L;
        this.walletAddress = walletAddress;
        this.walletVerified = walletVerified;
    }

    public Long getBalance() {
        return balance;
    }

    public void setBalance(Long balance) {
        this.balance = balance;
    }

    public Long getEscrowedBalance() {
        return escrowedBalance;
    }

    public void setEscrowedBalance(Long escrowedBalance) {
        this.escrowedBalance = escrowedBalance;
    }

    public Long getTotalEarned() {
        return totalEarned;
    }

    public void setTotalEarned(Long totalEarned) {
        this.totalEarned = totalEarned;
    }

    public Long getTotalPurchased() {
        return totalPurchased;
    }

    public void setTotalPurchased(Long totalPurchased) {
        this.totalPurchased = totalPurchased;
    }

    public Long getTotalSold() {
        return totalSold;
    }

    public void setTotalSold(Long totalSold) {
        this.totalSold = totalSold;
    }

    public Long getTotalTransferred() {
        return totalTransferred;
    }

    public void setTotalTransferred(Long totalTransferred) {
        this.totalTransferred = totalTransferred;
    }

    public Long getTotalRetired() {
        return totalRetired;
    }

    public void setTotalRetired(Long totalRetired) {
        this.totalRetired = totalRetired;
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
