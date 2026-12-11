package com.carboncredit.service;

import com.carboncredit.blockchain.BlockchainConnectionService;
import com.carboncredit.blockchain.CarbonMarketplaceClient;
import com.carboncredit.config.BlockchainProperties;
import com.carboncredit.dto.CreateListingConfirmRequest;
import com.carboncredit.dto.MarketplaceActionRequest;
import com.carboncredit.dto.MarketplaceListingResponse;
import com.carboncredit.dto.MarketplacePurchaseResponse;
import com.carboncredit.entity.*;
import com.carboncredit.entity.enums.*;
import com.carboncredit.exception.InvalidCreditOperationException;
import com.carboncredit.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.web3j.crypto.Keys;
import org.web3j.protocol.core.methods.response.TransactionReceipt;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("MarketplaceService Unit Tests")
class MarketplaceServiceTest {

    @Mock private MarketplaceListingRepository listingRepository;
    @Mock private BlockchainTransactionRepository blockchainTxRepository;
    @Mock private CreditTransactionRepository creditTxRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private CreditAccountService creditAccountService;
    @Mock private CarbonMarketplaceClient marketplaceClient;
    @Mock private BlockchainConnectionService connectionService;
    @Mock private BlockchainProperties blockchainProperties;

    private MarketplaceService marketplaceService;

    private Company sellerCompany;
    private Company buyerCompany;
    private CarbonCreditAccount sellerAccount;
    private CarbonCreditAccount buyerAccount;

    private final String sellerWallet = "0x70997970C51812dc3A010C7d01b50e0d17dc79C8";
    private final String buyerWallet = "0x3C44CdDdB6a900fa2b585dd299e03d12FA4293BC";
    private final String marketplaceContract = "0x9fE46736679d2D9a65F0992F2272dE9f3c7fa6e0";
    private final String testTxHash = "0x1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef";

    @BeforeEach
    void setUp() {
        marketplaceService = new MarketplaceService(
                listingRepository,
                blockchainTxRepository,
                creditTxRepository,
                companyRepository,
                creditAccountService,
                marketplaceClient,
                connectionService,
                blockchainProperties
        );

        sellerCompany = new Company();
        sellerCompany.setId(1L);
        sellerCompany.setName("Seller Corp");
        sellerCompany.setWalletAddress(Keys.toChecksumAddress(sellerWallet));

        buyerCompany = new Company();
        buyerCompany.setId(2L);
        buyerCompany.setName("Buyer Corp");
        buyerCompany.setWalletAddress(Keys.toChecksumAddress(buyerWallet));

        sellerAccount = new CarbonCreditAccount();
        sellerAccount.setId(10L);
        sellerAccount.setCompany(sellerCompany);
        sellerAccount.setBalance(100L);
        sellerAccount.setEscrowedBalance(0L);
        sellerAccount.setTotalEarned(100L);
        sellerAccount.setTotalSold(0L);

        buyerAccount = new CarbonCreditAccount();
        buyerAccount.setId(20L);
        buyerAccount.setCompany(buyerCompany);
        buyerAccount.setBalance(10L);
        buyerAccount.setEscrowedBalance(0L);
        buyerAccount.setTotalEarned(10L);
        buyerAccount.setTotalPurchased(0L);

        lenient().when(marketplaceClient.getContractAddress()).thenReturn(marketplaceContract);
    }

