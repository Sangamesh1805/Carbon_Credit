package com.carboncredit.service;

import com.carboncredit.blockchain.BlockchainConnectionService;
import com.carboncredit.blockchain.CarbonCreditTokenClient;
import com.carboncredit.dto.CreditRetireRequest;
import com.carboncredit.dto.CreditTransactionResponse;
import com.carboncredit.dto.CreditTransferRequest;
import com.carboncredit.entity.*;
import com.carboncredit.entity.enums.*;
import com.carboncredit.exception.InvalidCreditOperationException;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.web3j.crypto.Keys;
import org.web3j.protocol.core.methods.response.TransactionReceipt;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Service managing business credit operations and audit history:
 * - Issuance accounting (triggered upon verified settlement mint confirmation)
 * - Company-to-company CCT transfers (verified from MetaMask-signed transactions)
 * - Permanent CCT retirement (burn) and deficit settlement resolution
 * - Credit transaction history queries
 */
@Service
public class CreditAccountingService {

    private static final Logger logger = LoggerFactory.getLogger(CreditAccountingService.class);

    private final CreditTransactionRepository creditTransactionRepository;
    private final BlockchainTransactionRepository blockchainTransactionRepository;
    private final MonthlySettlementRepository settlementRepository;
    private final CompanyRepository companyRepository;
    private final CreditAccountService creditAccountService;
    private final CarbonCreditTokenClient cctClient;
    private final BlockchainConnectionService connectionService;

    public CreditAccountingService(CreditTransactionRepository creditTransactionRepository,
                                   BlockchainTransactionRepository blockchainTransactionRepository,
                                   MonthlySettlementRepository settlementRepository,
                                   CompanyRepository companyRepository,
                                   CreditAccountService creditAccountService,
                                   CarbonCreditTokenClient cctClient,
                                   BlockchainConnectionService connectionService) {
        this.creditTransactionRepository = creditTransactionRepository;
        this.blockchainTransactionRepository = blockchainTransactionRepository;
        this.settlementRepository = settlementRepository;
        this.companyRepository = companyRepository;
        this.creditAccountService = creditAccountService;
        this.cctClient = cctClient;
        this.connectionService = connectionService;
    }

    /**
     * Records a completed CCT issuance following confirmed blockchain minting.
     * Guaranteed to be idempotent: retries or restarts will not create duplicate issuance records.
     */
    @Transactional
    public CreditTransaction recordIssuance(MonthlySettlement settlement, BlockchainTransaction blockchainTx, Long amount) {
        Company company = settlement.getCompany();

        // 1. Idempotency check: does an ISSUANCE CreditTransaction already exist for this settlement?
        Optional<CreditTransaction> existing = creditTransactionRepository
                .findBySettlementIdAndTransactionType(settlement.getId(), CreditTransactionType.ISSUANCE);

        if (existing.isPresent()) {
            logger.info("Issuance CreditTransaction already recorded for settlement ID: {}", settlement.getId());
            return existing.get();
        }

        // 2. Create and persist CreditTransaction
        CreditTransaction tx = new CreditTransaction();
        tx.setCompany(company);
        tx.setTransactionType(CreditTransactionType.ISSUANCE);
        tx.setAmount(amount);
        tx.setSettlement(settlement);
        tx.setBlockchainTransaction(blockchainTx);
        tx.setStatus(CreditTransactionStatus.COMPLETED);
        tx.setTimestamp(Instant.now());
        CreditTransaction savedTx = creditTransactionRepository.save(tx);

        // 3. Update CarbonCreditAccount totals & reconcile on-chain balance
        CarbonCreditAccount account = creditAccountService.getOrCreateAccount(company);
        account.setTotalEarned(account.getTotalEarned() + amount);
        creditAccountService.reconcileBalance(company);

        logger.info("Recorded completed CCT issuance of {} credits for company ID: {}, settlement ID: {}",
                amount, company.getId(), settlement.getId());
        return savedTx;
    }

