package com.carboncredit.controller;

import com.carboncredit.dto.CompanyCreditsResponse;
import com.carboncredit.dto.CreditRetireRequest;
import com.carboncredit.dto.CreditTransactionResponse;
import com.carboncredit.dto.CreditTransferRequest;
import com.carboncredit.service.CreditAccountService;
import com.carboncredit.service.CreditAccountingService;
import com.carboncredit.service.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Controller managing company carbon-credit accounts, on-chain balances,
 * credit transfers, retirements, and transaction history.
 *
 * All endpoints require the COMPANY role.
 * Target company is resolved exclusively from the authenticated JWT session.
 */
@RestController
@RequestMapping("/api/company/credits")
@PreAuthorize("hasRole('COMPANY')")
public class CompanyCreditsController {

    private final CreditAccountService creditAccountService;
    private final CreditAccountingService creditAccountingService;
    private final CurrentUserService currentUserService;

    public CompanyCreditsController(CreditAccountService creditAccountService,
                                    CreditAccountingService creditAccountingService,
                                    CurrentUserService currentUserService) {
        this.creditAccountService = creditAccountService;
        this.creditAccountingService = creditAccountingService;
        this.currentUserService = currentUserService;
    }

    /**
     * Retrieves the authenticated company's credit account overview,
     * including cached totals and reconciled on-chain CCT balance.
     */
    @GetMapping
    public ResponseEntity<CompanyCreditsResponse> getCompanyCredits() {
        Long companyId = currentUserService.getCurrentCompanyId();
        CompanyCreditsResponse response = creditAccountService.getCompanyCredits(companyId);
        return ResponseEntity.ok(response);
    }

    /**
     * Retrieves a paginated list of credit transactions (issuance, transfers, retirements)
     * involving the authenticated company.
     */
    @GetMapping("/transactions")
    public ResponseEntity<Page<CreditTransactionResponse>> getTransactions(
            @PageableDefault(size = 20, sort = "timestamp", direction = Sort.Direction.DESC) Pageable pageable) {
        Long companyId = currentUserService.getCurrentCompanyId();
        Page<CreditTransactionResponse> response = creditAccountingService.getTransactions(companyId, pageable);
        return ResponseEntity.ok(response);
    }

    /**
     * Submits a MetaMask-signed CCT transfer to another company or external wallet.
     * The backend verifies the on-chain receipt and Transfer event before confirming.
     */
    @PostMapping("/transfer")
    public ResponseEntity<CreditTransactionResponse> transferCredits(
            @Valid @RequestBody CreditTransferRequest request) {
        Long companyId = currentUserService.getCurrentCompanyId();
        CreditTransactionResponse response = creditAccountingService.processTransfer(companyId, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Submits a MetaMask-signed CCT retirement (permanent burn).
     * The backend verifies the on-chain receipt and CreditsRetired event,
     * updates retirement accounting, and resolves any linked deficit settlement.
     */
    @PostMapping("/retire")
    public ResponseEntity<CreditTransactionResponse> retireCredits(
            @Valid @RequestBody CreditRetireRequest request) {
        Long companyId = currentUserService.getCurrentCompanyId();
        CreditTransactionResponse response = creditAccountingService.processRetirement(companyId, request);
        return ResponseEntity.ok(response);
    }
}
