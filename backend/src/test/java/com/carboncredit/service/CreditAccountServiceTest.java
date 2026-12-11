package com.carboncredit.service;

import com.carboncredit.blockchain.CarbonCreditTokenClient;
import com.carboncredit.config.BlockchainProperties;
import com.carboncredit.dto.CompanyCreditsResponse;
import com.carboncredit.entity.CarbonCreditAccount;
import com.carboncredit.entity.Company;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.CarbonCreditAccountRepository;
import com.carboncredit.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.math.BigInteger;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreditAccountService Unit Tests")
class CreditAccountServiceTest {

    @Mock private CarbonCreditAccountRepository accountRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private CarbonCreditTokenClient cctClient;
    @Mock private BlockchainProperties blockchainProperties;

    private CreditAccountService creditAccountService;

    private Company company;
    private CarbonCreditAccount account;

    @BeforeEach
    void setUp() {
        creditAccountService = new CreditAccountService(accountRepository, companyRepository, cctClient, blockchainProperties);

        company = new Company();
        company.setId(1L);
        company.setName("Acme Eco Corp");
        company.setWalletAddress("0x70997970C51812dc3A010C7d01b50e0d17dc79C8");

        account = new CarbonCreditAccount();
        account.setId(10L);
        account.setCompany(company);
        account.setBalance(100L);
        account.setEscrowedBalance(0L);
        account.setTotalEarned(120L);
        account.setTotalPurchased(0L);
        account.setTotalSold(0L);
        account.setTotalTransferred(10L);
        account.setTotalRetired(10L);
    }

    @Test
    @DisplayName("Should return existing account when found")
    void shouldReturnExistingAccount() {
        when(accountRepository.findByCompanyId(1L)).thenReturn(Optional.of(account));

        CarbonCreditAccount result = creditAccountService.getOrCreateAccount(company);

        assertNotNull(result);
        assertEquals(10L, result.getId());
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should create and initialize new account if none exists")
    void shouldCreateNewAccountIfNotExists() {
        when(accountRepository.findByCompanyId(1L)).thenReturn(Optional.empty());
        when(accountRepository.save(any(CarbonCreditAccount.class))).thenAnswer(invocation -> {
            CarbonCreditAccount toSave = invocation.getArgument(0);
            toSave.setId(99L);
            return toSave;
        });

        CarbonCreditAccount result = creditAccountService.getOrCreateAccount(company);

        assertNotNull(result);
        assertEquals(company, result.getCompany());
        assertEquals(0L, result.getBalance());
        assertEquals(0L, result.getTotalEarned());
        verify(accountRepository).save(any(CarbonCreditAccount.class));
    }

    @Test
    @DisplayName("Should reconcile balance with on-chain balanceOf when verified wallet exists")
    void shouldReconcileBalanceWhenWalletVerified() throws IOException {
        when(blockchainProperties.isConfigured()).thenReturn(true);
        when(accountRepository.findByCompanyId(1L)).thenReturn(Optional.of(account));
        when(cctClient.balanceOf(company.getWalletAddress())).thenReturn(BigInteger.valueOf(150));
        when(accountRepository.save(any(CarbonCreditAccount.class))).thenReturn(account);

        CarbonCreditAccount reconciled = creditAccountService.reconcileBalance(company);

        assertNotNull(reconciled);
        assertEquals(150L, reconciled.getBalance());
        verify(cctClient).balanceOf(company.getWalletAddress());
        verify(accountRepository).save(account);
    }

    @Test
    @DisplayName("Should set balance to 0 and not call blockchain when company has no verified wallet")
    void shouldHandleNoWalletGracefully() throws IOException {
        company.setWalletAddress(null);
        when(accountRepository.findByCompanyId(1L)).thenReturn(Optional.of(account));
        when(accountRepository.save(any(CarbonCreditAccount.class))).thenReturn(account);

        CarbonCreditAccount reconciled = creditAccountService.reconcileBalance(company);

        assertNotNull(reconciled);
        assertEquals(0L, reconciled.getBalance());
        verify(cctClient, never()).balanceOf(any());
    }

    @Test
    @DisplayName("Should preserve cached balance and not zero it out when RPC call fails")
    void shouldNotZeroBalanceOnRpcFailure() throws IOException {
        account.setBalance(85L);
        when(blockchainProperties.isConfigured()).thenReturn(true);
        when(accountRepository.findByCompanyId(1L)).thenReturn(Optional.of(account));
        when(cctClient.balanceOf(company.getWalletAddress())).thenThrow(new IOException("RPC Node timeout"));

        CarbonCreditAccount result = creditAccountService.reconcileBalance(company);

        // Retains last known cached balance 85
        assertNotNull(result);
        assertEquals(85L, result.getBalance());
        assertNotEquals(0L, result.getBalance());
    }

    @Test
    @DisplayName("Should return CompanyCreditsResponse DTO for authenticated company")
    void shouldGetCompanyCredits() throws IOException {
        when(blockchainProperties.isConfigured()).thenReturn(true);
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));
        when(accountRepository.findByCompanyId(1L)).thenReturn(Optional.of(account));
        when(cctClient.balanceOf(company.getWalletAddress())).thenReturn(BigInteger.valueOf(100));
        when(accountRepository.save(any(CarbonCreditAccount.class))).thenReturn(account);

        CompanyCreditsResponse response = creditAccountService.getCompanyCredits(1L);

        assertNotNull(response);
        assertEquals(100L, response.getBalance());
        assertEquals(0L, response.getEscrowedBalance());
        assertEquals(120L, response.getTotalEarned());
        assertEquals(10L, response.getTotalTransferred());
        assertEquals(10L, response.getTotalRetired());
        assertEquals(company.getWalletAddress(), response.getWalletAddress());
        assertTrue(response.isWalletVerified());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when company does not exist")
    void shouldThrowWhenCompanyNotFound() {
        when(companyRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> creditAccountService.getCompanyCredits(999L));
    }
}
