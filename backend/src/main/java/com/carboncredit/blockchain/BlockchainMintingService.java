package com.carboncredit.blockchain;

import com.carboncredit.config.BlockchainProperties;
import com.carboncredit.entity.BlockchainTransaction;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.MonthlySettlement;
import com.carboncredit.entity.enums.BlockchainTransactionStatus;
import com.carboncredit.entity.enums.BlockchainTransactionType;
import com.carboncredit.entity.enums.SettlementStatus;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.BlockchainTransactionRepository;
import com.carboncredit.repository.MonthlySettlementRepository;
import com.carboncredit.service.CreditAccountingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.web3j.protocol.core.methods.response.TransactionReceipt;

import java.io.IOException;
import java.math.BigInteger;
import java.time.Instant;
import java.util.Optional;

/**
 * Service encapsulating the Carbon Credit Token (CCT) issuance workflow on blockchain.
 *
 * Implements:
 * - Strict business preconditions validation (surplus credits, verified company wallet)
 * - Database and on-chain duplicate mint prevention
 * - Immediate persistence of transaction hash with PENDING status
 * - Receipt verification with 1-confirmation rule
 * - Safe error handling: temporary network failures remain PENDING (no blind retries)
 */
@Service
public class BlockchainMintingService {

    private static final Logger logger = LoggerFactory.getLogger(BlockchainMintingService.class);

    private final BlockchainProperties blockchainProperties;
    private final BlockchainConnectionService connectionService;
    private final CarbonCreditTokenClient cctClient;
    private final SettlementIdEncoder settlementIdEncoder;
    private final BlockchainTransactionRepository transactionRepository;
    private final MonthlySettlementRepository settlementRepository;
    private CreditAccountingService creditAccountingService;

