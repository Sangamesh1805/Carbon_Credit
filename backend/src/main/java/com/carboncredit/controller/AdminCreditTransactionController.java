package com.carboncredit.controller;

import com.carboncredit.dto.AdminCreditTransactionResponse;
import com.carboncredit.entity.CreditTransaction;
import com.carboncredit.entity.enums.CreditTransactionType;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.CreditTransactionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/credit-transactions")
@PreAuthorize("hasRole('ADMIN')")
@Transactional(readOnly = true)
public class AdminCreditTransactionController {

    private final CreditTransactionRepository creditTransactionRepository;

    public AdminCreditTransactionController(CreditTransactionRepository creditTransactionRepository) {
        this.creditTransactionRepository = creditTransactionRepository;
    }

    @GetMapping
    public ResponseEntity<Page<AdminCreditTransactionResponse>> listCreditTransactions(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) CreditTransactionType type,
            @PageableDefault(size = 10, sort = "timestamp", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<CreditTransaction> page;
        if (companyId != null && type != null) {
            page = creditTransactionRepository.findByCompanyIdAndTransactionType(companyId, type, pageable);
        } else if (companyId != null) {
            page = creditTransactionRepository.findByCompanyId(companyId, pageable);
        } else if (type != null) {
            page = creditTransactionRepository.findByTransactionType(type, pageable);
        } else {
            page = creditTransactionRepository.findAll(pageable);
        }
        return ResponseEntity.ok(page.map(AdminCreditTransactionResponse::fromEntity));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AdminCreditTransactionResponse> getCreditTransaction(@PathVariable Long id) {
        CreditTransaction tx = creditTransactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Credit transaction not found with id: " + id));
        return ResponseEntity.ok(AdminCreditTransactionResponse.fromEntity(tx));
    }
}