    /**
     * Processes and verifies a company-to-company credit transfer executed client-side via MetaMask.
     */
    @Transactional
    public CreditTransactionResponse processTransfer(Long senderCompanyId, CreditTransferRequest request) {
        Company sender = companyRepository.findById(senderCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Sender company not found with ID: " + senderCompanyId));

        String senderWallet = sender.getWalletAddress();
        if (senderWallet == null || senderWallet.isBlank()) {
            throw new InvalidCreditOperationException("Sender company does not have a verified wallet.");
        }

        String normalizedRecipient;
        try {
            normalizedRecipient = Keys.toChecksumAddress(request.getRecipientWallet().trim());
        } catch (Exception e) {
            throw new InvalidCreditOperationException("Invalid recipient wallet address: " + request.getRecipientWallet());
        }

        if (senderWallet.equalsIgnoreCase(normalizedRecipient)) {
            throw new InvalidCreditOperationException("Cannot transfer credits to the same wallet address.");
        }

        String txHash = request.getTxHash().trim();

        // Check if already processed
        Optional<BlockchainTransaction> existingTxOpt = blockchainTransactionRepository.findByTxHash(txHash);
        if (existingTxOpt.isPresent() && existingTxOpt.get().getStatus() == BlockchainTransactionStatus.CONFIRMED) {
            Optional<CreditTransaction> existingCreditTx = creditTransactionRepository
                    .findByBlockchainTransactionId(existingTxOpt.get().getId());
            if (existingCreditTx.isPresent()) {
                return CreditTransactionResponse.fromEntity(existingCreditTx.get());
            }
        }

        // Query receipt on-chain
        Optional<TransactionReceipt> receiptOpt;
        try {
            receiptOpt = connectionService.getTransactionReceipt(txHash);
        } catch (Exception e) {
            logger.warn("Failed to retrieve receipt for transfer tx {}: {}", txHash, e.getMessage());
            throw new InvalidCreditOperationException("Could not verify transaction on blockchain: " + e.getMessage());
        }

        if (receiptOpt.isEmpty()) {
            // Receipt not yet mined — record as PENDING
            BlockchainTransaction pendingTx = existingTxOpt.orElseGet(() -> {
                BlockchainTransaction tx = new BlockchainTransaction();
                tx.setTxHash(txHash);
                tx.setTransactionType(BlockchainTransactionType.TRANSFER);
                tx.setStatus(BlockchainTransactionStatus.PENDING);
                tx.setCompany(sender);
                tx.setConfirmations(0);
                tx.setSubmittedAt(Instant.now());
                return blockchainTransactionRepository.save(tx);
            });

            CreditTransaction creditTx = new CreditTransaction();
            creditTx.setCompany(sender);
            creditTx.setTransactionType(CreditTransactionType.TRANSFER);
            creditTx.setAmount(request.getAmount());
            creditTx.setBlockchainTransaction(pendingTx);
            creditTx.setStatus(CreditTransactionStatus.PENDING);
            creditTx.setTimestamp(Instant.now());
            CreditTransaction saved = creditTransactionRepository.save(creditTx);

            return CreditTransactionResponse.fromEntity(saved);
        }

        TransactionReceipt receipt = receiptOpt.get();
        return applyTransferReceipt(sender, normalizedRecipient, request.getAmount(), txHash, receipt);
    }

    /**
     * Recovery entry point for PENDING transfer transactions.
     */
    @Transactional
    public void applyTransferReceipt(BlockchainTransaction tx, TransactionReceipt receipt) {
        Company sender = tx.getCompany();
        if (!receipt.isStatusOK()) {
            logger.warn("Pending transfer tx {} reverted on-chain.", tx.getTxHash());
            tx.setStatus(BlockchainTransactionStatus.FAILED);
            tx.setConfirmedAt(Instant.now());
            blockchainTransactionRepository.save(tx);

            creditTransactionRepository.findByBlockchainTransactionId(tx.getId()).ifPresent(ct -> {
                ct.setStatus(CreditTransactionStatus.FAILED);
                creditTransactionRepository.save(ct);
            });
            return;
        }

        List<CarbonCreditTokenClient.TransferEventResponse> transferEvents = cctClient.getTransferEvents(receipt);
        Optional<CarbonCreditTokenClient.TransferEventResponse> matchingEvent = transferEvents.stream()
                .filter(e -> e.from != null && sender != null && e.from.equalsIgnoreCase(sender.getWalletAddress()))
                .findFirst();

        if (matchingEvent.isEmpty()) {
            logger.warn("Pending transfer tx {} does not contain matching Transfer event for sender {}.",
                    tx.getTxHash(), sender != null ? sender.getWalletAddress() : null);
            tx.setStatus(BlockchainTransactionStatus.FAILED);
            tx.setConfirmedAt(Instant.now());
            blockchainTransactionRepository.save(tx);
            return;
        }

        CarbonCreditTokenClient.TransferEventResponse event = matchingEvent.get();
        applyTransferReceipt(sender, Keys.toChecksumAddress(event.to), event.value.longValue(), tx.getTxHash(), receipt);
    }

    /**
     * Validates and applies a confirmed Transfer receipt.
     */
    @Transactional
    public CreditTransactionResponse applyTransferReceipt(Company sender, String normalizedRecipient,
                                                          Long amount, String txHash, TransactionReceipt receipt) {
        if (!receipt.isStatusOK()) {
            throw new InvalidCreditOperationException("Blockchain transfer transaction reverted on-chain.");
        }

        // Verify Transfer event logs
        List<CarbonCreditTokenClient.TransferEventResponse> transferEvents = cctClient.getTransferEvents(receipt);
        boolean eventFound = transferEvents.stream().anyMatch(e ->
                e.from != null && e.from.equalsIgnoreCase(sender.getWalletAddress())
                && e.to != null && e.to.equalsIgnoreCase(normalizedRecipient)
                && e.value != null && e.value.longValue() == amount
        );

        if (!eventFound) {
            throw new InvalidCreditOperationException(
                    "Blockchain receipt does not contain matching Transfer event (sender: " + sender.getWalletAddress()
                    + ", recipient: " + normalizedRecipient + ", amount: " + amount + ")");
        }

        // Update or create BlockchainTransaction
        BlockchainTransaction bTx = blockchainTransactionRepository.findByTxHash(txHash).orElseGet(() -> {
            BlockchainTransaction tx = new BlockchainTransaction();
            tx.setTxHash(txHash);
            tx.setTransactionType(BlockchainTransactionType.TRANSFER);
            tx.setCompany(sender);
            return tx;
        });
        bTx.setStatus(BlockchainTransactionStatus.CONFIRMED);
        bTx.setConfirmations(1);
        if (receipt.getBlockNumber() != null) {
            bTx.setBlockNumber(receipt.getBlockNumber().longValue());
        }
        bTx.setConfirmedAt(Instant.now());
        bTx = blockchainTransactionRepository.save(bTx);

        // Find if recipient wallet belongs to a registered company
        Optional<Company> recipientCompanyOpt = companyRepository.findByWalletAddress(normalizedRecipient);

        // Create or update CreditTransaction
        final BlockchainTransaction finalBTx = bTx;
        CreditTransaction creditTx = creditTransactionRepository.findByBlockchainTransactionId(bTx.getId())
                .orElseGet(() -> {
                    CreditTransaction ct = new CreditTransaction();
                    ct.setCompany(sender);
                    ct.setBlockchainTransaction(finalBTx);
                    return ct;
                });

        creditTx.setCounterpartyCompany(recipientCompanyOpt.orElse(null));
        creditTx.setTransactionType(CreditTransactionType.TRANSFER);
        creditTx.setAmount(amount);
        creditTx.setStatus(CreditTransactionStatus.COMPLETED);
        creditTx.setTimestamp(Instant.now());
        CreditTransaction savedCreditTx = creditTransactionRepository.save(creditTx);

        // Update sender accounting & reconcile balance
        CarbonCreditAccount senderAccount = creditAccountService.getOrCreateAccount(sender);
        senderAccount.setTotalTransferred(senderAccount.getTotalTransferred() + amount);
        creditAccountService.reconcileBalance(sender);

        // If recipient company is registered on platform, reconcile recipient balance
        recipientCompanyOpt.ifPresent(creditAccountService::reconcileBalance);

        logger.info("Successfully verified transfer of {} CCT from {} to {} (txHash={})",
                amount, sender.getWalletAddress(), normalizedRecipient, txHash);
        return CreditTransactionResponse.fromEntity(savedCreditTx);
    }

    /**
     * Processes and verifies a permanent credit retirement (burn) executed client-side via MetaMask.
     * Can optionally resolve an outstanding deficit settlement.
     */
    @Transactional
    public CreditTransactionResponse processRetirement(Long companyId, CreditRetireRequest request) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        String walletAddress = company.getWalletAddress();
        if (walletAddress == null || walletAddress.isBlank()) {
            throw new InvalidCreditOperationException("Company does not have a verified wallet.");
        }

        String txHash = request.getTxHash().trim();

        // Check if already processed
        Optional<BlockchainTransaction> existingTxOpt = blockchainTransactionRepository.findByTxHash(txHash);
        if (existingTxOpt.isPresent() && existingTxOpt.get().getStatus() == BlockchainTransactionStatus.CONFIRMED) {
            Optional<CreditTransaction> existingCreditTx = creditTransactionRepository
                    .findByBlockchainTransactionId(existingTxOpt.get().getId());
            if (existingCreditTx.isPresent()) {
                return CreditTransactionResponse.fromEntity(existingCreditTx.get());
            }
        }

        // Query receipt on-chain
        Optional<TransactionReceipt> receiptOpt;
        try {
            receiptOpt = connectionService.getTransactionReceipt(txHash);
        } catch (Exception e) {
            logger.warn("Failed to retrieve receipt for retirement tx {}: {}", txHash, e.getMessage());
            throw new InvalidCreditOperationException("Could not verify transaction on blockchain: " + e.getMessage());
        }

        if (receiptOpt.isEmpty()) {
            BlockchainTransaction pendingTx = existingTxOpt.orElseGet(() -> {
                BlockchainTransaction tx = new BlockchainTransaction();
                tx.setTxHash(txHash);
                tx.setTransactionType(BlockchainTransactionType.RETIRE);
                tx.setStatus(BlockchainTransactionStatus.PENDING);
                tx.setCompany(company);
                tx.setConfirmations(0);
                tx.setSubmittedAt(Instant.now());
                return blockchainTransactionRepository.save(tx);
            });

            CreditTransaction creditTx = new CreditTransaction();
            creditTx.setCompany(company);
            creditTx.setTransactionType(CreditTransactionType.RETIREMENT);
            creditTx.setAmount(request.getAmount());
            creditTx.setBlockchainTransaction(pendingTx);
            creditTx.setStatus(CreditTransactionStatus.PENDING);
            creditTx.setTimestamp(Instant.now());
            CreditTransaction saved = creditTransactionRepository.save(creditTx);

            return CreditTransactionResponse.fromEntity(saved);
        }

        TransactionReceipt receipt = receiptOpt.get();
        return applyRetirementReceipt(company, request.getAmount(), request.getSettlementId(), txHash, receipt);
    }

