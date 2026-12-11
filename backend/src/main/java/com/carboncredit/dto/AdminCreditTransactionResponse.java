package com.carboncredit.dto;

import com.carboncredit.entity.CreditTransaction;
import com.carboncredit.entity.enums.CreditTransactionStatus;
import com.carboncredit.entity.enums.CreditTransactionType;

import java.time.Instant;

/**
 * Response DTO for admin credit transaction monitoring.
 * Does not expose sensitive authentication information.
 */
public class AdminCreditTransactionResponse {

    private Long id;
    private Long companyId;
    private String companyName;
    private Long counterpartyCompanyId;
    private String counterpartyCompanyName;
    private CreditTransactionType transactionType;
    private Long amount;
    private CreditTransactionStatus status;
    private Long settlementId;
    private Long listingId;
    private String blockchainTxHash;
    private Instant timestamp;
    private Instant createdAt;

    public AdminCreditTransactionResponse() {}

    public static AdminCreditTransactionResponse fromEntity(CreditTransaction tx) {
        if (tx == null) return null;
        AdminCreditTransactionResponse r = new AdminCreditTransactionResponse();
        r.id = tx.getId();
        r.companyId = tx.getCompany() != null ? tx.getCompany().getId() : null;
        r.companyName = tx.getCompany() != null ? tx.getCompany().getName() : null;
        r.counterpartyCompanyId = tx.getCounterpartyCompany() != null ? tx.getCounterpartyCompany().getId() : null;
        r.counterpartyCompanyName = tx.getCounterpartyCompany() != null ? tx.getCounterpartyCompany().getName() : null;
        r.transactionType = tx.getTransactionType();
        r.amount = tx.getAmount();
        r.status = tx.getStatus();
        r.settlementId = tx.getSettlement() != null ? tx.getSettlement().getId() : null;
        r.listingId = tx.getListing() != null ? tx.getListing().getId() : null;
        r.blockchainTxHash = tx.getBlockchainTransaction() != null ? tx.getBlockchainTransaction().getTxHash() : null;
        r.timestamp = tx.getTimestamp();
        r.createdAt = tx.getCreatedAt();
        return r;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public Long getCounterpartyCompanyId() { return counterpartyCompanyId; }
    public void setCounterpartyCompanyId(Long counterpartyCompanyId) { this.counterpartyCompanyId = counterpartyCompanyId; }

    public String getCounterpartyCompanyName() { return counterpartyCompanyName; }
    public void setCounterpartyCompanyName(String counterpartyCompanyName) { this.counterpartyCompanyName = counterpartyCompanyName; }

    public CreditTransactionType getTransactionType() { return transactionType; }
    public void setTransactionType(CreditTransactionType transactionType) { this.transactionType = transactionType; }

    public Long getAmount() { return amount; }
    public void setAmount(Long amount) { this.amount = amount; }

    public CreditTransactionStatus getStatus() { return status; }
    public void setStatus(CreditTransactionStatus status) { this.status = status; }

    public Long getSettlementId() { return settlementId; }
    public void setSettlementId(Long settlementId) { this.settlementId = settlementId; }

    public Long getListingId() { return listingId; }
    public void setListingId(Long listingId) { this.listingId = listingId; }

    public String getBlockchainTxHash() { return blockchainTxHash; }
    public void setBlockchainTxHash(String blockchainTxHash) { this.blockchainTxHash = blockchainTxHash; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
