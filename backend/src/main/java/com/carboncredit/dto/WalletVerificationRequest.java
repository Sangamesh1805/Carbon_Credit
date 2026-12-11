package com.carboncredit.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Request payload for verifying company wallet ownership.
 * Contains the claimed Ethereum wallet address and the EIP-191 personal signature.
 */
public class WalletVerificationRequest {

    @NotBlank(message = "Wallet address is required")
    @Pattern(regexp = "^0x[a-fA-F0-9]{40}$", message = "Invalid Ethereum wallet address format (must be 0x followed by 40 hex characters)")
    private String walletAddress;

    @NotBlank(message = "Signature is required")
    @Pattern(regexp = "^0x[a-fA-F0-9]{130}$", message = "Invalid signature format (must be 0x followed by 130 hex characters)")
    private String signature;

    public WalletVerificationRequest() {}

    public WalletVerificationRequest(String walletAddress, String signature) {
        this.walletAddress = walletAddress;
        this.signature = signature;
    }

    public String getWalletAddress() {
        return walletAddress;
    }

    public void setWalletAddress(String walletAddress) {
        this.walletAddress = walletAddress;
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
    }
}
