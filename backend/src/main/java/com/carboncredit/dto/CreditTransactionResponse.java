package com.carboncredit.dto;

import com.carboncredit.entity.CreditTransaction;
import com.carboncredit.entity.enums.CreditTransactionStatus;
import com.carboncredit.entity.enums.CreditTransactionType;

import java.time.Instant;

/**
 * Safe DTO for credit transaction audit history.
 */
public class CreditTransactionResponse {

    private Long id;
    private CreditTransactionType transactionType;
    private Long amount;
    private CreditTransactionStatus status;
    private Instant timestamp;
    private String txHash;
    private Long settlementId;
    private String counterpartyCompanyName;
    private String counterpartyWalletAddress;

    public CreditTransactionResponse() {}

    public CreditTransactionResponse(Long id, CreditTransactionType transactionType, Long amount,
                                     CreditTransactionStatus status, Instant timestamp, String txHash,
                                     Long settlementId, String counterpartyCompanyName,
                                     String counterpartyWalletAddress) {
        this.id = id;
        this.transactionType = transactionType;
        this.amount = amount;
        this.status = status;
        this.timestamp = timestamp;
        this.txHash = txHash;
        this.settlementId = settlementId;
        this.counterpartyCompanyName = counterpartyCompanyName;
        this.counterpartyWalletAddress = counterpartyWalletAddress;
    }

    public static CreditTransactionResponse fromEntity(CreditTransaction tx) {
        if (tx == null) return null;

        String txHash = tx.getBlockchainTransaction() != null ? tx.getBlockchainTransaction().getTxHash() : null;
        Long settlementId = tx.getSettlement() != null ? tx.getSettlement().getId() : null;
        String counterpartyName = tx.getCounterpartyCompany() != null ? tx.getCounterpartyCompany().getName() : null;
        String counterpartyWallet = tx.getCounterpartyCompany() != null ? tx.getCounterpartyCompany().getWalletAddress() : null;

        return new CreditTransactionResponse(
                tx.getId(),
                tx.getTransactionType(),
                tx.getAmount(),
                tx.getStatus(),
                tx.getTimestamp(),
                txHash,
                settlementId,
                counterpartyName,
                counterpartyWallet
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public CreditTransactionType getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(CreditTransactionType transactionType) {
        this.transactionType = transactionType;
    }

    public Long getAmount() {
        return amount;
    }

    public void setAmount(Long amount) {
        this.amount = amount;
    }

    public CreditTransactionStatus getStatus() {
        return status;
    }

    public void setStatus(CreditTransactionStatus status) {
        this.status = status;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String getTxHash() {
        return txHash;
    }

    public void setTxHash(String txHash) {
        this.txHash = txHash;
    }

    public Long getSettlementId() {
        return settlementId;
    }

    public void setSettlementId(Long settlementId) {
        this.settlementId = settlementId;
    }

    public String getCounterpartyCompanyName() {
        return counterpartyCompanyName;
    }

    public void setCounterpartyCompanyName(String counterpartyCompanyName) {
        this.counterpartyCompanyName = counterpartyCompanyName;
    }

    public String getCounterpartyWalletAddress() {
        return counterpartyWalletAddress;
    }

    public void setCounterpartyWalletAddress(String counterpartyWalletAddress) {
        this.counterpartyWalletAddress = counterpartyWalletAddress;
    }
}
