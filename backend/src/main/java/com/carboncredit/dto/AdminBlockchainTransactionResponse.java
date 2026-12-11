package com.carboncredit.dto;

import com.carboncredit.entity.BlockchainTransaction;
import com.carboncredit.entity.enums.BlockchainTransactionStatus;
import com.carboncredit.entity.enums.BlockchainTransactionType;

import java.time.Instant;

/**
 * Response DTO for admin blockchain transaction monitoring.
 * Never exposes private keys.
 */
public class AdminBlockchainTransactionResponse {

    private Long id;
    private String txHash;
    private BlockchainTransactionType transactionType;
    private BlockchainTransactionStatus status;
    private Long companyId;
    private String companyName;
    private Long settlementId;
    private Long listingId;
    private Integer confirmations;
    private Long blockNumber;
    private Instant submittedAt;
    private Instant confirmedAt;
    private String failureReason;
    private Instant createdAt;

    public AdminBlockchainTransactionResponse() {}

    public static AdminBlockchainTransactionResponse fromEntity(BlockchainTransaction tx) {
        if (tx == null) return null;
        AdminBlockchainTransactionResponse r = new AdminBlockchainTransactionResponse();
        r.id = tx.getId();
        r.txHash = tx.getTxHash();
        r.transactionType = tx.getTransactionType();
        r.status = tx.getStatus();
        r.companyId = tx.getCompany() != null ? tx.getCompany().getId() : null;
        r.companyName = tx.getCompany() != null ? tx.getCompany().getName() : null;
        r.settlementId = tx.getSettlement() != null ? tx.getSettlement().getId() : null;
        r.listingId = tx.getListing() != null ? tx.getListing().getId() : null;
        r.confirmations = tx.getConfirmations();
        r.blockNumber = tx.getBlockNumber();
        r.submittedAt = tx.getSubmittedAt();
        r.confirmedAt = tx.getConfirmedAt();
        r.failureReason = tx.getFailureReason();
        r.createdAt = tx.getCreatedAt();
        return r;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTxHash() { return txHash; }
    public void setTxHash(String txHash) { this.txHash = txHash; }

    public BlockchainTransactionType getTransactionType() { return transactionType; }
    public void setTransactionType(BlockchainTransactionType transactionType) { this.transactionType = transactionType; }

    public BlockchainTransactionStatus getStatus() { return status; }
    public void setStatus(BlockchainTransactionStatus status) { this.status = status; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public Long getSettlementId() { return settlementId; }
    public void setSettlementId(Long settlementId) { this.settlementId = settlementId; }

    public Long getListingId() { return listingId; }
    public void setListingId(Long listingId) { this.listingId = listingId; }

    public Integer getConfirmations() { return confirmations; }
    public void setConfirmations(Integer confirmations) { this.confirmations = confirmations; }

    public Long getBlockNumber() { return blockNumber; }
    public void setBlockNumber(Long blockNumber) { this.blockNumber = blockNumber; }

    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }

    public Instant getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(Instant confirmedAt) { this.confirmedAt = confirmedAt; }

    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
