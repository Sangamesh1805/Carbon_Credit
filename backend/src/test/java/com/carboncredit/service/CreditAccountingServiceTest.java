package com.carboncredit.service;

import com.carboncredit.blockchain.BlockchainConnectionService;
import com.carboncredit.blockchain.CarbonCreditTokenClient;
import com.carboncredit.dto.CreditRetireRequest;
import com.carboncredit.dto.CreditTransactionResponse;
import com.carboncredit.dto.CreditTransferRequest;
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
import org.web3j.crypto.Keys;
import org.web3j.protocol.core.methods.response.TransactionReceipt;

import java.io.IOException;
import java.math.BigInteger;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreditAccountingService Unit Tests")
class CreditAccountingServiceTest {

    @Mock private CreditTransactionRepository creditTransactionRepository;
    @Mock private BlockchainTransactionRepository blockchainTransactionRepository;
    @Mock private MonthlySettlementRepository settlementRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private CreditAccountService creditAccountService;
    @Mock private CarbonCreditTokenClient cctClient;
    @Mock private BlockchainConnectionService connectionService;

    private CreditAccountingService creditAccountingService;

    private Company senderCompany;
    private Company recipientCompany;
    private CarbonCreditAccount senderAccount;
    private MonthlySettlement settlement;
    private BlockchainTransaction mintTx;

    private final String senderWallet = "0x70997970C51812dc3A010C7d01b50e0d17dc79C8";
    private final String recipientWallet = "0x3C44CdDdB6a900fa2b585dd299e03d12FA4293BC";
    private final String testTxHash = "0x1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef";

    @BeforeEach
    void setUp() {
        creditAccountingService = new CreditAccountingService(
                creditTransactionRepository,
                blockchainTransactionRepository,
                settlementRepository,
                companyRepository,
                creditAccountService,
                cctClient,
                connectionService
        );

        senderCompany = new Company();
        senderCompany.setId(1L);
        senderCompany.setName("Sender Corp");
        senderCompany.setWalletAddress(Keys.toChecksumAddress(senderWallet));

        recipientCompany = new Company();
        recipientCompany.setId(2L);
        recipientCompany.setName("Recipient Corp");
        recipientCompany.setWalletAddress(Keys.toChecksumAddress(recipientWallet));

        senderAccount = new CarbonCreditAccount();
        senderAccount.setId(10L);
        senderAccount.setCompany(senderCompany);
        senderAccount.setBalance(50L);
        senderAccount.setTotalEarned(50L);
        senderAccount.setTotalTransferred(0L);
        senderAccount.setTotalRetired(0L);

        settlement = new MonthlySettlement();
        settlement.setId(100L);
        settlement.setCompany(senderCompany);
        settlement.setYear(2026);
        settlement.setMonth(5);
        settlement.setCreditsIssued(25L);
        settlement.setStatus(SettlementStatus.ISSUED);

        mintTx = new BlockchainTransaction();
        mintTx.setId(500L);
        mintTx.setTxHash(testTxHash);
        mintTx.setStatus(BlockchainTransactionStatus.CONFIRMED);
        mintTx.setTransactionType(BlockchainTransactionType.MINT);
    }

    // ==========================================
    // ISSUANCE ACCOUNTING TESTS
    // ==========================================

    @Test
    @DisplayName("Should record issuance, update totalEarned, and reconcile on-chain balance")
    void shouldRecordIssuanceSuccessfully() {
        when(creditTransactionRepository.findBySettlementIdAndTransactionType(100L, CreditTransactionType.ISSUANCE))
                .thenReturn(Optional.empty());
        when(creditTransactionRepository.save(any(CreditTransaction.class))).thenAnswer(invocation -> {
            CreditTransaction ct = invocation.getArgument(0);
            ct.setId(1001L);
            return ct;
        });
        when(creditAccountService.getOrCreateAccount(senderCompany)).thenReturn(senderAccount);

        CreditTransaction result = creditAccountingService.recordIssuance(settlement, mintTx, 25L);

        assertNotNull(result);
        assertEquals(CreditTransactionType.ISSUANCE, result.getTransactionType());
        assertEquals(25L, result.getAmount());
        assertEquals(CreditTransactionStatus.COMPLETED, result.getStatus());
        assertEquals(75L, senderAccount.getTotalEarned()); // 50 + 25
        verify(creditAccountService).reconcileBalance(senderCompany);
        verify(creditTransactionRepository).save(any(CreditTransaction.class));
    }

