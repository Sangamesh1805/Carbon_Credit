package com.carboncredit.dto;

import com.carboncredit.entity.MarketplaceListing;
import com.carboncredit.entity.enums.MarketplaceListingStatus;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * DTO representing a marketplace listing returned to frontend clients.
 *
 * Exposes pricePerCreditWei as String so JavaScript does not lose 256-bit integer precision.
 * Distinguishes whether the requesting company is the listing owner (isOwnListing).
 */
public class MarketplaceListingResponse {

    private Long id;
    private Long blockchainListingId;
    private Long companyId;
    private String companyName;
    private String sellerWalletAddress;
    private Long quantity;
    private Long remainingQuantity;
    private BigDecimal pricePerCredit;
    private String pricePerCreditWei;
    private Instant expiration;
    private MarketplaceListingStatus status;
    private boolean active;
    private boolean isOwnListing;
    private Instant createdAt;

    public MarketplaceListingResponse() {}

    public MarketplaceListingResponse(Long id, Long blockchainListingId, Long companyId, String companyName,
                                      String sellerWalletAddress, Long quantity, Long remainingQuantity,
                                      BigDecimal pricePerCredit, String pricePerCreditWei, Instant expiration,
                                      MarketplaceListingStatus status, boolean active, boolean isOwnListing,
                                      Instant createdAt) {
        this.id = id;
        this.blockchainListingId = blockchainListingId;
        this.companyId = companyId;
        this.companyName = companyName;
        this.sellerWalletAddress = sellerWalletAddress;
        this.quantity = quantity;
        this.remainingQuantity = remainingQuantity;
        this.pricePerCredit = pricePerCredit;
        this.pricePerCreditWei = pricePerCreditWei;
        this.expiration = expiration;
        this.status = status;
        this.active = active;
        this.isOwnListing = isOwnListing;
        this.createdAt = createdAt;
    }

    public static MarketplaceListingResponse fromEntity(MarketplaceListing listing, Long currentCompanyId) {
        boolean own = currentCompanyId != null && listing.getCompany() != null
                && currentCompanyId.equals(listing.getCompany().getId());

        String sellerWallet = listing.getCompany() != null ? listing.getCompany().getWalletAddress() : null;
        String sellerName = listing.getCompany() != null ? listing.getCompany().getName() : "Unknown";
        Long sellerCompanyId = listing.getCompany() != null ? listing.getCompany().getId() : null;

        return new MarketplaceListingResponse(
                listing.getId(),
                listing.getBlockchainListingId(),
                sellerCompanyId,
                sellerName,
                sellerWallet,
                listing.getQuantity(),
                listing.getRemainingQuantity(),
                listing.getPricePerCredit(),
                listing.getPricePerCreditWei(),
                listing.getExpiration(),
                listing.getStatus(),
                listing.isActive(),
                own,
                listing.getCreatedAt()
        );
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getBlockchainListingId() { return blockchainListingId; }
    public void setBlockchainListingId(Long blockchainListingId) { this.blockchainListingId = blockchainListingId; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public String getSellerWalletAddress() { return sellerWalletAddress; }
    public void setSellerWalletAddress(String sellerWalletAddress) { this.sellerWalletAddress = sellerWalletAddress; }

    public Long getQuantity() { return quantity; }
    public void setQuantity(Long quantity) { this.quantity = quantity; }

    public Long getRemainingQuantity() { return remainingQuantity; }
    public void setRemainingQuantity(Long remainingQuantity) { this.remainingQuantity = remainingQuantity; }

    public BigDecimal getPricePerCredit() { return pricePerCredit; }
    public void setPricePerCredit(BigDecimal pricePerCredit) { this.pricePerCredit = pricePerCredit; }

    public String getPricePerCreditWei() { return pricePerCreditWei; }
    public void setPricePerCreditWei(String pricePerCreditWei) { this.pricePerCreditWei = pricePerCreditWei; }

    public Instant getExpiration() { return expiration; }
    public void setExpiration(Instant expiration) { this.expiration = expiration; }

    public MarketplaceListingStatus getStatus() { return status; }
    public void setStatus(MarketplaceListingStatus status) { this.status = status; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public boolean isOwnListing() { return isOwnListing; }
    public void setOwnListing(boolean ownListing) { isOwnListing = ownListing; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
