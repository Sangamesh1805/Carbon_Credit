package com.carboncredit.entity.enums;

/**
 * Application-level lifecycle states for a marketplace listing.
 *
 * PENDING: Transaction submitted to blockchain but awaiting on-chain confirmation.
 * ACTIVE: Listing confirmed on-chain with full remaining quantity available.
 * PARTIALLY_SOLD: One or more partial purchases executed; remaining quantity > 0.
 * SOLD_OUT: All escrowed CCT credits have been purchased; remaining quantity == 0.
 * CANCELLED: Listing cancelled by seller; remaining escrow returned.
 * EXPIRED: Listing deadline passed and expiration processed; remaining escrow returned.
 * FAILED: Listing creation transaction failed on-chain.
 */
public enum MarketplaceListingStatus {
    PENDING,
    ACTIVE,
    PARTIALLY_SOLD,
    SOLD_OUT,
    CANCELLED,
    EXPIRED,
    FAILED
}