    @Test
    @DisplayName("Should be idempotent and not create duplicate issuance records for the same settlement")
    void shouldNotDuplicateIssuanceForSameSettlement() {
        CreditTransaction existingCt = new CreditTransaction();
        existingCt.setId(888L);
        existingCt.setTransactionType(CreditTransactionType.ISSUANCE);
        existingCt.setAmount(25L);

        when(creditTransactionRepository.findBySettlementIdAndTransactionType(100L, CreditTransactionType.ISSUANCE))
                .thenReturn(Optional.of(existingCt));

        CreditTransaction result = creditAccountingService.recordIssuance(settlement, mintTx, 25L);

        assertEquals(888L, result.getId());
        verify(creditTransactionRepository, never()).save(any());
        verify(creditAccountService, never()).getOrCreateAccount(any());
    }

    // ==========================================
    // TRANSFER TESTS
    // ==========================================

    @Test
    @DisplayName("Should verify and apply confirmed transfer to registered recipient company")
    void shouldProcessTransferSuccessfully() throws IOException {
        CreditTransferRequest request = new CreditTransferRequest();
        request.setRecipientWallet(recipientWallet);
        request.setAmount(10L);
        request.setTxHash(testTxHash);

        when(companyRepository.findById(1L)).thenReturn(Optional.of(senderCompany));
        when(blockchainTransactionRepository.findByTxHash(testTxHash)).thenReturn(Optional.empty());

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.isStatusOK()).thenReturn(true);
        when(receipt.getBlockNumber()).thenReturn(BigInteger.valueOf(12345));
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.of(receipt));

        CarbonCreditTokenClient.TransferEventResponse transferEvent = new CarbonCreditTokenClient.TransferEventResponse();
        transferEvent.from = senderWallet;
        transferEvent.to = recipientWallet;
        transferEvent.value = BigInteger.valueOf(10);
        when(cctClient.getTransferEvents(receipt)).thenReturn(List.of(transferEvent));

        when(blockchainTransactionRepository.save(any(BlockchainTransaction.class))).thenAnswer(i -> i.getArgument(0));
        when(companyRepository.findByWalletAddress(Keys.toChecksumAddress(recipientWallet)))
                .thenReturn(Optional.of(recipientCompany));
        when(creditTransactionRepository.findByBlockchainTransactionId(any())).thenReturn(Optional.empty());
        when(creditTransactionRepository.save(any(CreditTransaction.class))).thenAnswer(i -> {
            CreditTransaction ct = i.getArgument(0);
            ct.setId(2001L);
            return ct;
        });
        when(creditAccountService.getOrCreateAccount(senderCompany)).thenReturn(senderAccount);

        CreditTransactionResponse response = creditAccountingService.processTransfer(1L, request);

        assertNotNull(response);
        assertEquals(CreditTransactionType.TRANSFER, response.getTransactionType());
        assertEquals(10L, response.getAmount());
        assertEquals(CreditTransactionStatus.COMPLETED, response.getStatus());
        assertEquals(10L, senderAccount.getTotalTransferred());
        verify(creditAccountService).reconcileBalance(senderCompany);
        verify(creditAccountService).reconcileBalance(recipientCompany);
    }

    @Test
    @DisplayName("Should reject transfer if sender has no verified wallet")
    void shouldRejectTransferWhenSenderHasNoWallet() {
        senderCompany.setWalletAddress(null);
        when(companyRepository.findById(1L)).thenReturn(Optional.of(senderCompany));

        CreditTransferRequest request = new CreditTransferRequest();
        request.setRecipientWallet(recipientWallet);
        request.setAmount(5L);
        request.setTxHash(testTxHash);

        assertThrows(InvalidCreditOperationException.class, () ->
                creditAccountingService.processTransfer(1L, request));
    }

    @Test
    @DisplayName("Should reject transfer if recipient is the sender's own wallet")
    void shouldRejectTransferToSelf() {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(senderCompany));

        CreditTransferRequest request = new CreditTransferRequest();
        request.setRecipientWallet(senderWallet); // self
        request.setAmount(5L);
        request.setTxHash(testTxHash);

        assertThrows(InvalidCreditOperationException.class, () ->
                creditAccountingService.processTransfer(1L, request));
    }

    @Test
    @DisplayName("Should reject transfer when transaction receipt reverted on-chain")
    void shouldRejectTransferWhenReverted() throws IOException {
        CreditTransferRequest request = new CreditTransferRequest();
        request.setRecipientWallet(recipientWallet);
        request.setAmount(5L);
        request.setTxHash(testTxHash);

        when(companyRepository.findById(1L)).thenReturn(Optional.of(senderCompany));
        when(blockchainTransactionRepository.findByTxHash(testTxHash)).thenReturn(Optional.empty());

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.isStatusOK()).thenReturn(false); // REVERTED
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.of(receipt));

        assertThrows(InvalidCreditOperationException.class, () ->
                creditAccountingService.processTransfer(1L, request));
    }

    @Test
    @DisplayName("Should record PENDING status when transfer transaction receipt is not yet mined")
    void shouldRecordPendingWhenReceiptUnmined() throws IOException {
        CreditTransferRequest request = new CreditTransferRequest();
        request.setRecipientWallet(recipientWallet);
        request.setAmount(5L);
        request.setTxHash(testTxHash);

        when(companyRepository.findById(1L)).thenReturn(Optional.of(senderCompany));
        when(blockchainTransactionRepository.findByTxHash(testTxHash)).thenReturn(Optional.empty());
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.empty()); // unmined

        when(blockchainTransactionRepository.save(any(BlockchainTransaction.class))).thenAnswer(i -> {
            BlockchainTransaction bt = i.getArgument(0);
            bt.setId(301L);
            return bt;
        });
        when(creditTransactionRepository.save(any(CreditTransaction.class))).thenAnswer(i -> {
            CreditTransaction ct = i.getArgument(0);
            ct.setId(302L);
            return ct;
        });

        CreditTransactionResponse response = creditAccountingService.processTransfer(1L, request);

        assertNotNull(response);
        assertEquals(CreditTransactionStatus.PENDING, response.getStatus());
        assertEquals(5L, response.getAmount());
        verify(creditAccountService, never()).reconcileBalance(any());
    }

    // ==========================================
    // RETIREMENT & DEFICIT RESOLUTION TESTS
    // ==========================================

    @Test
    @DisplayName("Should process retirement without settlement, update totalRetired, and reconcile balance")
    void shouldProcessRetirementWithoutSettlement() throws IOException {
        CreditRetireRequest request = new CreditRetireRequest();
        request.setAmount(15L);
        request.setTxHash(testTxHash);
        request.setSettlementId(null);

        when(companyRepository.findById(1L)).thenReturn(Optional.of(senderCompany));
        when(blockchainTransactionRepository.findByTxHash(testTxHash)).thenReturn(Optional.empty());

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.isStatusOK()).thenReturn(true);
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.of(receipt));

        CarbonCreditTokenClient.CreditsRetiredEventResponse event = new CarbonCreditTokenClient.CreditsRetiredEventResponse();
        event.account = senderWallet;
        event.amount = BigInteger.valueOf(15);
        when(cctClient.getCreditsRetiredEvents(receipt)).thenReturn(List.of(event));

        when(blockchainTransactionRepository.save(any(BlockchainTransaction.class))).thenAnswer(i -> i.getArgument(0));
        when(creditTransactionRepository.findByBlockchainTransactionId(any())).thenReturn(Optional.empty());
        when(creditTransactionRepository.save(any(CreditTransaction.class))).thenAnswer(i -> {
            CreditTransaction ct = i.getArgument(0);
            ct.setId(4001L);
            return ct;
        });
        when(creditAccountService.getOrCreateAccount(senderCompany)).thenReturn(senderAccount);

        CreditTransactionResponse response = creditAccountingService.processRetirement(1L, request);

        assertNotNull(response);
        assertEquals(CreditTransactionType.RETIREMENT, response.getTransactionType());
        assertEquals(15L, response.getAmount());
        assertEquals(CreditTransactionStatus.COMPLETED, response.getStatus());
        assertEquals(15L, senderAccount.getTotalRetired());
        verify(creditAccountService).reconcileBalance(senderCompany);
        verify(settlementRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should resolve deficit settlement: Required 15, Retire 5 -> PARTIALLY_RESOLVED")
    void shouldPartiallyResolveDeficitSettlement() throws IOException {
        MonthlySettlement deficitSettlement = new MonthlySettlement();
        deficitSettlement.setId(200L);
        deficitSettlement.setCompany(senderCompany);
        deficitSettlement.setCreditsRequired(15L);
        deficitSettlement.setCreditsRetired(0L);
        deficitSettlement.setStatus(SettlementStatus.CREDIT_REQUIRED);

        CreditRetireRequest request = new CreditRetireRequest();
        request.setAmount(5L);
        request.setTxHash(testTxHash);
        request.setSettlementId(200L);

        when(companyRepository.findById(1L)).thenReturn(Optional.of(senderCompany));
        when(blockchainTransactionRepository.findByTxHash(testTxHash)).thenReturn(Optional.empty());

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.isStatusOK()).thenReturn(true);
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.of(receipt));

        CarbonCreditTokenClient.CreditsRetiredEventResponse event = new CarbonCreditTokenClient.CreditsRetiredEventResponse();
        event.account = senderWallet;
        event.amount = BigInteger.valueOf(5);
        when(cctClient.getCreditsRetiredEvents(receipt)).thenReturn(List.of(event));

        when(settlementRepository.findById(200L)).thenReturn(Optional.of(deficitSettlement));
        when(settlementRepository.save(any(MonthlySettlement.class))).thenAnswer(i -> i.getArgument(0));
        when(blockchainTransactionRepository.save(any(BlockchainTransaction.class))).thenAnswer(i -> i.getArgument(0));
        when(creditTransactionRepository.findByBlockchainTransactionId(any())).thenReturn(Optional.empty());
        when(creditTransactionRepository.save(any(CreditTransaction.class))).thenAnswer(i -> i.getArgument(0));
        when(creditAccountService.getOrCreateAccount(senderCompany)).thenReturn(senderAccount);

        CreditTransactionResponse response = creditAccountingService.processRetirement(1L, request);

        assertNotNull(response);
        assertEquals(5L, deficitSettlement.getCreditsRetired());
        assertEquals(SettlementStatus.PARTIALLY_RESOLVED, deficitSettlement.getStatus());
        assertEquals(5L, senderAccount.getTotalRetired());
    }

    @Test
    @DisplayName("Should fully resolve deficit settlement: Required 15, Retired 5, Retire 10 -> RESOLVED")
    void shouldFullyResolveDeficitSettlement() throws IOException {
        MonthlySettlement deficitSettlement = new MonthlySettlement();
        deficitSettlement.setId(200L);
        deficitSettlement.setCompany(senderCompany);
        deficitSettlement.setCreditsRequired(15L);
        deficitSettlement.setCreditsRetired(5L);
        deficitSettlement.setStatus(SettlementStatus.PARTIALLY_RESOLVED);

        CreditRetireRequest request = new CreditRetireRequest();
        request.setAmount(10L);
        request.setTxHash(testTxHash);
        request.setSettlementId(200L);

        when(companyRepository.findById(1L)).thenReturn(Optional.of(senderCompany));
        when(blockchainTransactionRepository.findByTxHash(testTxHash)).thenReturn(Optional.empty());

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.isStatusOK()).thenReturn(true);
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.of(receipt));

        CarbonCreditTokenClient.CreditsRetiredEventResponse event = new CarbonCreditTokenClient.CreditsRetiredEventResponse();
        event.account = senderWallet;
        event.amount = BigInteger.valueOf(10);
        when(cctClient.getCreditsRetiredEvents(receipt)).thenReturn(List.of(event));

        when(settlementRepository.findById(200L)).thenReturn(Optional.of(deficitSettlement));
        when(settlementRepository.save(any(MonthlySettlement.class))).thenAnswer(i -> i.getArgument(0));
        when(blockchainTransactionRepository.save(any(BlockchainTransaction.class))).thenAnswer(i -> i.getArgument(0));
        when(creditTransactionRepository.findByBlockchainTransactionId(any())).thenReturn(Optional.empty());
        when(creditTransactionRepository.save(any(CreditTransaction.class))).thenAnswer(i -> i.getArgument(0));
        when(creditAccountService.getOrCreateAccount(senderCompany)).thenReturn(senderAccount);

        CreditTransactionResponse response = creditAccountingService.processRetirement(1L, request);

        assertNotNull(response);
        assertEquals(15L, deficitSettlement.getCreditsRetired());
        assertEquals(SettlementStatus.RESOLVED, deficitSettlement.getStatus());
        assertEquals(10L, senderAccount.getTotalRetired());
    }

    @Test
    @DisplayName("Should reject retirement if settlement belongs to a different company")
    void shouldRejectRetirementForOtherCompanySettlement() throws IOException {
        MonthlySettlement otherCompanySettlement = new MonthlySettlement();
        otherCompanySettlement.setId(300L);
        otherCompanySettlement.setCompany(recipientCompany); // Company 2, but caller is Company 1

        CreditRetireRequest request = new CreditRetireRequest();
        request.setAmount(5L);
        request.setTxHash(testTxHash);
        request.setSettlementId(300L);

        when(companyRepository.findById(1L)).thenReturn(Optional.of(senderCompany));
        when(blockchainTransactionRepository.findByTxHash(testTxHash)).thenReturn(Optional.empty());

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.isStatusOK()).thenReturn(true);
        when(connectionService.getTransactionReceipt(testTxHash)).thenReturn(Optional.of(receipt));

        CarbonCreditTokenClient.CreditsRetiredEventResponse event = new CarbonCreditTokenClient.CreditsRetiredEventResponse();
        event.account = senderWallet;
        event.amount = BigInteger.valueOf(5);
        when(cctClient.getCreditsRetiredEvents(receipt)).thenReturn(List.of(event));
        when(settlementRepository.findById(300L)).thenReturn(Optional.of(otherCompanySettlement));

        assertThrows(InvalidCreditOperationException.class, () ->
                creditAccountingService.processRetirement(1L, request));
    }
}