    /**
     * Recovery entry point for PENDING retirement transactions.
     */
    @Transactional
    public void applyRetirementReceipt(BlockchainTransaction tx, TransactionReceipt receipt) {
        Company company = tx.getCompany();
        if (!receipt.isStatusOK()) {
            logger.warn("Pending retirement tx {} reverted on-chain.", tx.getTxHash());
            tx.setStatus(BlockchainTransactionStatus.FAILED);
            tx.setConfirmedAt(Instant.now());
            blockchainTransactionRepository.save(tx);

            creditTransactionRepository.findByBlockchainTransactionId(tx.getId()).ifPresent(ct -> {
                ct.setStatus(CreditTransactionStatus.FAILED);
                creditTransactionRepository.save(ct);
            });
            return;
        }

        List<CarbonCreditTokenClient.CreditsRetiredEventResponse> retiredEvents = cctClient.getCreditsRetiredEvents(receipt);
        Optional<CarbonCreditTokenClient.CreditsRetiredEventResponse> matchingEvent = retiredEvents.stream()
                .filter(e -> e.account != null && company != null && e.account.equalsIgnoreCase(company.getWalletAddress()))
                .findFirst();

        if (matchingEvent.isEmpty()) {
            logger.warn("Pending retirement tx {} does not contain matching CreditsRetired event for company {}.",
                    tx.getTxHash(), company != null ? company.getWalletAddress() : null);
            tx.setStatus(BlockchainTransactionStatus.FAILED);
            tx.setConfirmedAt(Instant.now());
            blockchainTransactionRepository.save(tx);
            return;
        }

        CarbonCreditTokenClient.CreditsRetiredEventResponse event = matchingEvent.get();
        Long settlementId = creditTransactionRepository.findByBlockchainTransactionId(tx.getId())
                .map(ct -> ct.getSettlement() != null ? ct.getSettlement().getId() : null)
                .orElse(null);

        applyRetirementReceipt(company, event.amount.longValue(), settlementId, tx.getTxHash(), receipt);
    }

