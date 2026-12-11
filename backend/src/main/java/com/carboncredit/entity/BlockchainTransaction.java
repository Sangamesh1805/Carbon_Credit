package com.carboncredit.entity;

import com.carboncredit.entity.enums.BlockchainTransactionStatus;
import com.carboncredit.entity.enums.BlockchainTransactionType;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * Tracks blockchain transaction states for smart contract interactions.
 *
 * Provides persistence for restart recovery, confirmation tracking,
 * and error diagnostics. txHash is unique.
 */
@Entity
@Table(name = "blockchain_transactions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_blockchain_tx_hash", columnNames = {"txHash"})
        },
        indexes = {
                @Index(name = "idx_blockchain_tx_status", columnList = "status"),
                @Index(name = "idx_blockchain_tx_company", columnList = "company_id")
        })
public class BlockchainTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String txHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BlockchainTransactionType transactionType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BlockchainTransactionStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "settlement_id")
    private MonthlySettlement settlement;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "listing_id")
    private MarketplaceListing listing;

    private Integer confirmations = 0;

    private Long blockNumber;

    private Instant submittedAt;

    private Instant confirmedAt;

    @Column(length = 1000)
    private String failureReason;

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
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    // ---- Constructors ----

    public BlockchainTransaction() {}

    // ---- Getters and Setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTxHash() { return txHash; }
    public void setTxHash(String txHash) { this.txHash = txHash; }

    public BlockchainTransactionType getTransactionType() { return transactionType; }
    public void setTransactionType(BlockchainTransactionType transactionType) { this.transactionType = transactionType; }

    public BlockchainTransactionStatus getStatus() { return status; }
    public void setStatus(BlockchainTransactionStatus status) { this.status = status; }

    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }

    public MonthlySettlement getSettlement() { return settlement; }
    public void setSettlement(MonthlySettlement settlement) { this.settlement = settlement; }

    public MarketplaceListing getListing() { return listing; }
    public void setListing(MarketplaceListing listing) { this.listing = listing; }

    public Integer getConfirmations() { return confirmations; }
    public void setConfirmations(Integer confirmations) { this.confirmations = confirmations; }

    public Long getBlockNumber() { return blockNumber; }
    public void setBlockNumber(Long blockNumber) { this.blockNumber = blockNumber; }

    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }

    public Instant getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(Instant confirmedAt) { this.confirmedAt = confirmedAt; }

    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
