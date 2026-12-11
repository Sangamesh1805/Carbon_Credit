package com.carboncredit.controller;

import com.carboncredit.dto.CompanyWalletResponse;
import com.carboncredit.service.CompanyWalletVerificationService;
import com.carboncredit.service.CurrentUserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller for retrieving authenticated company profile information,
 * including safe wallet verification status.
 */
@RestController
@RequestMapping("/api/company/profile")
@PreAuthorize("hasRole('COMPANY')")
public class CompanyProfileController {

    private final CompanyWalletVerificationService walletVerificationService;
    private final CurrentUserService currentUserService;

    public CompanyProfileController(CompanyWalletVerificationService walletVerificationService,
                                    CurrentUserService currentUserService) {
        this.walletVerificationService = walletVerificationService;
        this.currentUserService = currentUserService;
    }

    /**
     * Returns company profile details and verified wallet address.
     */
    @GetMapping
    public ResponseEntity<CompanyWalletResponse> getProfile() {
        Long companyId = currentUserService.getCurrentCompanyId();
        CompanyWalletResponse response = walletVerificationService.getCompanyWallet(companyId);
        return ResponseEntity.ok(response);
    }
}