    /**
     * Validates and applies a confirmed CreditsRetired receipt.
     */
    @Transactional
    public CreditTransactionResponse applyRetirementReceipt(Company company, Long amount, Long settlementId,
                                                            String txHash, TransactionReceipt receipt) {
        if (!receipt.isStatusOK()) {
            throw new InvalidCreditOperationException("Blockchain retirement transaction reverted on-chain.");
        }

        // Verify CreditsRetired event log
        List<CarbonCreditTokenClient.CreditsRetiredEventResponse> retiredEvents = cctClient.getCreditsRetiredEvents(receipt);
        boolean eventFound = retiredEvents.stream().anyMatch(e ->
                e.account != null && e.account.equalsIgnoreCase(company.getWalletAddress())
                && e.amount != null && e.amount.longValue() == amount
        );

        if (!eventFound) {
            throw new InvalidCreditOperationException(
                    "Blockchain receipt does not contain matching CreditsRetired event for wallet " + company.getWalletAddress());
        }

        // Update or create BlockchainTransaction
        BlockchainTransaction bTx = blockchainTransactionRepository.findByTxHash(txHash).orElseGet(() -> {
            BlockchainTransaction tx = new BlockchainTransaction();
            tx.setTxHash(txHash);
            tx.setTransactionType(BlockchainTransactionType.RETIRE);
            tx.setCompany(company);
            return tx;
        });
        bTx.setStatus(BlockchainTransactionStatus.CONFIRMED);
        bTx.setConfirmations(1);
        if (receipt.getBlockNumber() != null) {
            bTx.setBlockNumber(receipt.getBlockNumber().longValue());
        }
        bTx.setConfirmedAt(Instant.now());
        bTx = blockchainTransactionRepository.save(bTx);

        // Handle Deficit Settlement Resolution if linked
        MonthlySettlement settlement = null;
        if (settlementId != null) {
            settlement = settlementRepository.findById(settlementId)
                    .orElseThrow(() -> new ResourceNotFoundException("MonthlySettlement not found with ID: " + settlementId));

            if (!settlement.getCompany().getId().equals(company.getId())) {
                throw new InvalidCreditOperationException("Cannot resolve a settlement belonging to another company.");
            }

            if (settlement.getStatus() != SettlementStatus.CREDIT_REQUIRED
                    && settlement.getStatus() != SettlementStatus.PARTIALLY_RESOLVED) {
                throw new InvalidCreditOperationException(
                        "Settlement ID " + settlementId + " is not in an unresolved deficit state (current status: " + settlement.getStatus() + ")");
            }

            long currentRetired = settlement.getCreditsRetired() != null ? settlement.getCreditsRetired() : 0L;
            long updatedRetired = currentRetired + amount;
            settlement.setCreditsRetired(updatedRetired);

            long required = settlement.getCreditsRequired() != null ? settlement.getCreditsRequired() : 0L;
            if (updatedRetired >= required) {
                settlement.setStatus(SettlementStatus.RESOLVED);
                logger.info("Settlement ID {} fully RESOLVED by retired credits: retired={}/required={}",
                        settlement.getId(), updatedRetired, required);
            } else {
                settlement.setStatus(SettlementStatus.PARTIALLY_RESOLVED);
                logger.info("Settlement ID {} PARTIALLY_RESOLVED by retired credits: retired={}/required={}",
                        settlement.getId(), updatedRetired, required);
            }
            settlement = settlementRepository.save(settlement);
        }

        // Create CreditTransaction
        final BlockchainTransaction finalBTx = bTx;
        final MonthlySettlement finalSettlement = settlement;
        CreditTransaction creditTx = creditTransactionRepository.findByBlockchainTransactionId(bTx.getId())
                .orElseGet(() -> {
                    CreditTransaction ct = new CreditTransaction();
                    ct.setCompany(company);
                    ct.setBlockchainTransaction(finalBTx);
                    return ct;
                });

        creditTx.setTransactionType(CreditTransactionType.RETIREMENT);
        creditTx.setAmount(amount);
        creditTx.setSettlement(finalSettlement);
        creditTx.setStatus(CreditTransactionStatus.COMPLETED);
        creditTx.setTimestamp(Instant.now());
        CreditTransaction saved = creditTransactionRepository.save(creditTx);

        // Update CarbonCreditAccount totals & reconcile on-chain balance
        CarbonCreditAccount account = creditAccountService.getOrCreateAccount(company);
        account.setTotalRetired(account.getTotalRetired() + amount);
        creditAccountService.reconcileBalance(company);

        logger.info("Successfully recorded retirement of {} CCT for company ID: {} (txHash={})",
                amount, company.getId(), txHash);
        return CreditTransactionResponse.fromEntity(saved);
    }

    /**
     * Lists paginated credit transactions for an authenticated company.
     */
    @Transactional(readOnly = true)
    public Page<CreditTransactionResponse> getTransactions(Long companyId, Pageable pageable) {
        return creditTransactionRepository
                .findByCompanyIdOrCounterpartyCompanyId(companyId, companyId, pageable)
                .map(CreditTransactionResponse::fromEntity);
    }
}
