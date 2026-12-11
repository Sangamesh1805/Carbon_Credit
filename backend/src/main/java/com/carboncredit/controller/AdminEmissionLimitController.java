package com.carboncredit.controller;

import com.carboncredit.dto.AdminEmissionLimitRequest;
import com.carboncredit.dto.AdminEmissionLimitResponse;
import com.carboncredit.service.AdminEmissionLimitService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/companies/{companyId}/emission-limits")
@PreAuthorize("hasRole('ADMIN')")
public class AdminEmissionLimitController {

    private final AdminEmissionLimitService adminEmissionLimitService;

    public AdminEmissionLimitController(AdminEmissionLimitService adminEmissionLimitService) {
        this.adminEmissionLimitService = adminEmissionLimitService;
    }

    @GetMapping
    public ResponseEntity<Page<AdminEmissionLimitResponse>> listCompanyLimits(
            @PathVariable Long companyId,
            @PageableDefault(size = 10, sort = "effectiveFrom", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<AdminEmissionLimitResponse> limits = adminEmissionLimitService.getLimitsByCompany(companyId, pageable);
        return ResponseEntity.ok(limits);
    }

    @PostMapping
    public ResponseEntity<AdminEmissionLimitResponse> createCompanyLimit(
            @PathVariable Long companyId,
            @Valid @RequestBody AdminEmissionLimitRequest request) {
        AdminEmissionLimitResponse created = adminEmissionLimitService.createLimit(companyId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{limitId}")
    public ResponseEntity<AdminEmissionLimitResponse> updateCompanyLimit(
            @PathVariable Long companyId,
            @PathVariable Long limitId,
            @Valid @RequestBody AdminEmissionLimitRequest request) {
        AdminEmissionLimitResponse updated = adminEmissionLimitService.updateLimit(companyId, limitId, request);
        return ResponseEntity.ok(updated);
    }
}
