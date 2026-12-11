package com.carboncredit.controller;

import com.carboncredit.dto.CompanyWalletResponse;
import com.carboncredit.dto.WalletChallengeResponse;
import com.carboncredit.dto.WalletVerificationRequest;
import com.carboncredit.service.CompanyWalletVerificationService;
import com.carboncredit.service.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Controller for managing company wallet verification and viewing safe wallet status.
 *
 * All endpoints require the COMPANY role.
 * The target company is strictly resolved from the authenticated JWT principal.
 * Client-supplied company IDs are never accepted to guarantee tenant isolation.
 */
@RestController
@RequestMapping("/api/company/wallet")
@PreAuthorize("hasRole('COMPANY')")
public class CompanyWalletController {

    private final CompanyWalletVerificationService walletVerificationService;
    private final CurrentUserService currentUserService;

    public CompanyWalletController(CompanyWalletVerificationService walletVerificationService,
                                   CurrentUserService currentUserService) {
        this.walletVerificationService = walletVerificationService;
        this.currentUserService = currentUserService;
    }

    /**
     * Requests a new cryptographically random wallet verification challenge.
     * Replaces any existing challenge for the authenticated company.
     */
    @PostMapping("/challenge")
    public ResponseEntity<WalletChallengeResponse> requestChallenge() {
        Long companyId = currentUserService.getCurrentCompanyId();
        WalletChallengeResponse response = walletVerificationService.generateChallenge(companyId);
        return ResponseEntity.ok(response);
    }

    /**
     * Verifies an EIP-191 personal signature against the active challenge nonce.
     * On successful verification, sets the canonical wallet address and clears the single-use challenge.
     */
    @PostMapping("/verify")
    public ResponseEntity<CompanyWalletResponse> verifyWallet(
            @Valid @RequestBody WalletVerificationRequest request) {
        Long companyId = currentUserService.getCurrentCompanyId();
        CompanyWalletResponse response = walletVerificationService.verifyWallet(
                companyId,
                request.getWalletAddress(),
                request.getSignature()
        );
        return ResponseEntity.ok(response);
    }

    /**
     * Retrieves safe company profile and wallet verification status.
     * Never exposes nonces, expiration timestamps, or internal keys.
     */
    @GetMapping
    public ResponseEntity<CompanyWalletResponse> getWalletInfo() {
        Long companyId = currentUserService.getCurrentCompanyId();
        CompanyWalletResponse response = walletVerificationService.getCompanyWallet(companyId);
        return ResponseEntity.ok(response);
    }
}
