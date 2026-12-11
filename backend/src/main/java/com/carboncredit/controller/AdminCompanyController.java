package com.carboncredit.controller;

import com.carboncredit.dto.AdminCompanyRequest;
import com.carboncredit.dto.AdminCompanyResponse;
import com.carboncredit.dto.AdminCompanyStatusRequest;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.service.AdminCompanyService;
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
@RequestMapping("/api/admin/companies")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCompanyController {

    private final AdminCompanyService adminCompanyService;

    public AdminCompanyController(AdminCompanyService adminCompanyService) {
        this.adminCompanyService = adminCompanyService;
    }

    @GetMapping
    public ResponseEntity<Page<AdminCompanyResponse>> listCompanies(
            @RequestParam(required = false) CompanyStatus status,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<AdminCompanyResponse> companies = adminCompanyService.getCompanies(status, search, pageable);
        return ResponseEntity.ok(companies);
    }

    @GetMapping("/{id}")
    public ResponseEntity<AdminCompanyResponse> getCompany(@PathVariable Long id) {
        AdminCompanyResponse company = adminCompanyService.getCompanyById(id);
        return ResponseEntity.ok(company);
    }

    @PostMapping
    public ResponseEntity<AdminCompanyResponse> createCompany(@Valid @RequestBody AdminCompanyRequest request) {
        AdminCompanyResponse created = adminCompanyService.createCompany(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<AdminCompanyResponse> updateCompany(
            @PathVariable Long id,
            @Valid @RequestBody AdminCompanyRequest request) {
        AdminCompanyResponse updated = adminCompanyService.updateCompany(id, request);
        return ResponseEntity.ok(updated);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<AdminCompanyResponse> updateCompanyStatus(
            @PathVariable Long id,
            @Valid @RequestBody AdminCompanyStatusRequest request) {
        AdminCompanyResponse updated = adminCompanyService.updateCompanyStatus(id, request);
        return ResponseEntity.ok(updated);
    }
}
