package com.carboncredit.entity;

import com.carboncredit.entity.enums.MarketplaceListingStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Represents a carbon credit marketplace listing.
 *
 * Company represents the seller/owner.
 * Partial purchases are supported through remainingQuantity.
 * All quantities represent whole CCT values (Long).
 * pricePerCredit uses BigDecimal for precision.
 * pricePerCreditWei stores exact integer wei as string to prevent JS/floating precision loss.
 */
@Entity
@Table(name = "marketplace_listings", indexes = {
        @Index(name = "idx_listing_company", columnList = "company_id"),
        @Index(name = "idx_listing_active", columnList = "active"),
        @Index(name = "idx_listing_status", columnList = "status"),
        @Index(name = "idx_listing_blockchain_id", columnList = "blockchainListingId")
})
public class MarketplaceListing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    private Long blockchainListingId;

    @Column(nullable = false)
    private Long quantity;

    @Column(nullable = false)
    private Long remainingQuantity;

    @Column(nullable = false, precision = 18, scale = 8)
    private BigDecimal pricePerCredit;

    @Column(length = 78)
    private String pricePerCreditWei;

    @Column(nullable = false)
    private Instant expiration;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MarketplaceListingStatus status = MarketplaceListingStatus.ACTIVE;

    @Column(nullable = false)
    private boolean active = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "blockchain_tx_id")
    private BlockchainTransaction blockchainTransaction;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    // ---- Lifecycle callbacks ----

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        syncActiveState();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
        syncActiveState();
    }

    private void syncActiveState() {
        this.active = (this.status == MarketplaceListingStatus.ACTIVE ||
                       this.status == MarketplaceListingStatus.PARTIALLY_SOLD);
    }

    // ---- Constructors ----

    public MarketplaceListing() {}

    // ---- Getters and Setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }

    public Long getBlockchainListingId() { return blockchainListingId; }
    public void setBlockchainListingId(Long blockchainListingId) { this.blockchainListingId = blockchainListingId; }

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
    public void setStatus(MarketplaceListingStatus status) {
        this.status = status;
        syncActiveState();
    }

    public boolean isActive() { return active; }
    public void setActive(boolean active) {
        this.active = active;
        if (active && this.status != MarketplaceListingStatus.ACTIVE && this.status != MarketplaceListingStatus.PARTIALLY_SOLD) {
            this.status = MarketplaceListingStatus.ACTIVE;
        } else if (!active && (this.status == MarketplaceListingStatus.ACTIVE || this.status == MarketplaceListingStatus.PARTIALLY_SOLD)) {
            if (this.remainingQuantity != null && this.remainingQuantity == 0L) {
                this.status = MarketplaceListingStatus.SOLD_OUT;
            } else {
                this.status = MarketplaceListingStatus.CANCELLED;
            }
        }
    }

    public BlockchainTransaction getBlockchainTransaction() { return blockchainTransaction; }
    public void setBlockchainTransaction(BlockchainTransaction blockchainTransaction) { this.blockchainTransaction = blockchainTransaction; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
