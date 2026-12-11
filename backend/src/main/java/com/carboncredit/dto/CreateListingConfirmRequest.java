package com.carboncredit.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Request payload to confirm on-chain listing creation.
 */
public class CreateListingConfirmRequest {

    @NotBlank(message = "Transaction hash is required")
    @Pattern(regexp = "^0x[0-9a-fA-F]{64}$", message = "Invalid transaction hash format")
    private String txHash;

    private Long quantity;
    private String pricePerCreditWei;
    private Long expiration;

    public CreateListingConfirmRequest() {}

    public CreateListingConfirmRequest(String txHash) {
        this.txHash = txHash;
    }

    public String getTxHash() { return txHash; }
    public void setTxHash(String txHash) { this.txHash = txHash; }

    public Long getQuantity() { return quantity; }
    public void setQuantity(Long quantity) { this.quantity = quantity; }

    public String getPricePerCreditWei() { return pricePerCreditWei; }
    public void setPricePerCreditWei(String pricePerCreditWei) { this.pricePerCreditWei = pricePerCreditWei; }

    public Long getExpiration() { return expiration; }
    public void setExpiration(Long expiration) { this.expiration = expiration; }
}
