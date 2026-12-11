package com.carboncredit.entity;

import com.carboncredit.entity.enums.CreditTransactionStatus;
import com.carboncredit.entity.enums.CreditTransactionType;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * Audit history for all carbon credit transactions (issuance, purchase, sale, transfer, retirement).
 *
 * All amounts represent whole CCT values (Long).
 * References counterparty company, monthly settlement, marketplace listing, and blockchain transaction where applicable.
 */
@Entity
@Table(name = "credit_transactions", indexes = {
        @Index(name = "idx_credit_tx_company", columnList = "company_id"),
        @Index(name = "idx_credit_tx_counterparty", columnList = "counterparty_company_id"),
        @Index(name = "idx_credit_tx_timestamp", columnList = "timestamp")
})
public class CreditTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "counterparty_company_id")
    private Company counterpartyCompany;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CreditTransactionType transactionType;

    @Column(nullable = false)
    private Long amount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "settlement_id")
    private MonthlySettlement settlement;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "listing_id")
    private MarketplaceListing listing;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "blockchain_tx_id")
    private BlockchainTransaction blockchainTransaction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CreditTransactionStatus status;

    @Column(nullable = false)
    private Instant timestamp;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    // ---- Lifecycle callbacks ----

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.timestamp == null) {
            this.timestamp = now;
        }
        this.createdAt = now;
    }

    // ---- Constructors ----

    public CreditTransaction() {}

    // ---- Getters and Setters ----

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }

    public Company getCounterpartyCompany() { return counterpartyCompany; }
    public void setCounterpartyCompany(Company counterpartyCompany) { this.counterpartyCompany = counterpartyCompany; }

    public CreditTransactionType getTransactionType() { return transactionType; }
    public void setTransactionType(CreditTransactionType transactionType) { this.transactionType = transactionType; }

    public Long getAmount() { return amount; }
    public void setAmount(Long amount) { this.amount = amount; }

    public MonthlySettlement getSettlement() { return settlement; }
    public void setSettlement(MonthlySettlement settlement) { this.settlement = settlement; }

    public MarketplaceListing getListing() { return listing; }
    public void setListing(MarketplaceListing listing) { this.listing = listing; }

    public BlockchainTransaction getBlockchainTransaction() { return blockchainTransaction; }
    public void setBlockchainTransaction(BlockchainTransaction blockchainTransaction) { this.blockchainTransaction = blockchainTransaction; }

    public CreditTransactionStatus getStatus() { return status; }
    public void setStatus(CreditTransactionStatus status) { this.status = status; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }

    public Instant getCreatedAt() { return createdAt; }
}