    public BlockchainMintingService(BlockchainProperties blockchainProperties,
                                    BlockchainConnectionService connectionService,
                                    CarbonCreditTokenClient cctClient,
                                    SettlementIdEncoder settlementIdEncoder,
                                    BlockchainTransactionRepository transactionRepository,
                                    MonthlySettlementRepository settlementRepository) {
        this(blockchainProperties, connectionService, cctClient, settlementIdEncoder, transactionRepository, settlementRepository, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public BlockchainMintingService(BlockchainProperties blockchainProperties,
                                    BlockchainConnectionService connectionService,
                                    CarbonCreditTokenClient cctClient,
                                    SettlementIdEncoder settlementIdEncoder,
                                    BlockchainTransactionRepository transactionRepository,
                                    MonthlySettlementRepository settlementRepository,
                                    @org.springframework.context.annotation.Lazy CreditAccountingService creditAccountingService) {
        this.blockchainProperties = blockchainProperties;
        this.connectionService = connectionService;
        this.cctClient = cctClient;
        this.settlementIdEncoder = settlementIdEncoder;
        this.transactionRepository = transactionRepository;
        this.settlementRepository = settlementRepository;
        this.creditAccountingService = creditAccountingService;
    }

    public void setCreditAccountingService(CreditAccountingService creditAccountingService) {
        this.creditAccountingService = creditAccountingService;
    }

    /**
     * Attempts to mint CCT tokens for a surplus monthly settlement.
     *
     * @param settlementId Database ID of the MonthlySettlement
     * @return Optional containing the BlockchainTransaction, or empty if minting could not be started
     */
    @Transactional
    public Optional<BlockchainTransaction> mintCreditsForSettlement(Long settlementId) {
        MonthlySettlement settlement = settlementRepository.findByIdWithCompany(settlementId)
                .or(() -> settlementRepository.findById(settlementId))
                .orElseThrow(() -> new ResourceNotFoundException("MonthlySettlement not found with ID: " + settlementId));

        Company company = settlement.getCompany();

        // 1. Verify blockchain is configured
        if (!blockchainProperties.isConfigured()) {
            logger.info("Blockchain integration is not configured. Skipping CCT mint for settlement ID: {}", settlementId);
            return Optional.empty();
        }

        // 2. Duplicate protection check in Database (Idempotent: return existing confirmed/pending tx)
        Optional<BlockchainTransaction> existingTx = transactionRepository
                .findBySettlementIdAndTransactionType(settlementId, BlockchainTransactionType.MINT);

        if (existingTx.isPresent()) {
            BlockchainTransaction tx = existingTx.get();
            if (tx.getStatus() == BlockchainTransactionStatus.CONFIRMED) {
                logger.info("Settlement ID {} already has a CONFIRMED mint transaction (txHash={}). Returning existing transaction.",
                        settlementId, tx.getTxHash());
                if (settlement.getStatus() != SettlementStatus.ISSUED) {
                    settlement.setStatus(SettlementStatus.ISSUED);
                    settlementRepository.save(settlement);
                }
                return Optional.of(tx);
            }
            if (tx.getStatus() == BlockchainTransactionStatus.PENDING) {
                logger.info("Settlement ID {} already has a PENDING mint transaction (txHash={}). Checking receipt status instead of resubmitting.",
                        settlementId, tx.getTxHash());
                return Optional.of(resolvePendingTransaction(tx, settlement));
            }
        }

        // 3. Duplicate protection check On-Chain
        byte[] encodedSettlementId = settlementIdEncoder.encode(settlementId);
        try {
            if (cctClient.isSettlementProcessed(encodedSettlementId)) {
                logger.warn("On-chain duplicate detected: settlementId {} ({}) is already processed in contract! Marking settlement as ISSUED.",
                        settlementId, settlementIdEncoder.toHexString(encodedSettlementId));
                settlement.setStatus(SettlementStatus.ISSUED);
                settlementRepository.save(settlement);
                return existingTx;
            }
        } catch (Exception e) {
            logger.warn("Could not query on-chain processedSettlements status: {}. Proceeding with caution.", e.getMessage());
        }

        // 4. Validate settlement status eligibility
        SettlementStatus status = settlement.getStatus();
        if (status != SettlementStatus.SURPLUS
                && status != SettlementStatus.ISSUANCE_PENDING
                && status != SettlementStatus.ISSUANCE_FAILED) {
            logger.warn("Settlement ID {} has status {} which is not eligible for CCT minting", settlementId, status);
            return Optional.empty();
        }

        // 5. Validate creditsIssued > 0
        Long credits = settlement.getCreditsIssued();
        if (credits == null || credits <= 0) {
            logger.info("Settlement ID {} has no surplus credits to issue (creditsIssued={})", settlementId, credits);
            return Optional.empty();
        }

        // 6. Validate company wallet address
        String walletAddress = company.getWalletAddress();
        if (walletAddress == null || walletAddress.trim().isEmpty()) {
            logger.info("Company ID {} has no configured wallet address. Settlement ID {} remains in SURPLUS awaiting wallet registration.",
                    company.getId(), settlementId);
            return Optional.empty();
        }

        // 7. Transition settlement to ISSUANCE_PENDING
        settlement.setStatus(SettlementStatus.ISSUANCE_PENDING);
        settlementRepository.saveAndFlush(settlement);

        // 8. Submit transaction to blockchain
        String txHash;
        try {
            txHash = cctClient.sendMintTransaction(encodedSettlementId, walletAddress, BigInteger.valueOf(credits));
        } catch (Exception e) {
            logger.error("Failed to broadcast CCT mint transaction for settlement ID {}: {}", settlementId, e.getMessage());
            settlement.setStatus(SettlementStatus.ISSUANCE_FAILED);
            settlementRepository.saveAndFlush(settlement);
            return Optional.empty();
        }

        // 9. Immediately persist txHash as PENDING
        BlockchainTransaction tx = new BlockchainTransaction();
        tx.setTxHash(txHash);
        tx.setTransactionType(BlockchainTransactionType.MINT);
        tx.setStatus(BlockchainTransactionStatus.PENDING);
        tx.setCompany(company);
        tx.setSettlement(settlement);
        tx.setConfirmations(0);
        tx.setSubmittedAt(Instant.now());
        BlockchainTransaction savedTx = transactionRepository.saveAndFlush(tx);

        logger.info("Mint transaction recorded in database as PENDING: txHash={}, settlementId={}", txHash, settlementId);

        // 10. Poll for receipt
        return Optional.of(pollAndResolveReceipt(savedTx, settlement));
    }

    /**
     * Polls the blockchain node for the transaction receipt up to the configured timeout.
     * Updates status to CONFIRMED or FAILED based on on-chain execution status.
     * If timeout or network error occurs, transaction safely remains PENDING.
     */
    public BlockchainTransaction pollAndResolveReceipt(BlockchainTransaction tx, MonthlySettlement settlement) {
        String txHash = tx.getTxHash();
        int timeoutSeconds = blockchainProperties.getPollTimeoutSeconds();
        long deadline = System.currentTimeMillis() + (timeoutSeconds * 1000L);

        logger.info("Polling receipt for tx {} (timeout: {}s)...", txHash, timeoutSeconds);

        while (System.currentTimeMillis() < deadline) {
            try {
                Optional<TransactionReceipt> receiptOpt = connectionService.getTransactionReceipt(txHash);
                if (receiptOpt.isPresent()) {
                    TransactionReceipt receipt = receiptOpt.get();
                    return applyReceiptResult(tx, settlement, receipt);
                }
                Thread.sleep(500);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                logger.warn("Interrupted while polling receipt for tx {}", txHash);
                break;
            } catch (IOException e) {
                logger.warn("Transient RPC error while polling receipt for tx {}: {}", txHash, e.getMessage());
                // Transient error: do NOT mark failed! Keep polling until deadline
            }
        }

        logger.info("Receipt not yet available for tx {}. Transaction remains PENDING for background recovery.", txHash);
        return tx;
    }

    /**
     * Resolves an existing PENDING transaction by checking its current receipt status on-chain.
     */
    public BlockchainTransaction resolvePendingTransaction(BlockchainTransaction tx, MonthlySettlement settlement) {
        try {
            Optional<TransactionReceipt> receiptOpt = connectionService.getTransactionReceipt(tx.getTxHash());
            if (receiptOpt.isPresent()) {
                return applyReceiptResult(tx, settlement, receiptOpt.get());
            }
        } catch (IOException e) {
            logger.warn("Failed to check receipt for pending tx {}: {}", tx.getTxHash(), e.getMessage());
        }
        return tx;
    }

    /**
     * Applies the outcome of a retrieved TransactionReceipt to the BlockchainTransaction
     * and associated MonthlySettlement.
     */
    public BlockchainTransaction applyReceiptResult(BlockchainTransaction tx, MonthlySettlement settlement, TransactionReceipt receipt) {
        if (receipt.isStatusOK()) {
            tx.setStatus(BlockchainTransactionStatus.CONFIRMED);
            tx.setConfirmedAt(Instant.now());
            tx.setConfirmations(1); // 1-confirmation prototype rule
            if (receipt.getBlockNumber() != null) {
                tx.setBlockNumber(receipt.getBlockNumber().longValue());
            }
            tx.setFailureReason(null);
            transactionRepository.saveAndFlush(tx);

            if (settlement != null) {
                settlement.setStatus(SettlementStatus.ISSUED);
                settlementRepository.saveAndFlush(settlement);

                if (creditAccountingService != null && settlement.getCreditsIssued() != null && settlement.getCreditsIssued() > 0) {
                    try {
                        creditAccountingService.recordIssuance(settlement, tx, settlement.getCreditsIssued());
                    } catch (Exception e) {
                        logger.error("Failed to record issuance accounting for settlement ID {}: {}", settlement.getId(), e.getMessage());
                    }
                }
            }

            logger.info("Transaction {} CONFIRMED at block {}. Settlement ID {} marked ISSUED.",
                    tx.getTxHash(), tx.getBlockNumber(), settlement != null ? settlement.getId() : null);
        } else {
            tx.setStatus(BlockchainTransactionStatus.FAILED);
            tx.setFailureReason("Transaction reverted on-chain (status: 0x0)");
            transactionRepository.saveAndFlush(tx);

            if (settlement != null) {
                settlement.setStatus(SettlementStatus.ISSUANCE_FAILED);
                settlementRepository.saveAndFlush(settlement);
            }

            logger.error("Transaction {} FAILED/REVERTED on-chain. Settlement ID {} marked ISSUANCE_FAILED.",
                    tx.getTxHash(), settlement != null ? settlement.getId() : null);
        }
        return tx;
    }
}
