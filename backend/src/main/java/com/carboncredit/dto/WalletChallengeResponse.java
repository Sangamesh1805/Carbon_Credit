package com.carboncredit.dto;

import java.time.Instant;

/**
 * Response DTO for wallet verification challenge.
 * Contains the cryptographically random nonce, its expiration timestamp,
 * and the exact message string to be signed with personal_sign / EIP-191.
 */
public class WalletChallengeResponse {

    private String challenge;
    private Instant expiresAt;
    private String message;

    public WalletChallengeResponse() {}

    public WalletChallengeResponse(String challenge, Instant expiresAt, String message) {
        this.challenge = challenge;
        this.expiresAt = expiresAt;
        this.message = message;
    }

    public String getChallenge() {
        return challenge;
    }

    public void setChallenge(String challenge) {
        this.challenge = challenge;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
