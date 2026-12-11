package com.carboncredit.blockchain;

import com.carboncredit.config.BlockchainProperties;
import com.carboncredit.entity.BlockchainTransaction;
import com.carboncredit.entity.enums.BlockchainTransactionStatus;
import com.carboncredit.entity.enums.BlockchainTransactionType;
import com.carboncredit.repository.BlockchainTransactionRepository;
import com.carboncredit.service.CreditAccountingService;
import com.carboncredit.service.MarketplaceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.web3j.protocol.core.methods.response.TransactionReceipt;

import java.util.List;
import java.util.Optional;

/**
 * Background recovery service for pending blockchain transactions.
 *
 * Responsibilities:
 * - Scans for PENDING BlockchainTransaction records on application startup (restart recovery)
 * - Periodically audits PENDING transactions via @Scheduled task
 * - Queries on-chain receipts and resolves transactions to CONFIRMED or FAILED
 * - Preserves PENDING state if receipt is not yet mined or node is temporarily unreachable
 * - Supports MINT, TRANSFER, RETIRE, LISTING_CREATE, and PURCHASE transaction types
 * - NEVER creates duplicate transactions
 */
@Service
public class BlockchainTransactionRecoveryService implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(BlockchainTransactionRecoveryService.class);

    private final BlockchainProperties blockchainProperties;
    private final BlockchainConnectionService connectionService;
    private final BlockchainMintingService mintingService;
    private final BlockchainTransactionRepository transactionRepository;
    private final CreditAccountingService creditAccountingService;
    private final MarketplaceService marketplaceService;

    public BlockchainTransactionRecoveryService(BlockchainProperties blockchainProperties,
                                                BlockchainConnectionService connectionService,
                                                BlockchainMintingService mintingService,
                                                BlockchainTransactionRepository transactionRepository) {
        this(blockchainProperties, connectionService, mintingService, transactionRepository, null, null);
    }

    @Autowired
    public BlockchainTransactionRecoveryService(BlockchainProperties blockchainProperties,
                                                BlockchainConnectionService connectionService,
                                                BlockchainMintingService mintingService,
                                                BlockchainTransactionRepository transactionRepository,
                                                @Autowired(required = false) CreditAccountingService creditAccountingService,
                                                @Autowired(required = false) MarketplaceService marketplaceService) {
        this.blockchainProperties = blockchainProperties;
        this.connectionService = connectionService;
        this.mintingService = mintingService;
        this.transactionRepository = transactionRepository;
        this.creditAccountingService = creditAccountingService;
        this.marketplaceService = marketplaceService;
    }

    @Override
    public void run(ApplicationArguments args) {
        logger.info("Running startup pending blockchain transaction recovery check...");
        recoverPendingTransactions();
    }

    @Scheduled(fixedDelayString = "${app.blockchain.recovery-interval-ms:60000}")
    public void scheduledPendingTransactionAudit() {
        recoverPendingTransactions();
    }

    /**
     * Finds and audits all PENDING blockchain transactions against the connected blockchain node.
     */
    @Transactional
    public int recoverPendingTransactions() {
        if (!blockchainProperties.isConfigured()) {
            logger.debug("Blockchain integration is not configured. Skipping pending transaction recovery.");
            return 0;
        }

        List<BlockchainTransaction> pendingTxs = transactionRepository.findByStatus(BlockchainTransactionStatus.PENDING);
        if (pendingTxs.isEmpty()) {
            logger.debug("No pending blockchain transactions to recover.");
            return 0;
        }

        logger.info("Found {} pending blockchain transaction(s). Auditing on-chain status...", pendingTxs.size());
        int resolvedCount = 0;

        for (BlockchainTransaction tx : pendingTxs) {
            try {
                Optional<TransactionReceipt> receiptOpt = connectionService.getTransactionReceipt(tx.getTxHash());
                if (receiptOpt.isPresent()) {
                    TransactionReceipt receipt = receiptOpt.get();
                    BlockchainTransactionType type = tx.getTransactionType();

                    if (type == BlockchainTransactionType.TRANSFER && creditAccountingService != null) {
                        creditAccountingService.applyTransferReceipt(tx, receipt);
                    } else if (type == BlockchainTransactionType.RETIRE && creditAccountingService != null) {
                        creditAccountingService.applyRetirementReceipt(tx, receipt);
                    } else if ((type == BlockchainTransactionType.LISTING_CREATE || type == BlockchainTransactionType.LIST) && marketplaceService != null) {
                        marketplaceService.applyListingCreateReceipt(tx, receipt);
                    } else if ((type == BlockchainTransactionType.PURCHASE || type == BlockchainTransactionType.BUY) && marketplaceService != null) {
                        marketplaceService.applyPurchaseReceipt(tx, receipt);
                    } else {
                        mintingService.applyReceiptResult(tx, tx.getSettlement(), receipt);
                    }
                    resolvedCount++;
                    logger.info("Recovered pending tx {}: new status is {}", tx.getTxHash(), tx.getStatus());
                } else {
                    logger.debug("Pending tx {} is still unmined in mempool. Remaining PENDING.", tx.getTxHash());
                }
            } catch (Exception e) {
                logger.warn("Could not check receipt for pending tx {}: {}. Will retry on next recovery cycle.",
                        tx.getTxHash(), e.getMessage());
            }
        }

        logger.info("Pending blockchain transaction recovery cycle complete. Resolved {} of {} transactions.",
                resolvedCount, pendingTxs.size());
        return resolvedCount;
    }
}
