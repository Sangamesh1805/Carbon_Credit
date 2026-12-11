package com.carboncredit.controller;

import com.carboncredit.dto.*;
import com.carboncredit.entity.enums.MarketplaceListingStatus;
import com.carboncredit.service.CurrentUserService;
import com.carboncredit.service.MarketplaceService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for authenticated company marketplace operations:
 * - Browsing peer active CCT listings
 * - Viewing company's own listings with status filtering
 * - Confirming verified on-chain listing creation
 * - Confirming verified on-chain purchases
 * - Confirming verified listing cancellations and expirations
 *
 * All endpoints enforce company ownership derived strictly from the JWT session.
 */
@RestController
@RequestMapping("/api/company/marketplace")
@PreAuthorize("hasRole('COMPANY')")
public class CompanyMarketplaceController {

    private final MarketplaceService marketplaceService;
    private final CurrentUserService currentUserService;

    public CompanyMarketplaceController(MarketplaceService marketplaceService,
                                        CurrentUserService currentUserService) {
        this.marketplaceService = marketplaceService;
        this.currentUserService = currentUserService;
    }

    /**
     * Browses active marketplace listings from peer companies (paginated).
     * Excludes the caller's own listings.
     */
    @GetMapping
    public ResponseEntity<Page<MarketplaceListingResponse>> browseMarketplace(
            @PageableDefault(size = 12, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Long companyId = currentUserService.getCurrentCompanyId();
        Page<MarketplaceListingResponse> listings = marketplaceService.browseActiveListings(companyId, pageable);
        return ResponseEntity.ok(listings);
    }

    /**
     * Retrieves the authenticated company's own listings with optional status filter.
     */
    @GetMapping("/listings")
    public ResponseEntity<Page<MarketplaceListingResponse>> getMyListings(
            @RequestParam(required = false) MarketplaceListingStatus status,
            @PageableDefault(size = 12, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Long companyId = currentUserService.getCurrentCompanyId();
        Page<MarketplaceListingResponse> listings = marketplaceService.getMyListings(companyId, status, pageable);
        return ResponseEntity.ok(listings);
    }

    /**
     * Retrieves details for a specific listing by database ID.
     */
    @GetMapping("/listings/{id}")
    public ResponseEntity<MarketplaceListingResponse> getListing(@PathVariable("id") Long id) {
        Long companyId = currentUserService.getCurrentCompanyId();
        MarketplaceListingResponse response = marketplaceService.getListingDetails(id, companyId);
        return ResponseEntity.ok(response);
    }

    /**
     * Confirms and activates a listing after client executes createListing() on CarbonMarketplace.sol.
     */
    @PostMapping("/listings")
    public ResponseEntity<MarketplaceListingResponse> createListing(
            @Valid @RequestBody CreateListingConfirmRequest request) {
        Long companyId = currentUserService.getCurrentCompanyId();
        MarketplaceListingResponse response = marketplaceService.confirmListingCreation(companyId, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Confirms a CCT purchase after buyer executes buy() on CarbonMarketplace.sol.
     */
    @PostMapping("/purchases/confirm")
    public ResponseEntity<MarketplacePurchaseResponse> confirmPurchase(
            @Valid @RequestBody MarketplaceActionRequest request) {
        Long companyId = currentUserService.getCurrentCompanyId();
        MarketplacePurchaseResponse response = marketplaceService.confirmPurchase(companyId, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Confirms cancellation of an active listing after seller executes cancelListing().
     */
    @PostMapping("/listings/{id}/cancel")
    public ResponseEntity<MarketplaceListingResponse> cancelListing(
            @PathVariable("id") Long id,
            @Valid @RequestBody MarketplaceActionRequest request) {
        Long companyId = currentUserService.getCurrentCompanyId();
        MarketplaceListingResponse response = marketplaceService.confirmCancellation(companyId, id, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Confirms processing of an expired listing after expireListing() is executed.
     */
    @PostMapping("/listings/{id}/expire")
    public ResponseEntity<MarketplaceListingResponse> expireListing(
            @PathVariable("id") Long id,
            @Valid @RequestBody MarketplaceActionRequest request) {
        Long companyId = currentUserService.getCurrentCompanyId();
        MarketplaceListingResponse response = marketplaceService.confirmExpiration(companyId, id, request);
        return ResponseEntity.ok(response);
    }
}
