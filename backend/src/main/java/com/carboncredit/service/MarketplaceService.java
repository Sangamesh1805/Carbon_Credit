package com.carboncredit.service;

import com.carboncredit.blockchain.BlockchainConnectionService;
import com.carboncredit.blockchain.CarbonMarketplaceClient;
import com.carboncredit.config.BlockchainProperties;
import com.carboncredit.dto.*;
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

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Service managing on-chain escrow CCT marketplace listings, trading, settlements, and accounting.
 *
 * Invariants:
 * - 1 CCT = 1 tonne CO2, decimals = 0, whole credits only.
 * - Native test currency (ETH / Sepolia ETH) payments with 0% platform fee.
 * - Seller company derived strictly from JWT authentication session.
 * - Two-step on-chain listing flow: CCT approval confirmed first, then createListing.
 * - Database state transitions only upon verified on-chain receipts and events.
 * - Idempotent processing: receipts never produce duplicate business transactions.
 */
@Service
public class MarketplaceService {

    private static final Logger logger = LoggerFactory.getLogger(MarketplaceService.class);
    private static final BigDecimal WEI_PER_ETH = new BigDecimal("1000000000000000000");

    private final MarketplaceListingRepository listingRepository;
    private final BlockchainTransactionRepository blockchainTxRepository;
    private final CreditTransactionRepository creditTxRepository;
    private final CompanyRepository companyRepository;
    private final CreditAccountService creditAccountService;
    private final CarbonMarketplaceClient marketplaceClient;
    private final BlockchainConnectionService connectionService;
    private final BlockchainProperties blockchainProperties;

    public MarketplaceService(MarketplaceListingRepository listingRepository,
                              BlockchainTransactionRepository blockchainTxRepository,
                              CreditTransactionRepository creditTxRepository,
                              CompanyRepository companyRepository,
                              CreditAccountService creditAccountService,
                              CarbonMarketplaceClient marketplaceClient,
                              BlockchainConnectionService connectionService,
                              BlockchainProperties blockchainProperties) {
        this.listingRepository = listingRepository;
        this.blockchainTxRepository = blockchainTxRepository;
        this.creditTxRepository = creditTxRepository;
        this.companyRepository = companyRepository;
        this.creditAccountService = creditAccountService;
        this.marketplaceClient = marketplaceClient;
        this.connectionService = connectionService;
        this.blockchainProperties = blockchainProperties;
    }

    /**
     * Browses active marketplace listings from other companies (paginated).
     * Excludes the caller's own listings to prevent self-purchases.
     */
    @Transactional(readOnly = true)
    public Page<MarketplaceListingResponse> browseActiveListings(Long requestingCompanyId, Pageable pageable) {
        Page<MarketplaceListing> listings = (requestingCompanyId != null)
                ? listingRepository.findByActiveTrueAndCompanyIdNot(requestingCompanyId, pageable)
                : listingRepository.findByActiveTrue(pageable);

        return listings.map(l -> MarketplaceListingResponse.fromEntity(l, requestingCompanyId));
    }

    /**
     * Retrieves the company's own listings (My Listings) with optional status filtering.
     */
    @Transactional(readOnly = true)
    public Page<MarketplaceListingResponse> getMyListings(Long companyId, MarketplaceListingStatus status, Pageable pageable) {
        Page<MarketplaceListing> listings = (status != null)
                ? listingRepository.findByCompanyIdAndStatus(companyId, status, pageable)
                : listingRepository.findByCompanyId(companyId, pageable);

        return listings.map(l -> MarketplaceListingResponse.fromEntity(l, companyId));
    }

    /**
     * Retrieves full details for a single listing.
     */
    @Transactional(readOnly = true)
    public MarketplaceListingResponse getListingDetails(Long listingId, Long requestingCompanyId) {
        MarketplaceListing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found with ID: " + listingId));
        return MarketplaceListingResponse.fromEntity(listing, requestingCompanyId);
    }

