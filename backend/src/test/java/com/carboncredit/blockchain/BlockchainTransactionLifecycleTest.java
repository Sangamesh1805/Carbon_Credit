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
@DisplayName("BlockchainTransaction Lifecycle Unit Tests")
class BlockchainTransactionLifecycleTest {

    @Mock private BlockchainProperties properties;
    @Mock private BlockchainConnectionService connectionService;
    @Mock private CarbonCreditTokenClient cctClient;
    @Mock private SettlementIdEncoder settlementIdEncoder;
    @Mock private BlockchainTransactionRepository transactionRepository;
    @Mock private MonthlySettlementRepository settlementRepository;

    private BlockchainMintingService mintingService;
    private MonthlySettlement settlement;
    private BlockchainTransaction tx;
    private Company company;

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
        company.setId(10L);
        company.setName("EcoCorp");
        company.setWalletAddress("0x70997970C51812dc3A010C7d01b50e0d17dc79C8");

        settlement = new MonthlySettlement();
        settlement.setId(100L);
        settlement.setCompany(company);
        settlement.setStatus(SettlementStatus.ISSUANCE_PENDING);
        settlement.setCreditsIssued(50L);

        tx = new BlockchainTransaction();
        tx.setId(1L);
        tx.setTxHash("0x1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef");
        tx.setStatus(BlockchainTransactionStatus.PENDING);
        tx.setTransactionType(BlockchainTransactionType.MINT);
        tx.setCompany(company);
        tx.setSettlement(settlement);
        tx.setSubmittedAt(Instant.now());
        tx.setConfirmations(0);

        lenient().when(transactionRepository.saveAndFlush(any(BlockchainTransaction.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(settlementRepository.saveAndFlush(any(MonthlySettlement.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    @DisplayName("Successful receipt -> BlockchainTransaction CONFIRMED and MonthlySettlement ISSUED (1 confirmation rule)")
    void successfulReceiptMarksConfirmedAndIssued() {
        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.isStatusOK()).thenReturn(true);
        when(receipt.getBlockNumber()).thenReturn(BigInteger.valueOf(42L));

        BlockchainTransaction result = mintingService.applyReceiptResult(tx, settlement, receipt);

        assertEquals(BlockchainTransactionStatus.CONFIRMED, result.getStatus());
        assertEquals(1, result.getConfirmations(), "Must satisfy 1-confirmation prototype requirement");
        assertEquals(42L, result.getBlockNumber());
        assertNotNull(result.getConfirmedAt());
        assertNull(result.getFailureReason());

        assertEquals(SettlementStatus.ISSUED, settlement.getStatus());
        verify(transactionRepository).saveAndFlush(tx);
        verify(settlementRepository).saveAndFlush(settlement);
    }

    @Test
    @DisplayName("Reverted receipt -> BlockchainTransaction FAILED and MonthlySettlement ISSUANCE_FAILED")
    void revertedReceiptMarksFailedAndIssuanceFailed() {
        TransactionReceipt receipt = mock(TransactionReceipt.class);
        when(receipt.isStatusOK()).thenReturn(false);

        BlockchainTransaction result = mintingService.applyReceiptResult(tx, settlement, receipt);

        assertEquals(BlockchainTransactionStatus.FAILED, result.getStatus());
        assertNotNull(result.getFailureReason());
        assertTrue(result.getFailureReason().contains("reverted"));

        assertEquals(SettlementStatus.ISSUANCE_FAILED, settlement.getStatus());
        verify(transactionRepository).saveAndFlush(tx);
        verify(settlementRepository).saveAndFlush(settlement);
    }

    @Test
    @DisplayName("Transient RPC error / timeout -> Transaction and Settlement remain PENDING (No blind retries)")
    void timeoutLeavesTransactionPendingWithoutRetrying() throws IOException {
        when(properties.getPollTimeoutSeconds()).thenReturn(1);
        when(connectionService.getTransactionReceipt(tx.getTxHash())).thenReturn(Optional.empty());

        BlockchainTransaction result = mintingService.pollAndResolveReceipt(tx, settlement);

        assertEquals(BlockchainTransactionStatus.PENDING, result.getStatus());
        assertEquals(SettlementStatus.ISSUANCE_PENDING, settlement.getStatus());
        verify(cctClient, never()).sendMintTransaction(any(), any(), any());
    }
}
