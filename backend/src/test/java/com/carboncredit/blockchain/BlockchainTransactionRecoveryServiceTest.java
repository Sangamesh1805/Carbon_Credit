package com.carboncredit.blockchain;

import com.carboncredit.config.BlockchainProperties;
import com.carboncredit.entity.BlockchainTransaction;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.MonthlySettlement;
import com.carboncredit.entity.enums.BlockchainTransactionStatus;
import com.carboncredit.entity.enums.SettlementStatus;
import com.carboncredit.repository.BlockchainTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.web3j.protocol.core.methods.response.TransactionReceipt;

import java.io.IOException;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("BlockchainTransactionRecoveryService Unit Tests")
class BlockchainTransactionRecoveryServiceTest {

    @Mock private BlockchainProperties properties;
    @Mock private BlockchainConnectionService connectionService;
    @Mock private BlockchainMintingService mintingService;
    @Mock private BlockchainTransactionRepository transactionRepository;

    private BlockchainTransactionRecoveryService recoveryService;

    @BeforeEach
    void setUp() {
        recoveryService = new BlockchainTransactionRecoveryService(
                properties,
                connectionService,
                mintingService,
                transactionRepository
        );
    }

    @Test
    @DisplayName("Should skip recovery when blockchain is not configured")
    void shouldSkipWhenUnconfigured() {
        when(properties.isConfigured()).thenReturn(false);

        int resolved = recoveryService.recoverPendingTransactions();

        assertEquals(0, resolved);
        verify(transactionRepository, never()).findByStatus(any());
    }

    @Test
    @DisplayName("Should handle empty list of pending transactions")
    void shouldHandleEmptyPendingList() {
        when(properties.isConfigured()).thenReturn(true);
        when(transactionRepository.findByStatus(BlockchainTransactionStatus.PENDING))
                .thenReturn(Collections.emptyList());

        int resolved = recoveryService.recoverPendingTransactions();

        assertEquals(0, resolved);
    }

    @Test
    @DisplayName("Should audit pending transactions and resolve confirmed ones via mintingService")
    void shouldAuditAndResolvePendingTransactions() throws IOException {
        when(properties.isConfigured()).thenReturn(true);

        BlockchainTransaction tx1 = new BlockchainTransaction();
        tx1.setTxHash("0xtx1");
        tx1.setStatus(BlockchainTransactionStatus.PENDING);

        BlockchainTransaction tx2 = new BlockchainTransaction();
        tx2.setTxHash("0xtx2");
        tx2.setStatus(BlockchainTransactionStatus.PENDING);

        when(transactionRepository.findByStatus(BlockchainTransactionStatus.PENDING))
                .thenReturn(Arrays.asList(tx1, tx2));

        TransactionReceipt receipt1 = mock(TransactionReceipt.class);
        when(connectionService.getTransactionReceipt("0xtx1")).thenReturn(Optional.of(receipt1));
        when(connectionService.getTransactionReceipt("0xtx2")).thenReturn(Optional.empty()); // Still unmined

        int resolved = recoveryService.recoverPendingTransactions();

        assertEquals(1, resolved);
        verify(mintingService).applyReceiptResult(eq(tx1), any(), eq(receipt1));
        verify(mintingService, never()).applyReceiptResult(eq(tx2), any(), any());
    }

    @Test
    @DisplayName("Should tolerate RPC exception on individual tx without aborting recovery loop")
    void shouldTolerateRpcExceptionsInRecoveryLoop() throws IOException {
        when(properties.isConfigured()).thenReturn(true);

        BlockchainTransaction txError = new BlockchainTransaction();
        txError.setTxHash("0xerror");

        BlockchainTransaction txOk = new BlockchainTransaction();
        txOk.setTxHash("0xok");

        when(transactionRepository.findByStatus(BlockchainTransactionStatus.PENDING))
                .thenReturn(Arrays.asList(txError, txOk));

        when(connectionService.getTransactionReceipt("0xerror")).thenThrow(new IOException("RPC timeout"));
        TransactionReceipt receiptOk = mock(TransactionReceipt.class);
        when(connectionService.getTransactionReceipt("0xok")).thenReturn(Optional.of(receiptOk));

        int resolved = recoveryService.recoverPendingTransactions();

        assertEquals(1, resolved);
        verify(mintingService).applyReceiptResult(eq(txOk), any(), eq(receiptOk));
    }
}
