package com.carboncredit.controller;

import com.carboncredit.dto.SettlementResponse;
import com.carboncredit.entity.MonthlySettlement;
import com.carboncredit.entity.enums.SettlementStatus;
import com.carboncredit.service.SettlementService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Admin controller for manual settlement execution and cross-company inspection.
 *
 * All endpoints require the ADMIN role.
 */
@RestController
@RequestMapping("/api/admin/settlements")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSettlementController {

    private final SettlementService settlementService;
    private final com.carboncredit.config.SettlementProperties settlementProperties;

    public AdminSettlementController(SettlementService settlementService,
                                     com.carboncredit.config.SettlementProperties settlementProperties) {
        this.settlementService = settlementService;
        this.settlementProperties = settlementProperties;
    }

    /**
     * Triggers manual calculation of monthly settlement for a company/month/year.
     */
    @PostMapping("/{companyId}/{year}/{month}")
    public ResponseEntity<SettlementResponse> triggerSettlement(
            @PathVariable Long companyId,
            @PathVariable int year,
            @PathVariable int month) {
        MonthlySettlement settlement = settlementService.calculateSettlement(companyId, year, month);
        return ResponseEntity.ok(SettlementResponse.fromEntity(settlement));
    }

    /**
     * Triggers manual calculation of a demo settlement for a company using the short demo period.
     */
    @PostMapping("/demo/{companyId}/{year}/{month}")
    public ResponseEntity<SettlementResponse> triggerDemoSettlement(
            @PathVariable Long companyId,
            @PathVariable int year,
            @PathVariable int month) {
        MonthlySettlement settlement = settlementService.calculateDemoSettlement(companyId, year, month);
        return ResponseEntity.ok(SettlementResponse.fromEntity(settlement));
    }

    /**
     * Triggers manual calculation of a demo settlement using request body.
     */
    @PostMapping("/demo")
    public ResponseEntity<SettlementResponse> triggerDemoSettlementBody(
            @jakarta.validation.Valid @RequestBody com.carboncredit.dto.DemoSettlementRequest request) {
        if (settlementProperties.getMode() != com.carboncredit.config.SettlementProperties.Mode.DEMO) {
            throw new com.carboncredit.exception.BadRequestException("Demo settlement is only allowed when app.settlement.mode is configured to DEMO");
        }
        MonthlySettlement settlement = settlementService.calculateDemoSettlement(request.getCompanyId(), request.getYear(), request.getMonth());
        return ResponseEntity.ok(SettlementResponse.fromEntity(settlement));
    }

    /**
     * Lists settlements with optional filtering by company, year, month, status and pagination.
     */
    @GetMapping
    public ResponseEntity<Page<SettlementResponse>> listSettlements(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) SettlementStatus status,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<MonthlySettlement> settlements = settlementService.getSettlementsForAdmin(
                companyId, year, month, status, pageable);
        return ResponseEntity.ok(settlements.map(SettlementResponse::fromEntity));
    }

    /**
     * Retrieves a specific settlement by ID.
     */
    @GetMapping("/{id}")
    public ResponseEntity<SettlementResponse> getSettlement(@PathVariable Long id) {
        MonthlySettlement settlement = settlementService.getSettlementById(id);
        return ResponseEntity.ok(SettlementResponse.fromEntity(settlement));
    }
}