    /**
     * Confirms and activates a marketplace listing after the client has executed
     * createListing(quantity, pricePerCredit, expiration) on CarbonMarketplace.sol.
     */
    @Transactional
    public MarketplaceListingResponse confirmListingCreation(Long sellerCompanyId, CreateListingConfirmRequest request) {
        Company seller = companyRepository.findById(sellerCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Seller company not found with ID: " + sellerCompanyId));

        String sellerWallet = seller.getWalletAddress();
        if (sellerWallet == null || sellerWallet.isBlank()) {
            throw new InvalidCreditOperationException("Seller company does not have a verified wallet.");
        }

        String txHash = request.getTxHash().trim();

        // 1. Check if already confirmed
        Optional<BlockchainTransaction> existingTxOpt = blockchainTxRepository.findByTxHash(txHash);
        if (existingTxOpt.isPresent() && existingTxOpt.get().getStatus() == BlockchainTransactionStatus.CONFIRMED) {
            BlockchainTransaction bTx = existingTxOpt.get();
            if (bTx.getListing() != null) {
                return MarketplaceListingResponse.fromEntity(bTx.getListing(), sellerCompanyId);
            }
        }

        // 2. Fetch on-chain transaction receipt
        TransactionReceipt receipt = fetchReceiptOrThrow(txHash);

        if (!"0x1".equalsIgnoreCase(receipt.getStatus())) {
            recordFailedTx(txHash, BlockchainTransactionType.LISTING_CREATE, seller, "On-chain transaction reverted");
            throw new InvalidCreditOperationException("Listing creation transaction failed on-chain.");
        }

        // 3. Verify target contract
        verifyContractAddress(receipt.getTo());

        // 4. Decode ListingCreated event
        List<CarbonMarketplaceClient.ListingCreatedEventResponse> events =
                marketplaceClient.getListingCreatedEvents(receipt);
        if (events.isEmpty()) {
            recordFailedTx(txHash, BlockchainTransactionType.LISTING_CREATE, seller, "ListingCreated event not found in receipt");
            throw new InvalidCreditOperationException("Transaction does not contain a valid ListingCreated event.");
        }

        CarbonMarketplaceClient.ListingCreatedEventResponse event = events.get(0);

        // 5. Verify seller matches canonical company wallet
        if (!event.seller.equalsIgnoreCase(sellerWallet)) {
            recordFailedTx(txHash, BlockchainTransactionType.LISTING_CREATE, seller,
                    "Listing seller (" + event.seller + ") does not match company wallet (" + sellerWallet + ")");
            throw new InvalidCreditOperationException("Transaction sender does not match seller company's verified wallet.");
        }

        long onChainListingId = event.listingId.longValue();
        long quantity = event.quantity.longValue();
        BigInteger priceWei = event.pricePerCredit;
        long expirationSec = event.expiration.longValue();

        // 6. Check if listing already exists by blockchainListingId
        Optional<MarketplaceListing> existingListing = listingRepository.findByBlockchainListingId(onChainListingId);
        if (existingListing.isPresent()) {
            return MarketplaceListingResponse.fromEntity(existingListing.get(), sellerCompanyId);
        }

        // 7. Persist confirmed BlockchainTransaction
        BlockchainTransaction bTx = existingTxOpt.orElseGet(() -> {
            BlockchainTransaction t = new BlockchainTransaction();
            t.setTxHash(txHash);
            t.setCompany(seller);
            return t;
        });
        bTx.setTransactionType(BlockchainTransactionType.LISTING_CREATE);
        bTx.setStatus(BlockchainTransactionStatus.CONFIRMED);
        bTx.setBlockNumber(receipt.getBlockNumber() != null ? receipt.getBlockNumber().longValue() : null);
        bTx.setConfirmations(1);
        bTx.setSubmittedAt(Instant.now());
        bTx.setConfirmedAt(Instant.now());
        bTx = blockchainTxRepository.save(bTx);

        // 8. Create and persist MarketplaceListing
        MarketplaceListing listing = new MarketplaceListing();
        listing.setCompany(seller);
        listing.setBlockchainListingId(onChainListingId);
        listing.setQuantity(quantity);
        listing.setRemainingQuantity(quantity);
        listing.setPricePerCreditWei(priceWei.toString());
        listing.setPricePerCredit(weiToEth(priceWei));
        listing.setExpiration(Instant.ofEpochSecond(expirationSec));
        listing.setStatus(MarketplaceListingStatus.ACTIVE);
        listing.setActive(true);
        listing.setBlockchainTransaction(bTx);

        MarketplaceListing savedListing = listingRepository.save(listing);
        bTx.setListing(savedListing);
        blockchainTxRepository.save(bTx);

        // 9. Update seller's escrowed balance & reconcile on-chain balance
        CarbonCreditAccount sellerAccount = creditAccountService.getOrCreateAccount(seller);
        sellerAccount.setEscrowedBalance(sellerAccount.getEscrowedBalance() + quantity);
        creditAccountService.reconcileBalance(seller);

        logger.info("Activated marketplace listing ID {} (blockchain ID {}) for company ID {} ({} CCT in escrow)",
                savedListing.getId(), onChainListingId, seller.getId(), quantity);

        return MarketplaceListingResponse.fromEntity(savedListing, sellerCompanyId);
    }

    /**
     * Confirms a marketplace purchase after the buyer has executed buy(listingId, quantity)
     * via MetaMask with the exact msg.value payment.
     */
    @Transactional
    public MarketplacePurchaseResponse confirmPurchase(Long buyerCompanyId, MarketplaceActionRequest request) {
        Company buyer = companyRepository.findById(buyerCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Buyer company not found with ID: " + buyerCompanyId));

        String buyerWallet = buyer.getWalletAddress();
        if (buyerWallet == null || buyerWallet.isBlank()) {
            throw new InvalidCreditOperationException("Buyer company does not have a verified wallet.");
        }

        String txHash = request.getTxHash().trim();

        // 1. Check idempotency
        Optional<BlockchainTransaction> existingTxOpt = blockchainTxRepository.findByTxHash(txHash);
        if (existingTxOpt.isPresent() && existingTxOpt.get().getStatus() == BlockchainTransactionStatus.CONFIRMED) {
            Optional<CreditTransaction> existingCreditTx = creditTxRepository
                    .findByBlockchainTransactionId(existingTxOpt.get().getId());
            if (existingCreditTx.isPresent()) {
                MarketplaceListing listing = existingTxOpt.get().getListing();
                return new MarketplacePurchaseResponse(
                        listing != null ? listing.getId() : null,
                        listing != null ? listing.getBlockchainListingId() : null,
                        existingCreditTx.get().getAmount(),
                        listing != null ? listing.getRemainingQuantity() : 0L,
                        listing != null ? listing.getPricePerCreditWei() : "0",
                        buyerCompanyId,
                        existingCreditTx.get().getCounterpartyCompany() != null ? existingCreditTx.get().getCounterpartyCompany().getId() : null,
                        existingCreditTx.get().getId(),
                        null,
                        creditAccountService.getOrCreateAccount(buyer).getBalance(),
                        txHash
                );
            }
        }

        // 2. Fetch on-chain receipt
        TransactionReceipt receipt = fetchReceiptOrThrow(txHash);

        if (!"0x1".equalsIgnoreCase(receipt.getStatus())) {
            recordFailedTx(txHash, BlockchainTransactionType.PURCHASE, buyer, "On-chain purchase transaction reverted");
            throw new InvalidCreditOperationException("Purchase transaction failed on-chain.");
        }

        // 3. Verify target contract
        verifyContractAddress(receipt.getTo());

        // 4. Decode ListingPurchased event
        List<CarbonMarketplaceClient.ListingPurchasedEventResponse> events =
                marketplaceClient.getListingPurchasedEvents(receipt);
        if (events.isEmpty()) {
            recordFailedTx(txHash, BlockchainTransactionType.PURCHASE, buyer, "ListingPurchased event not found in receipt");
            throw new InvalidCreditOperationException("Transaction does not contain a valid ListingPurchased event.");
        }

        CarbonMarketplaceClient.ListingPurchasedEventResponse event = events.get(0);

        // 5. Verify buyer matches canonical buyer company wallet
        if (!event.buyer.equalsIgnoreCase(buyerWallet)) {
            recordFailedTx(txHash, BlockchainTransactionType.PURCHASE, buyer,
                    "Event buyer (" + event.buyer + ") does not match company wallet (" + buyerWallet + ")");
            throw new InvalidCreditOperationException("Transaction buyer does not match authenticated company's verified wallet.");
        }

        // 6. Prevent self-purchase
        if (event.buyer.equalsIgnoreCase(event.seller)) {
            throw new InvalidCreditOperationException("Companies cannot purchase from their own marketplace listings.");
        }

        long onChainListingId = event.listingId.longValue();
        long purchasedQuantity = event.quantity.longValue();
        BigInteger totalPriceWei = event.totalPrice;

        // 7. Find listing in database
        MarketplaceListing listing = listingRepository.findByBlockchainListingId(onChainListingId)
                .orElseThrow(() -> new ResourceNotFoundException("Marketplace listing with blockchain ID " + onChainListingId + " not found"));

        Company seller = listing.getCompany();

        // 8. Update listing remaining quantity and status
        long remaining = Math.max(0L, listing.getRemainingQuantity() - purchasedQuantity);
        listing.setRemainingQuantity(remaining);
        if (remaining == 0L) {
            listing.setStatus(MarketplaceListingStatus.SOLD_OUT);
            listing.setActive(false);
        } else {
            listing.setStatus(MarketplaceListingStatus.PARTIALLY_SOLD);
            listing.setActive(true);
        }
        listingRepository.save(listing);

        // 9. Record BlockchainTransaction
        BlockchainTransaction bTx = existingTxOpt.orElseGet(() -> {
            BlockchainTransaction t = new BlockchainTransaction();
            t.setTxHash(txHash);
            t.setCompany(buyer);
            return t;
        });
        bTx.setTransactionType(BlockchainTransactionType.PURCHASE);
        bTx.setStatus(BlockchainTransactionStatus.CONFIRMED);
        bTx.setListing(listing);
        bTx.setBlockNumber(receipt.getBlockNumber() != null ? receipt.getBlockNumber().longValue() : null);
        bTx.setConfirmations(1);
        bTx.setSubmittedAt(Instant.now());
        bTx.setConfirmedAt(Instant.now());
        bTx = blockchainTxRepository.save(bTx);

        // 10. Record CreditTransaction for Buyer (PURCHASE)
        CreditTransaction buyerCreditTx = new CreditTransaction();
        buyerCreditTx.setCompany(buyer);
        buyerCreditTx.setCounterpartyCompany(seller);
        buyerCreditTx.setTransactionType(CreditTransactionType.PURCHASE);
        buyerCreditTx.setAmount(purchasedQuantity);
        buyerCreditTx.setListing(listing);
        buyerCreditTx.setBlockchainTransaction(bTx);
        buyerCreditTx.setStatus(CreditTransactionStatus.COMPLETED);
        buyerCreditTx.setTimestamp(Instant.now());
        CreditTransaction savedBuyerTx = creditTxRepository.save(buyerCreditTx);

        // 11. Record CreditTransaction for Seller (SALE)
        CreditTransaction sellerCreditTx = new CreditTransaction();
        sellerCreditTx.setCompany(seller);
        sellerCreditTx.setCounterpartyCompany(buyer);
        sellerCreditTx.setTransactionType(CreditTransactionType.SALE);
        sellerCreditTx.setAmount(purchasedQuantity);
        sellerCreditTx.setListing(listing);
        sellerCreditTx.setBlockchainTransaction(bTx);
        sellerCreditTx.setStatus(CreditTransactionStatus.COMPLETED);
        sellerCreditTx.setTimestamp(Instant.now());
        CreditTransaction savedSellerTx = creditTxRepository.save(sellerCreditTx);

        // 12. Update balances and statistics
        CarbonCreditAccount buyerAccount = creditAccountService.getOrCreateAccount(buyer);
        buyerAccount.setTotalPurchased(buyerAccount.getTotalPurchased() + purchasedQuantity);
        creditAccountService.reconcileBalance(buyer);

        CarbonCreditAccount sellerAccount = creditAccountService.getOrCreateAccount(seller);
        sellerAccount.setTotalSold(sellerAccount.getTotalSold() + purchasedQuantity);
        sellerAccount.setEscrowedBalance(Math.max(0L, sellerAccount.getEscrowedBalance() - purchasedQuantity));
        creditAccountService.reconcileBalance(seller);

        logger.info("Processed CCT purchase: listing ID {}, qty {}, buyer ID {}, seller ID {}, totalWei {}",
                listing.getId(), purchasedQuantity, buyer.getId(), seller.getId(), totalPriceWei);

        return new MarketplacePurchaseResponse(
                listing.getId(),
                onChainListingId,
                purchasedQuantity,
                remaining,
                totalPriceWei.toString(),
                buyer.getId(),
                seller.getId(),
                savedBuyerTx.getId(),
                savedSellerTx.getId(),
                buyerAccount.getBalance(),
                txHash
        );
    }

    /**
     * Confirms cancellation of an active listing after seller executes cancelListing(listingId).
     */
    @Transactional
    public MarketplaceListingResponse confirmCancellation(Long sellerCompanyId, Long listingId, MarketplaceActionRequest request) {
        MarketplaceListing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found with ID: " + listingId));

        if (!listing.getCompany().getId().equals(sellerCompanyId)) {
            throw new InvalidCreditOperationException("Only the seller company may cancel this listing.");
        }

        Company seller = listing.getCompany();
        String txHash = request.getTxHash().trim();

        TransactionReceipt receipt = fetchReceiptOrThrow(txHash);
        if (!"0x1".equalsIgnoreCase(receipt.getStatus())) {
            recordFailedTx(txHash, BlockchainTransactionType.LISTING_CANCEL, seller, "Cancellation transaction reverted");
            throw new InvalidCreditOperationException("Cancellation transaction failed on-chain.");
        }

        verifyContractAddress(receipt.getTo());

        List<CarbonMarketplaceClient.ListingCancelledEventResponse> events =
                marketplaceClient.getListingCancelledEvents(receipt);
        if (events.isEmpty()) {
            recordFailedTx(txHash, BlockchainTransactionType.LISTING_CANCEL, seller, "ListingCancelled event not found");
            throw new InvalidCreditOperationException("ListingCancelled event not found in receipt.");
        }

        CarbonMarketplaceClient.ListingCancelledEventResponse event = events.get(0);
        long returnedQty = event.returnedQuantity.longValue();

        // Update listing
        listing.setStatus(MarketplaceListingStatus.CANCELLED);
        listing.setActive(false);
        listing.setRemainingQuantity(0L);
        MarketplaceListing savedListing = listingRepository.save(listing);

        // Record BlockchainTransaction
        BlockchainTransaction bTx = new BlockchainTransaction();
        bTx.setTxHash(txHash);
        bTx.setCompany(seller);
        bTx.setListing(listing);
        bTx.setTransactionType(BlockchainTransactionType.LISTING_CANCEL);
        bTx.setStatus(BlockchainTransactionStatus.CONFIRMED);
        bTx.setBlockNumber(receipt.getBlockNumber() != null ? receipt.getBlockNumber().longValue() : null);
        bTx.setConfirmations(1);
        bTx.setConfirmedAt(Instant.now());
        blockchainTxRepository.save(bTx);

        // Release seller escrowed balance and reconcile wallet
        CarbonCreditAccount sellerAccount = creditAccountService.getOrCreateAccount(seller);
        sellerAccount.setEscrowedBalance(Math.max(0L, sellerAccount.getEscrowedBalance() - returnedQty));
        creditAccountService.reconcileBalance(seller);

        logger.info("Cancelled marketplace listing ID {}, returned {} CCT to seller ID {}",
                listing.getId(), returnedQty, seller.getId());

        return MarketplaceListingResponse.fromEntity(savedListing, sellerCompanyId);
    }

    /**
     * Confirms processing of an expired listing after expireListing(listingId) is executed.
     */
    @Transactional
    public MarketplaceListingResponse confirmExpiration(Long companyId, Long listingId, MarketplaceActionRequest request) {
        MarketplaceListing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Listing not found with ID: " + listingId));

        Company seller = listing.getCompany();
        String txHash = request.getTxHash().trim();

        TransactionReceipt receipt = fetchReceiptOrThrow(txHash);
        if (!"0x1".equalsIgnoreCase(receipt.getStatus())) {
            recordFailedTx(txHash, BlockchainTransactionType.LISTING_EXPIRE, seller, "Expiration transaction reverted");
            throw new InvalidCreditOperationException("Expiration transaction failed on-chain.");
        }

        verifyContractAddress(receipt.getTo());

        List<CarbonMarketplaceClient.ListingExpiredEventResponse> events =
                marketplaceClient.getListingExpiredEvents(receipt);
        if (events.isEmpty()) {
            recordFailedTx(txHash, BlockchainTransactionType.LISTING_EXPIRE, seller, "ListingExpired event not found");
            throw new InvalidCreditOperationException("ListingExpired event not found in receipt.");
        }

        CarbonMarketplaceClient.ListingExpiredEventResponse event = events.get(0);
        long returnedQty = event.returnedQuantity.longValue();

        // Update listing
        listing.setStatus(MarketplaceListingStatus.EXPIRED);
        listing.setActive(false);
        listing.setRemainingQuantity(0L);
        MarketplaceListing savedListing = listingRepository.save(listing);

        // Record BlockchainTransaction
        BlockchainTransaction bTx = new BlockchainTransaction();
        bTx.setTxHash(txHash);
        bTx.setCompany(seller);
        bTx.setListing(listing);
        bTx.setTransactionType(BlockchainTransactionType.LISTING_EXPIRE);
        bTx.setStatus(BlockchainTransactionStatus.CONFIRMED);
        bTx.setBlockNumber(receipt.getBlockNumber() != null ? receipt.getBlockNumber().longValue() : null);
        bTx.setConfirmations(1);
        bTx.setConfirmedAt(Instant.now());
        blockchainTxRepository.save(bTx);

        // Release seller escrowed balance and reconcile wallet
        CarbonCreditAccount sellerAccount = creditAccountService.getOrCreateAccount(seller);
        sellerAccount.setEscrowedBalance(Math.max(0L, sellerAccount.getEscrowedBalance() - returnedQty));
        creditAccountService.reconcileBalance(seller);

        logger.info("Processed expiration for listing ID {}, returned {} CCT to seller ID {}",
                listing.getId(), returnedQty, seller.getId());

        return MarketplaceListingResponse.fromEntity(savedListing, companyId);
    }

    // ---- Recovery Handlers for Background Scanner ----

    @Transactional
    public void applyListingCreateReceipt(BlockchainTransaction tx, TransactionReceipt receipt) {
        if (!"0x1".equalsIgnoreCase(receipt.getStatus())) {
            tx.setStatus(BlockchainTransactionStatus.FAILED);
            tx.setFailureReason("Transaction reverted on-chain");
            blockchainTxRepository.save(tx);
            return;
        }

        List<CarbonMarketplaceClient.ListingCreatedEventResponse> events =
                marketplaceClient.getListingCreatedEvents(receipt);
        if (events.isEmpty()) {
            tx.setStatus(BlockchainTransactionStatus.FAILED);
            tx.setFailureReason("ListingCreated event not found in receipt");
            blockchainTxRepository.save(tx);
            return;
        }

        CarbonMarketplaceClient.ListingCreatedEventResponse event = events.get(0);
        Company seller = tx.getCompany();

        long onChainListingId = event.listingId.longValue();
        Optional<MarketplaceListing> existing = listingRepository.findByBlockchainListingId(onChainListingId);
        if (existing.isEmpty() && seller != null) {
            MarketplaceListing listing = new MarketplaceListing();
            listing.setCompany(seller);
            listing.setBlockchainListingId(onChainListingId);
            listing.setQuantity(event.quantity.longValue());
            listing.setRemainingQuantity(event.quantity.longValue());
            listing.setPricePerCreditWei(event.pricePerCredit.toString());
            listing.setPricePerCredit(weiToEth(event.pricePerCredit));
            listing.setExpiration(Instant.ofEpochSecond(event.expiration.longValue()));
            listing.setStatus(MarketplaceListingStatus.ACTIVE);
            listing.setActive(true);
            listing.setBlockchainTransaction(tx);
            listingRepository.save(listing);

            CarbonCreditAccount account = creditAccountService.getOrCreateAccount(seller);
            account.setEscrowedBalance(account.getEscrowedBalance() + event.quantity.longValue());
            creditAccountService.reconcileBalance(seller);
        }

        tx.setStatus(BlockchainTransactionStatus.CONFIRMED);
        tx.setBlockNumber(receipt.getBlockNumber() != null ? receipt.getBlockNumber().longValue() : null);
        tx.setConfirmations(1);
        tx.setConfirmedAt(Instant.now());
        blockchainTxRepository.save(tx);
    }

    @Transactional
    public void applyPurchaseReceipt(BlockchainTransaction tx, TransactionReceipt receipt) {
        if (!"0x1".equalsIgnoreCase(receipt.getStatus())) {
            tx.setStatus(BlockchainTransactionStatus.FAILED);
            tx.setFailureReason("Purchase transaction reverted on-chain");
            blockchainTxRepository.save(tx);
            return;
        }

        List<CarbonMarketplaceClient.ListingPurchasedEventResponse> events =
                marketplaceClient.getListingPurchasedEvents(receipt);
        if (events.isEmpty()) {
            tx.setStatus(BlockchainTransactionStatus.FAILED);
            tx.setFailureReason("ListingPurchased event missing");
            blockchainTxRepository.save(tx);
            return;
        }

        CarbonMarketplaceClient.ListingPurchasedEventResponse event = events.get(0);
        MarketplaceListing listing = listingRepository.findByBlockchainListingId(event.listingId.longValue()).orElse(null);
        if (listing == null) {
            tx.setStatus(BlockchainTransactionStatus.FAILED);
            tx.setFailureReason("Listing with blockchain ID " + event.listingId + " not found");
            blockchainTxRepository.save(tx);
            return;
        }

        // Idempotency: verify if credit transactions already exist
        Optional<CreditTransaction> existing = creditTxRepository.findByBlockchainTransactionId(tx.getId());
        if (existing.isEmpty()) {
            long purchasedQty = event.quantity.longValue();
            long newRemaining = Math.max(0L, listing.getRemainingQuantity() - purchasedQty);
            listing.setRemainingQuantity(newRemaining);
            if (newRemaining == 0L) {
                listing.setStatus(MarketplaceListingStatus.SOLD_OUT);
                listing.setActive(false);
            } else {
                listing.setStatus(MarketplaceListingStatus.PARTIALLY_SOLD);
                listing.setActive(true);
            }
            listingRepository.save(listing);

            Company buyer = tx.getCompany();
            Company seller = listing.getCompany();

            CreditTransaction buyerCreditTx = new CreditTransaction();
            buyerCreditTx.setCompany(buyer);
            buyerCreditTx.setCounterpartyCompany(seller);
            buyerCreditTx.setTransactionType(CreditTransactionType.PURCHASE);
            buyerCreditTx.setAmount(purchasedQty);
            buyerCreditTx.setListing(listing);
            buyerCreditTx.setBlockchainTransaction(tx);
            buyerCreditTx.setStatus(CreditTransactionStatus.COMPLETED);
            buyerCreditTx.setTimestamp(Instant.now());
            creditTxRepository.save(buyerCreditTx);

            CreditTransaction sellerCreditTx = new CreditTransaction();
            sellerCreditTx.setCompany(seller);
            sellerCreditTx.setCounterpartyCompany(buyer);
            sellerCreditTx.setTransactionType(CreditTransactionType.SALE);
            sellerCreditTx.setAmount(purchasedQty);
            sellerCreditTx.setListing(listing);
            sellerCreditTx.setBlockchainTransaction(tx);
            sellerCreditTx.setStatus(CreditTransactionStatus.COMPLETED);
            sellerCreditTx.setTimestamp(Instant.now());
            creditTxRepository.save(sellerCreditTx);

            if (buyer != null) {
                CarbonCreditAccount buyerAccount = creditAccountService.getOrCreateAccount(buyer);
                buyerAccount.setTotalPurchased(buyerAccount.getTotalPurchased() + purchasedQty);
                creditAccountService.reconcileBalance(buyer);
            }

            if (seller != null) {
                CarbonCreditAccount sellerAccount = creditAccountService.getOrCreateAccount(seller);
                sellerAccount.setTotalSold(sellerAccount.getTotalSold() + purchasedQty);
                sellerAccount.setEscrowedBalance(Math.max(0L, sellerAccount.getEscrowedBalance() - purchasedQty));
                creditAccountService.reconcileBalance(seller);
            }
        }

        tx.setStatus(BlockchainTransactionStatus.CONFIRMED);
        tx.setBlockNumber(receipt.getBlockNumber() != null ? receipt.getBlockNumber().longValue() : null);
        tx.setConfirmations(1);
        tx.setConfirmedAt(Instant.now());
        blockchainTxRepository.save(tx);
    }

    // ---- Private Helpers ----

    private TransactionReceipt fetchReceiptOrThrow(String txHash) {
        try {
            Optional<TransactionReceipt> receiptOpt = connectionService.getTransactionReceipt(txHash);
            if (receiptOpt.isEmpty()) {
                throw new InvalidCreditOperationException("Transaction " + txHash + " is still unmined in the mempool. Please retry shortly.");
            }
            return receiptOpt.get();
        } catch (InvalidCreditOperationException e) {
            throw e;
        } catch (Exception e) {
            logger.warn("Could not retrieve receipt for tx {}: {}", txHash, e.getMessage());
            throw new InvalidCreditOperationException("Unable to query blockchain receipt: " + e.getMessage());
        }
    }

    private void verifyContractAddress(String toAddress) {
        String expectedAddress = marketplaceClient.getContractAddress();
        if (toAddress == null || expectedAddress == null ||
                !expectedAddress.equalsIgnoreCase(Keys.toChecksumAddress(toAddress))) {
            throw new InvalidCreditOperationException("Transaction target address does not match marketplace contract address.");
        }
    }

    private void recordFailedTx(String txHash, BlockchainTransactionType type, Company company, String reason) {
        try {
            BlockchainTransaction bTx = blockchainTxRepository.findByTxHash(txHash).orElseGet(() -> {
                BlockchainTransaction t = new BlockchainTransaction();
                t.setTxHash(txHash);
                t.setCompany(company);
                t.setTransactionType(type);
                return t;
            });
            bTx.setStatus(BlockchainTransactionStatus.FAILED);
            bTx.setFailureReason(reason);
            bTx.setConfirmedAt(Instant.now());
            blockchainTxRepository.save(bTx);
        } catch (Exception e) {
            logger.warn("Failed to record failed blockchain transaction {}: {}", txHash, e.getMessage());
        }
    }

    private BigDecimal weiToEth(BigInteger wei) {
        if (wei == null) return BigDecimal.ZERO;
        return new BigDecimal(wei).divide(WEI_PER_ETH, 8, RoundingMode.HALF_UP);
    }
}
