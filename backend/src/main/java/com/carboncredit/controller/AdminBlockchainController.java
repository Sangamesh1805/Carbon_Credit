package com.carboncredit.controller;

import com.carboncredit.dto.AdminBlockchainTransactionResponse;
import com.carboncredit.entity.BlockchainTransaction;
import com.carboncredit.entity.enums.BlockchainTransactionStatus;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.BlockchainTransactionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/blockchain/transactions")
@PreAuthorize("hasRole('ADMIN')")
@Transactional(readOnly = true)
public class AdminBlockchainController {

    private final BlockchainTransactionRepository blockchainTransactionRepository;

    public AdminBlockchainController(BlockchainTransactionRepository blockchainTransactionRepository) {
        this.blockchainTransactionRepository = blockchainTransactionRepository;
    }

    @GetMapping
    public ResponseEntity<Page<AdminBlockchainTransactionResponse>> listTransactions(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) BlockchainTransactionStatus status,
            @PageableDefault(size = 10, sort = "submittedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<BlockchainTransaction> page;
        if (companyId != null && status != null) {
            page = blockchainTransactionRepository.findByCompanyIdAndStatus(companyId, status, pageable);
        } else if (companyId != null) {
            page = blockchainTransactionRepository.findByCompanyId(companyId, pageable);
        } else if (status != null) {
            page = blockchainTransactionRepository.findByStatus(status, pageable);
        } else {
            page = blockchainTransactionRepository.findAll(pageable);
        }
        return ResponseEntity.ok(page.map(AdminBlockchainTransactionResponse::fromEntity));
    }

    @GetMapping("/{txHash}")
    public ResponseEntity<AdminBlockchainTransactionResponse> getTransactionByHash(@PathVariable String txHash) {
        BlockchainTransaction tx = blockchainTransactionRepository.findByTxHash(txHash)
                .orElseThrow(() -> new ResourceNotFoundException("Blockchain transaction not found with hash: " + txHash));
        return ResponseEntity.ok(AdminBlockchainTransactionResponse.fromEntity(tx));
    }
}
