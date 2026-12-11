package com.carboncredit.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Request DTO for recording and verifying a permanent credit retirement (burn).
 * The retirement is executed client-side via MetaMask and confirmed on the blockchain.
 * Can optionally be associated with an outstanding deficit settlement.
 */
public class CreditRetireRequest {

    @NotBlank(message = "Transaction hash is required")
    @Pattern(regexp = "^0x[a-fA-F0-9]{64}$", message = "Invalid transaction hash format (must be 0x followed by 64 hex characters)")
    private String txHash;

    @NotNull(message = "Amount is required")
    @Min(value = 1, message = "Retirement amount must be at least 1 whole credit")
    private Long amount;

    private Long settlementId;

    public CreditRetireRequest() {}

    public CreditRetireRequest(String txHash, Long amount) {
        this.txHash = txHash;
        this.amount = amount;
    }

    public CreditRetireRequest(String txHash, Long amount, Long settlementId) {
        this.txHash = txHash;
        this.amount = amount;
        this.settlementId = settlementId;
    }

    public String getTxHash() {
        return txHash;
    }

    public void setTxHash(String txHash) {
        this.txHash = txHash;
    }

    public Long getAmount() {
        return amount;
    }

    public void setAmount(Long amount) {
        this.amount = amount;
    }

    public Long getSettlementId() {
        return settlementId;
    }

    public void setSettlementId(Long settlementId) {
        this.settlementId = settlementId;
    }
}
