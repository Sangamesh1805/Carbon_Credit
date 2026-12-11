package com.carboncredit.service;

import com.carboncredit.dto.CompanyWalletResponse;
import com.carboncredit.dto.WalletChallengeResponse;
import com.carboncredit.entity.Company;
import com.carboncredit.exception.InvalidWalletVerificationException;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.CompanyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.SignatureException;
import java.time.Duration;
import java.time.Instant;

/**
 * Service responsible for managing the company wallet challenge-response verification lifecycle.
 *
 * Implements non-custodial ownership verification via standard EIP-191 personal message signing:
 * 1. Generates single-use, cryptographically secure nonces with short 5-minute lifetimes.
 * 2. Reconstructs a deterministic challenge message on the backend.
 * 3. Recovers the signer's Ethereum address from the cryptographic signature.
 * 4. Verifies recovered signer against claimed wallet address.
 * 5. Persists the canonical Company.walletAddress and clears the nonce.
 *
 * Note: Backend never receives, stores, or handles company private keys.
 */
@Service
public class CompanyWalletVerificationService {

    private static final Logger logger = LoggerFactory.getLogger(CompanyWalletVerificationService.class);
    private static final Duration CHALLENGE_VALIDITY_DURATION = Duration.ofMinutes(5);

    private final CompanyRepository companyRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public CompanyWalletVerificationService(CompanyRepository companyRepository) {
        this.companyRepository = companyRepository;
    }

    /**
     * Builds the deterministic personal message to be signed.
     * This exact string format is shared between challenge generation and verification.
     */
    public String buildVerificationMessage(Long companyId, String nonce) {
        return "Carbon Credit Platform wallet verification\n\n"
                + "Company: " + companyId + "\n"
                + "Challenge: " + nonce + "\n\n"
                + "Sign this message to verify that you control this wallet.\n"
                + "This signature does not authorize any blockchain transaction.";
    }

    /**
     * Generates a new cryptographically random challenge nonce for the specified company.
     * Replaces any existing challenge.
     *
     * @param companyId ID of the company requesting challenge
     * @return challenge response containing nonce, expiration, and exact message to sign
     */
    @Transactional
    public WalletChallengeResponse generateChallenge(Long companyId) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);
        String nonce = Numeric.toHexStringNoPrefix(randomBytes);

        Instant expiresAt = Instant.now().plus(CHALLENGE_VALIDITY_DURATION);

        company.setWalletVerificationNonce(nonce);
        company.setWalletVerificationExpiresAt(expiresAt);
        companyRepository.save(company);

        String message = buildVerificationMessage(company.getId(), nonce);

        logger.info("Generated wallet verification challenge for company ID: {}, expires at: {}", companyId, expiresAt);
        return new WalletChallengeResponse(nonce, expiresAt, message);
    }

    /**
     * Verifies the EIP-191 signature against the company's active challenge,
     * verifies address ownership, clears the challenge nonce, and updates the canonical wallet address.
     *
     * @param companyId ID of the company
     * @param claimedWalletAddress Ethereum address claimed by user
     * @param signatureHex Hex-encoded EIP-191 signature
     * @return updated company wallet response
     */
    @Transactional
    public CompanyWalletResponse verifyWallet(Long companyId, String claimedWalletAddress, String signatureHex) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        // 1. Verify active challenge exists
        String activeNonce = company.getWalletVerificationNonce();
        if (activeNonce == null || activeNonce.isBlank()) {
            throw new InvalidWalletVerificationException("No active wallet verification challenge found. Please request a new challenge.");
        }

        // 2. Verify challenge has not expired
        Instant expiresAt = company.getWalletVerificationExpiresAt();
        if (expiresAt == null || expiresAt.isBefore(Instant.now())) {
            throw new InvalidWalletVerificationException("Wallet verification challenge has expired. Please request a new challenge.");
        }

        // 3. Normalize claimed address
        String normalizedClaimedAddress;
        try {
            normalizedClaimedAddress = Keys.toChecksumAddress(claimedWalletAddress.trim());
        } catch (Exception e) {
            throw new InvalidWalletVerificationException("Invalid Ethereum wallet address format: " + claimedWalletAddress);
        }

        // 4. Reconstruct exact message
        String expectedMessage = buildVerificationMessage(company.getId(), activeNonce);

        // 5. Recover signer address from signature
        String recoveredAddress;
        try {
            recoveredAddress = recoverSignerAddress(expectedMessage, signatureHex);
        } catch (Exception e) {
            logger.warn("Failed to recover signer address from signature for company ID {}: {}", companyId, e.getMessage());
            throw new InvalidWalletVerificationException("Invalid cryptographic signature: " + e.getMessage(), e);
        }

        // 6. Compare recovered address with claimed wallet address
        if (!normalizedClaimedAddress.equalsIgnoreCase(recoveredAddress)) {
            logger.warn("Wallet verification failed for company ID {}: recovered address {} does not match claimed address {}",
                    companyId, recoveredAddress, normalizedClaimedAddress);
            throw new InvalidWalletVerificationException("Recovered signer address (" + recoveredAddress
                    + ") does not match claimed wallet address (" + normalizedClaimedAddress + ")");
        }

        // 7. Check if this wallet address is already associated with a DIFFERENT company
        companyRepository.findByWalletAddress(normalizedClaimedAddress).ifPresent(existingCompany -> {
            if (!existingCompany.getId().equals(company.getId())) {
                throw new InvalidWalletVerificationException("Wallet address " + normalizedClaimedAddress
                        + " is already verified for another company.");
            }
        });

        // 8. Persist the verified wallet address and invalidate the single-use challenge
        company.setWalletAddress(normalizedClaimedAddress);
        company.setWalletVerificationNonce(null);
        company.setWalletVerificationExpiresAt(null);
        Company savedCompany = companyRepository.save(company);

        logger.info("Successfully verified and linked wallet address {} for company ID: {}", normalizedClaimedAddress, companyId);
        return CompanyWalletResponse.fromEntity(savedCompany);
    }

    /**
     * Retrieves current safe wallet verification information for a company.
     *
     * @param companyId company ID
     * @return safe company wallet response
     */
    @Transactional(readOnly = true)
    public CompanyWalletResponse getCompanyWallet(Long companyId) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));
        return CompanyWalletResponse.fromEntity(company);
    }

    /**
     * Recovers the EIP-55 checksummed Ethereum address from an EIP-191 personal message signature.
     */
    public String recoverSignerAddress(String message, String signatureHex) throws SignatureException {
        if (signatureHex == null || signatureHex.isBlank()) {
            throw new SignatureException("Signature cannot be null or empty");
        }

        Sign.SignatureData signatureData = Sign.signatureDataFromHex(signatureHex);

        // In standard Ethereum signatures, v is 27 or 28. If v < 27 (e.g., 0 or 1), normalize it.
        byte[] v = signatureData.getV();
        if (v != null && v.length > 0 && v[0] < 27) {
            byte normalizedV = (byte) (v[0] + 27);
            signatureData = new Sign.SignatureData(normalizedV, signatureData.getR(), signatureData.getS());
        }

        byte[] messageBytes = message.getBytes(StandardCharsets.UTF_8);
        BigInteger publicKey = Sign.signedPrefixedMessageToKey(messageBytes, signatureData);
        if (publicKey == null) {
            throw new SignatureException("Could not recover public key from signature");
        }

        String addressWithoutPrefix = Keys.getAddress(publicKey);
        return Keys.toChecksumAddress("0x" + addressWithoutPrefix);
    }
}
