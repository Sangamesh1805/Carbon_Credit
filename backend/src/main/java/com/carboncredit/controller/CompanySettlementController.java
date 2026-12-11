package com.carboncredit.controller;

import com.carboncredit.dto.SettlementResponse;
import com.carboncredit.entity.MonthlySettlement;
import com.carboncredit.service.CurrentUserService;
import com.carboncredit.service.SettlementService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/**
 * Company controller for viewing the authenticated company's own settlements.
 *
 * All endpoints require the COMPANY role.
 * Ownership is derived strictly from the authenticated principal/JWT.
 */
@RestController
@RequestMapping("/api/company/settlements")
@PreAuthorize("hasRole('COMPANY')")
@Transactional(readOnly = true)
public class CompanySettlementController {

    private final SettlementService settlementService;
    private final CurrentUserService currentUserService;

    public CompanySettlementController(SettlementService settlementService,
                                       CurrentUserService currentUserService) {
        this.settlementService = settlementService;
        this.currentUserService = currentUserService;
    }

    /**
     * Lists all settlements for the currently authenticated company.
     */
    @GetMapping
    public ResponseEntity<Page<SettlementResponse>> listMySettlements(
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Long companyId = currentUserService.getCurrentCompanyId();
        Page<MonthlySettlement> settlements = settlementService.getSettlementsForCompany(companyId, pageable);
        return ResponseEntity.ok(settlements.map(SettlementResponse::fromEntity));
    }

    /**
     * Retrieves a single settlement belonging to the currently authenticated company.
     * Prevents access to other companies' settlement records.
     */
    @GetMapping("/{id}")
    public ResponseEntity<SettlementResponse> getMySettlement(@PathVariable Long id) {
        Long companyId = currentUserService.getCurrentCompanyId();
        MonthlySettlement settlement = settlementService.getCompanySettlementById(id, companyId);
        return ResponseEntity.ok(SettlementResponse.fromEntity(settlement));
    }
}