    @Test
    @DisplayName("confirmListingCreation: successfully activates listing and increases seller escrowed balance")
    void testConfirmListingCreation_Success() throws IOException {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(sellerCompany));
        when(blockchainTxRepository.findByTxHash(testTxHash)).thenReturn(Optional.empty());

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.getStatus()).thenReturn("0x1");
        when(receipt.getTo()).thenReturn(marketplaceContract);
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.of(receipt));

        CarbonMarketplaceClient.ListingCreatedEventResponse event = new CarbonMarketplaceClient.ListingCreatedEventResponse();
        event.listingId = BigInteger.valueOf(42L);
        event.seller = Keys.toChecksumAddress(sellerWallet);
        event.quantity = BigInteger.valueOf(20L);
        event.pricePerCredit = new BigInteger("50000000000000000"); // 0.05 ETH
        event.expiration = BigInteger.valueOf(Instant.now().getEpochSecond() + 86400L);

        when(marketplaceClient.getListingCreatedEvents(receipt)).thenReturn(List.of(event));
        when(listingRepository.findByBlockchainListingId(42L)).thenReturn(Optional.empty());

        when(blockchainTxRepository.save(any(BlockchainTransaction.class))).thenAnswer(i -> i.getArgument(0));
        when(listingRepository.save(any(MarketplaceListing.class))).thenAnswer(i -> {
            MarketplaceListing l = i.getArgument(0);
            l.setId(101L);
            return l;
        });
        when(creditAccountService.getOrCreateAccount(sellerCompany)).thenReturn(sellerAccount);

        CreateListingConfirmRequest req = new CreateListingConfirmRequest(testTxHash);
        MarketplaceListingResponse response = marketplaceService.confirmListingCreation(1L, req);

        assertNotNull(response);
        assertEquals(101L, response.getId());
        assertEquals(42L, response.getBlockchainListingId());
        assertEquals(20L, response.getQuantity());
        assertEquals(20L, response.getRemainingQuantity());
        assertEquals(MarketplaceListingStatus.ACTIVE, response.getStatus());
        assertTrue(response.isActive());
        assertTrue(response.isOwnListing());

        // Escrowed balance increased
        assertEquals(20L, sellerAccount.getEscrowedBalance());
        verify(creditAccountService).reconcileBalance(sellerCompany);
    }

    @Test
    @DisplayName("confirmListingCreation: rejects when sender does not match company verified wallet")
    void testConfirmListingCreation_WalletMismatch() throws IOException {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(sellerCompany));
        when(blockchainTxRepository.findByTxHash(testTxHash)).thenReturn(Optional.empty());

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.getStatus()).thenReturn("0x1");
        when(receipt.getTo()).thenReturn(marketplaceContract);
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.of(receipt));

        CarbonMarketplaceClient.ListingCreatedEventResponse event = new CarbonMarketplaceClient.ListingCreatedEventResponse();
        event.listingId = BigInteger.valueOf(42L);
        event.seller = Keys.toChecksumAddress("0x999999cf1046e68e36E1aA2E0E07105eDDD1f08E"); // different address
        event.quantity = BigInteger.valueOf(20L);
        event.pricePerCredit = BigInteger.valueOf(1000L);
        event.expiration = BigInteger.valueOf(Instant.now().getEpochSecond() + 86400L);

        when(marketplaceClient.getListingCreatedEvents(receipt)).thenReturn(List.of(event));

        CreateListingConfirmRequest req = new CreateListingConfirmRequest(testTxHash);
        assertThrows(InvalidCreditOperationException.class, () ->
                marketplaceService.confirmListingCreation(1L, req));
    }

    @Test
    @DisplayName("confirmListingCreation: idempotent when already confirmed")
    void testConfirmListingCreation_Idempotency() {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(sellerCompany));

        MarketplaceListing existingListing = new MarketplaceListing();
        existingListing.setId(101L);
        existingListing.setCompany(sellerCompany);
        existingListing.setBlockchainListingId(42L);
        existingListing.setQuantity(20L);
        existingListing.setRemainingQuantity(20L);
        existingListing.setStatus(MarketplaceListingStatus.ACTIVE);

        BlockchainTransaction confirmedTx = new BlockchainTransaction();
        confirmedTx.setTxHash(testTxHash);
        confirmedTx.setStatus(BlockchainTransactionStatus.CONFIRMED);
        confirmedTx.setListing(existingListing);

        when(blockchainTxRepository.findByTxHash(testTxHash)).thenReturn(Optional.of(confirmedTx));

        CreateListingConfirmRequest req = new CreateListingConfirmRequest(testTxHash);
        MarketplaceListingResponse response = marketplaceService.confirmListingCreation(1L, req);

        assertEquals(101L, response.getId());
        verifyNoInteractions(connectionService);
    }

    @Test
    @DisplayName("confirmPurchase: partial purchase updates remaining quantity, status PARTIALLY_SOLD, and accounting")
    void testConfirmPurchase_PartialPurchase_Success() throws IOException {
        when(companyRepository.findById(2L)).thenReturn(Optional.of(buyerCompany));
        when(blockchainTxRepository.findByTxHash(testTxHash)).thenReturn(Optional.empty());

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.getStatus()).thenReturn("0x1");
        when(receipt.getTo()).thenReturn(marketplaceContract);
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.of(receipt));

        CarbonMarketplaceClient.ListingPurchasedEventResponse event = new CarbonMarketplaceClient.ListingPurchasedEventResponse();
        event.listingId = BigInteger.valueOf(42L);
        event.buyer = Keys.toChecksumAddress(buyerWallet);
        event.seller = Keys.toChecksumAddress(sellerWallet);
        event.quantity = BigInteger.valueOf(4L);
        event.totalPrice = new BigInteger("200000000000000000"); // 0.2 ETH

        when(marketplaceClient.getListingPurchasedEvents(receipt)).thenReturn(List.of(event));

        MarketplaceListing listing = new MarketplaceListing();
        listing.setId(101L);
        listing.setCompany(sellerCompany);
        listing.setBlockchainListingId(42L);
        listing.setQuantity(10L);
        listing.setRemainingQuantity(10L);
        listing.setStatus(MarketplaceListingStatus.ACTIVE);
        listing.setPricePerCreditWei("50000000000000000");

        when(listingRepository.findByBlockchainListingId(42L)).thenReturn(Optional.of(listing));
        when(blockchainTxRepository.save(any(BlockchainTransaction.class))).thenAnswer(i -> i.getArgument(0));

        CreditTransaction mockBuyerCreditTx = new CreditTransaction();
        mockBuyerCreditTx.setId(201L);
        CreditTransaction mockSellerCreditTx = new CreditTransaction();
        mockSellerCreditTx.setId(202L);
        when(creditTxRepository.save(any(CreditTransaction.class)))
                .thenReturn(mockBuyerCreditTx)
                .thenReturn(mockSellerCreditTx);

        sellerAccount.setEscrowedBalance(10L);
        when(creditAccountService.getOrCreateAccount(buyerCompany)).thenReturn(buyerAccount);
        when(creditAccountService.getOrCreateAccount(sellerCompany)).thenReturn(sellerAccount);

        MarketplaceActionRequest req = new MarketplaceActionRequest(testTxHash);
        MarketplacePurchaseResponse response = marketplaceService.confirmPurchase(2L, req);

        assertNotNull(response);
        assertEquals(4L, response.getQuantityPurchased());
        assertEquals(6L, response.getRemainingQuantity());
        assertEquals(MarketplaceListingStatus.PARTIALLY_SOLD, listing.getStatus());
        assertTrue(listing.isActive());

        // Accounting verification
        assertEquals(4L, buyerAccount.getTotalPurchased());
        assertEquals(4L, sellerAccount.getTotalSold());
        assertEquals(6L, sellerAccount.getEscrowedBalance()); // reduced by 4
        verify(creditAccountService).reconcileBalance(buyerCompany);
        verify(creditAccountService).reconcileBalance(sellerCompany);
        verify(creditTxRepository, times(2)).save(any(CreditTransaction.class));
    }

    @Test
    @DisplayName("confirmPurchase: full purchase marks listing SOLD_OUT and inactive")
    void testConfirmPurchase_FullPurchase_Success() throws IOException {
        when(companyRepository.findById(2L)).thenReturn(Optional.of(buyerCompany));
        when(blockchainTxRepository.findByTxHash(testTxHash)).thenReturn(Optional.empty());

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.getStatus()).thenReturn("0x1");
        when(receipt.getTo()).thenReturn(marketplaceContract);
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.of(receipt));

        CarbonMarketplaceClient.ListingPurchasedEventResponse event = new CarbonMarketplaceClient.ListingPurchasedEventResponse();
        event.listingId = BigInteger.valueOf(42L);
        event.buyer = Keys.toChecksumAddress(buyerWallet);
        event.seller = Keys.toChecksumAddress(sellerWallet);
        event.quantity = BigInteger.valueOf(6L);
        event.totalPrice = new BigInteger("300000000000000000");

        when(marketplaceClient.getListingPurchasedEvents(receipt)).thenReturn(List.of(event));

        MarketplaceListing listing = new MarketplaceListing();
        listing.setId(101L);
        listing.setCompany(sellerCompany);
        listing.setBlockchainListingId(42L);
        listing.setQuantity(10L);
        listing.setRemainingQuantity(6L);
        listing.setStatus(MarketplaceListingStatus.PARTIALLY_SOLD);

        when(listingRepository.findByBlockchainListingId(42L)).thenReturn(Optional.of(listing));
        when(blockchainTxRepository.save(any(BlockchainTransaction.class))).thenAnswer(i -> i.getArgument(0));

        CreditTransaction mockCreditTx = new CreditTransaction();
        mockCreditTx.setId(201L);
        when(creditTxRepository.save(any(CreditTransaction.class))).thenReturn(mockCreditTx);

        sellerAccount.setEscrowedBalance(6L);
        when(creditAccountService.getOrCreateAccount(buyerCompany)).thenReturn(buyerAccount);
        when(creditAccountService.getOrCreateAccount(sellerCompany)).thenReturn(sellerAccount);

        MarketplaceActionRequest req = new MarketplaceActionRequest(testTxHash);
        MarketplacePurchaseResponse response = marketplaceService.confirmPurchase(2L, req);

        assertEquals(0L, response.getRemainingQuantity());
        assertEquals(MarketplaceListingStatus.SOLD_OUT, listing.getStatus());
        assertFalse(listing.isActive());
        assertEquals(0L, sellerAccount.getEscrowedBalance());
    }

    @Test
    @DisplayName("confirmPurchase: rejects self-purchases")
    void testConfirmPurchase_SelfPurchaseRejected() throws IOException {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(sellerCompany)); // buyer is seller
        when(blockchainTxRepository.findByTxHash(testTxHash)).thenReturn(Optional.empty());

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.getStatus()).thenReturn("0x1");
        when(receipt.getTo()).thenReturn(marketplaceContract);
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.of(receipt));

        CarbonMarketplaceClient.ListingPurchasedEventResponse event = new CarbonMarketplaceClient.ListingPurchasedEventResponse();
        event.listingId = BigInteger.valueOf(42L);
        event.buyer = Keys.toChecksumAddress(sellerWallet);
        event.seller = Keys.toChecksumAddress(sellerWallet);
        event.quantity = BigInteger.valueOf(5L);
        event.totalPrice = BigInteger.valueOf(5000L);

        when(marketplaceClient.getListingPurchasedEvents(receipt)).thenReturn(List.of(event));

        MarketplaceActionRequest req = new MarketplaceActionRequest(testTxHash);
        assertThrows(InvalidCreditOperationException.class, () ->
                marketplaceService.confirmPurchase(1L, req));
    }

    @Test
    @DisplayName("confirmCancellation: cancels listing and returns escrow to seller")
    void testConfirmCancellation_Success() throws IOException {
        MarketplaceListing listing = new MarketplaceListing();
        listing.setId(101L);
        listing.setCompany(sellerCompany);
        listing.setBlockchainListingId(42L);
        listing.setQuantity(20L);
        listing.setRemainingQuantity(15L);
        listing.setStatus(MarketplaceListingStatus.ACTIVE);

        when(listingRepository.findById(101L)).thenReturn(Optional.of(listing));

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.getStatus()).thenReturn("0x1");
        when(receipt.getTo()).thenReturn(marketplaceContract);
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.of(receipt));

        CarbonMarketplaceClient.ListingCancelledEventResponse event = new CarbonMarketplaceClient.ListingCancelledEventResponse();
        event.listingId = BigInteger.valueOf(42L);
        event.seller = Keys.toChecksumAddress(sellerWallet);
        event.returnedQuantity = BigInteger.valueOf(15L);

        when(marketplaceClient.getListingCancelledEvents(receipt)).thenReturn(List.of(event));
        when(listingRepository.save(any(MarketplaceListing.class))).thenAnswer(i -> i.getArgument(0));

        sellerAccount.setEscrowedBalance(15L);
        when(creditAccountService.getOrCreateAccount(sellerCompany)).thenReturn(sellerAccount);

        MarketplaceActionRequest req = new MarketplaceActionRequest(testTxHash);
        MarketplaceListingResponse response = marketplaceService.confirmCancellation(1L, 101L, req);

        assertEquals(MarketplaceListingStatus.CANCELLED, response.getStatus());
        assertFalse(response.isActive());
        assertEquals(0L, response.getRemainingQuantity());
        assertEquals(0L, sellerAccount.getEscrowedBalance());
        verify(creditAccountService).reconcileBalance(sellerCompany);
    }

    @Test
    @DisplayName("confirmCancellation: non-seller cannot cancel listing")
    void testConfirmCancellation_NonSellerRejected() {
        MarketplaceListing listing = new MarketplaceListing();
        listing.setId(101L);
        listing.setCompany(sellerCompany); // owner is sellerCompany (ID 1)

        when(listingRepository.findById(101L)).thenReturn(Optional.of(listing));

        MarketplaceActionRequest req = new MarketplaceActionRequest(testTxHash);
        // BuyerCompany (ID 2) attempts to cancel
        assertThrows(InvalidCreditOperationException.class, () ->
                marketplaceService.confirmCancellation(2L, 101L, req));
    }

    @Test
    @DisplayName("confirmExpiration: marks listing EXPIRED and returns escrow to seller")
    void testConfirmExpiration_Success() throws IOException {
        MarketplaceListing listing = new MarketplaceListing();
        listing.setId(101L);
        listing.setCompany(sellerCompany);
        listing.setBlockchainListingId(42L);
        listing.setQuantity(20L);
        listing.setRemainingQuantity(20L);
        listing.setStatus(MarketplaceListingStatus.ACTIVE);

        when(listingRepository.findById(101L)).thenReturn(Optional.of(listing));

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.getStatus()).thenReturn("0x1");
        when(receipt.getTo()).thenReturn(marketplaceContract);
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.of(receipt));

        CarbonMarketplaceClient.ListingExpiredEventResponse event = new CarbonMarketplaceClient.ListingExpiredEventResponse();
        event.listingId = BigInteger.valueOf(42L);
        event.seller = Keys.toChecksumAddress(sellerWallet);
        event.returnedQuantity = BigInteger.valueOf(20L);

        when(marketplaceClient.getListingExpiredEvents(receipt)).thenReturn(List.of(event));
        when(listingRepository.save(any(MarketplaceListing.class))).thenAnswer(i -> i.getArgument(0));

        sellerAccount.setEscrowedBalance(20L);
        when(creditAccountService.getOrCreateAccount(sellerCompany)).thenReturn(sellerAccount);

        MarketplaceActionRequest req = new MarketplaceActionRequest(testTxHash);
        MarketplaceListingResponse response = marketplaceService.confirmExpiration(1L, 101L, req);

        assertEquals(MarketplaceListingStatus.EXPIRED, response.getStatus());
        assertFalse(response.isActive());
        assertEquals(0L, sellerAccount.getEscrowedBalance());
    }

    @Test
    @DisplayName("browseActiveListings: excludes requesting company's own listings")
    void testBrowseActiveListings_ExcludesOwn() {
        MarketplaceListing peerListing = new MarketplaceListing();
        peerListing.setId(102L);
        peerListing.setCompany(buyerCompany);
        peerListing.setQuantity(50L);
        peerListing.setRemainingQuantity(50L);
        peerListing.setStatus(MarketplaceListingStatus.ACTIVE);

        Page<MarketplaceListing> page = new PageImpl<>(List.of(peerListing));
        when(listingRepository.findByActiveTrueAndCompanyIdNot(eq(1L), any(PageRequest.class))).thenReturn(page);

        Page<MarketplaceListingResponse> result = marketplaceService.browseActiveListings(1L, PageRequest.of(0, 10));

        assertEquals(1, result.getTotalElements());
        assertFalse(result.getContent().get(0).isOwnListing());
        assertEquals(buyerCompany.getId(), result.getContent().get(0).getCompanyId());
    }
}
