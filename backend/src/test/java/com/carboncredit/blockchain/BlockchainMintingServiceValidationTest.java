package com.carboncredit.blockchain;

import com.carboncredit.config.BlockchainProperties;
import com.carboncredit.entity.BlockchainTransaction;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.MonthlySettlement;
import com.carboncredit.entity.enums.BlockchainTransactionStatus;
import com.carboncredit.entity.enums.BlockchainTransactionType;
import com.carboncredit.entity.enums.SettlementStatus;
import com.carboncredit.repository.BlockchainTransactionRepository;
import com.carboncredit.repository.MonthlySettlementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.web3j.protocol.core.methods.response.TransactionReceipt;

import java.io.IOException;
import java.math.BigInteger;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("BlockchainMintingService Validation Unit Tests")
class BlockchainMintingServiceValidationTest {

    @Mock private BlockchainProperties properties;
    @Mock private BlockchainConnectionService connectionService;
    @Mock private CarbonCreditTokenClient cctClient;
    @Mock private SettlementIdEncoder settlementIdEncoder;
    @Mock private BlockchainTransactionRepository transactionRepository;
    @Mock private MonthlySettlementRepository settlementRepository;

    private BlockchainMintingService mintingService;
    private Company company;
    private MonthlySettlement settlement;

    @BeforeEach
    void setUp() {
        mintingService = new BlockchainMintingService(
                properties,
                connectionService,
                cctClient,
                settlementIdEncoder,
                transactionRepository,
                settlementRepository
        );

        company = new Company();
        company.setId(1L);
        company.setName("GreenTech");
        company.setWalletAddress("0x70997970C51812dc3A010C7d01b50e0d17dc79C8");

        settlement = new MonthlySettlement();
        settlement.setId(10L);
        settlement.setCompany(company);
        settlement.setStatus(SettlementStatus.SURPLUS);
        settlement.setCreditsIssued(25L);

        lenient().when(settlementRepository.findById(10L)).thenReturn(Optional.of(settlement));
    }

    @Test
    @DisplayName("Should skip minting if blockchain is not configured")
    void shouldSkipIfBlockchainUnconfigured() throws IOException {
        when(properties.isConfigured()).thenReturn(false);

        Optional<BlockchainTransaction> result = mintingService.mintCreditsForSettlement(10L);

        assertTrue(result.isEmpty());
        assertEquals(SettlementStatus.SURPLUS, settlement.getStatus());
        verify(cctClient, never()).sendMintTransaction(any(), any(), any());
    }

    @Test
    @DisplayName("Should skip minting if creditsIssued is zero or negative")
    void shouldSkipIfCreditsZero() throws IOException {
        when(properties.isConfigured()).thenReturn(true);
        settlement.setCreditsIssued(0L);

        Optional<BlockchainTransaction> result = mintingService.mintCreditsForSettlement(10L);

        assertTrue(result.isEmpty());
        verify(cctClient, never()).sendMintTransaction(any(), any(), any());
    }

    @Test
    @DisplayName("Should preserve SURPLUS state and wait if company has no wallet address")
    void shouldWaitIfCompanyHasNoWallet() throws IOException {
        when(properties.isConfigured()).thenReturn(true);
        company.setWalletAddress(null);

        Optional<BlockchainTransaction> result = mintingService.mintCreditsForSettlement(10L);

        assertTrue(result.isEmpty());
        assertEquals(SettlementStatus.SURPLUS, settlement.getStatus(), "Surplus must not be discarded when wallet is missing");
        verify(cctClient, never()).sendMintTransaction(any(), any(), any());
    }

    @Test
    @DisplayName("Should prevent duplicate mint if settlement already has a CONFIRMED transaction")
    void shouldPreventDuplicateIfAlreadyConfirmed() throws IOException {
        when(properties.isConfigured()).thenReturn(true);

        BlockchainTransaction existing = new BlockchainTransaction();
        existing.setTxHash("0xabc123");
        existing.setStatus(BlockchainTransactionStatus.CONFIRMED);

        when(transactionRepository.findBySettlementIdAndTransactionType(10L, BlockchainTransactionType.MINT))
                .thenReturn(Optional.of(existing));

        Optional<BlockchainTransaction> result = mintingService.mintCreditsForSettlement(10L);

        assertTrue(result.isPresent());
        assertEquals(existing, result.get());
        assertEquals(SettlementStatus.ISSUED, settlement.getStatus());
        verify(cctClient, never()).sendMintTransaction(any(), any(), any());
    }

    @Test
    @DisplayName("Should detect on-chain duplicate via processedSettlements and prevent resubmission")
    void shouldPreventDuplicateIfProcessedOnChain() throws IOException {
        when(properties.isConfigured()).thenReturn(true);
        byte[] dummyHash = new byte[32];
        when(settlementIdEncoder.encode(10L)).thenReturn(dummyHash);
        when(cctClient.isSettlementProcessed(dummyHash)).thenReturn(true);

        Optional<BlockchainTransaction> result = mintingService.mintCreditsForSettlement(10L);

        assertEquals(SettlementStatus.ISSUED, settlement.getStatus());
        verify(cctClient, never()).sendMintTransaction(any(), any(), any());
    }

    @Test
    @DisplayName("Valid surplus settlement with wallet should submit transaction and resolve on receipt")
    void shouldSuccessfullyMintWhenValid() throws IOException {
        when(properties.isConfigured()).thenReturn(true);
        when(properties.getPollTimeoutSeconds()).thenReturn(5);
        byte[] encodedHash = new byte[32];
        when(settlementIdEncoder.encode(10L)).thenReturn(encodedHash);
        when(cctClient.isSettlementProcessed(encodedHash)).thenReturn(false);
        when(cctClient.sendMintTransaction(eq(encodedHash), eq(company.getWalletAddress()), eq(BigInteger.valueOf(25L))))
                .thenReturn("0xminttxhash123");

        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.isStatusOK()).thenReturn(true);
        when(receipt.getBlockNumber()).thenReturn(BigInteger.valueOf(101L));
        when(connectionService.getTransactionReceipt("0xminttxhash123")).thenReturn(Optional.of(receipt));

        when(transactionRepository.saveAndFlush(any(BlockchainTransaction.class))).thenAnswer(i -> i.getArgument(0));

        Optional<BlockchainTransaction> result = mintingService.mintCreditsForSettlement(10L);

        assertTrue(result.isPresent());
        BlockchainTransaction tx = result.get();
        assertEquals("0xminttxhash123", tx.getTxHash());
        assertEquals(BlockchainTransactionStatus.CONFIRMED, tx.getStatus());
        assertEquals(1, tx.getConfirmations());
        assertEquals(101L, tx.getBlockNumber());
        assertEquals(SettlementStatus.ISSUED, settlement.getStatus());
    }
}
