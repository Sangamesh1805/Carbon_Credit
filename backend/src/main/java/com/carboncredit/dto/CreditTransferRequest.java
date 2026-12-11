package com.carboncredit.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Request DTO for recording and verifying a company-to-company credit transfer.
 * The transaction is executed client-side via MetaMask and confirmed on the blockchain.
 */
public class CreditTransferRequest {

    @NotBlank(message = "Transaction hash is required")
    @Pattern(regexp = "^0x[a-fA-F0-9]{64}$", message = "Invalid transaction hash format (must be 0x followed by 64 hex characters)")
    private String txHash;

    @NotBlank(message = "Recipient wallet address is required")
    @Pattern(regexp = "^0x[a-fA-F0-9]{40}$", message = "Invalid Ethereum wallet address format (must be 0x followed by 40 hex characters)")
    private String recipientWallet;

    @NotNull(message = "Amount is required")
    @Min(value = 1, message = "Transfer amount must be at least 1 whole credit")
    private Long amount;

    public CreditTransferRequest() {}

    public CreditTransferRequest(String txHash, String recipientWallet, Long amount) {
        this.txHash = txHash;
        this.recipientWallet = recipientWallet;
        this.amount = amount;
    }

    public String getTxHash() {
        return txHash;
    }

    public void setTxHash(String txHash) {
        this.txHash = txHash;
    }

    public String getRecipientWallet() {
        return recipientWallet;
    }

    public void setRecipientWallet(String recipientWallet) {
        this.recipientWallet = recipientWallet;
    }

    public Long getAmount() {
        return amount;
    }

    public void setAmount(Long amount) {
        this.amount = amount;
    }
}
