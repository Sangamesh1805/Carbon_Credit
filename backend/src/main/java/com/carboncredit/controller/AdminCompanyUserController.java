package com.carboncredit.controller;

import com.carboncredit.dto.AdminUserRequest;
import com.carboncredit.dto.AdminUserResponse;
import com.carboncredit.dto.AdminUserStatusRequest;
import com.carboncredit.service.AdminUserService;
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
@RequestMapping("/api/admin/companies/{companyId}/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCompanyUserController {

    private final AdminUserService adminUserService;

    public AdminCompanyUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public ResponseEntity<Page<AdminUserResponse>> listCompanyUsers(
            @PathVariable Long companyId,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<AdminUserResponse> users = adminUserService.getUsersByCompany(companyId, pageable);
        return ResponseEntity.ok(users);
    }

    @PostMapping
    public ResponseEntity<AdminUserResponse> createCompanyUser(
            @PathVariable Long companyId,
            @Valid @RequestBody AdminUserRequest request) {
        AdminUserResponse created = adminUserService.createUserForCompany(companyId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/{userId}/status")
    public ResponseEntity<AdminUserResponse> updateUserStatus(
            @PathVariable Long companyId,
            @PathVariable Long userId,
            @Valid @RequestBody AdminUserStatusRequest request) {
        AdminUserResponse updated = adminUserService.updateUserStatus(companyId, userId, request);
        return ResponseEntity.ok(updated);
    }
}
