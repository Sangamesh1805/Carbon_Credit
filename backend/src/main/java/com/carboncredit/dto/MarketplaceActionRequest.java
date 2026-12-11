package com.carboncredit.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Generic request payload to confirm marketplace blockchain operations (purchase, cancel, expire).
 */
public class MarketplaceActionRequest {

    @NotBlank(message = "Transaction hash is required")
    @Pattern(regexp = "^0x[0-9a-fA-F]{64}$", message = "Invalid transaction hash format")
    private String txHash;

    public MarketplaceActionRequest() {}

    public MarketplaceActionRequest(String txHash) {
        this.txHash = txHash;
    }

    public String getTxHash() { return txHash; }
    public void setTxHash(String txHash) { this.txHash = txHash; }
}
