package com.carboncredit.service;

import com.carboncredit.blockchain.CarbonCreditTokenClient;
import com.carboncredit.config.BlockchainProperties;
import com.carboncredit.dto.CompanyCreditsResponse;
import com.carboncredit.entity.CarbonCreditAccount;
import com.carboncredit.entity.Company;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.CarbonCreditAccountRepository;
import com.carboncredit.repository.CompanyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;

/**
 * Service managing company CarbonCreditAccount state and on-chain balance synchronization.
 *
 * Core architectural invariants:
 * - Exactly one CarbonCreditAccount per company.
 * - On-chain balance (CCT balanceOf) is authoritative.
 * - CarbonCreditAccount.balance is a cached read model.
 * - If RPC / blockchain connection fails, retain last known cached balance without overwriting with zero.
 * - If company has no verified wallet, display balance is 0.
 */
@Service
public class CreditAccountService {

    private static final Logger logger = LoggerFactory.getLogger(CreditAccountService.class);

    private final CarbonCreditAccountRepository accountRepository;
    private final CompanyRepository companyRepository;
    private final CarbonCreditTokenClient cctClient;
    private final BlockchainProperties blockchainProperties;

    public CreditAccountService(CarbonCreditAccountRepository accountRepository,
                                CompanyRepository companyRepository,
                                CarbonCreditTokenClient cctClient,
                                BlockchainProperties blockchainProperties) {
        this.accountRepository = accountRepository;
        this.companyRepository = companyRepository;
        this.cctClient = cctClient;
        this.blockchainProperties = blockchainProperties;
    }

    /**
     * Safely retrieves or creates the single CarbonCreditAccount for a company.
     */
    @Transactional
    public CarbonCreditAccount getOrCreateAccount(Company company) {
        return accountRepository.findByCompanyId(company.getId())
                .orElseGet(() -> {
                    logger.info("Initializing CarbonCreditAccount for company ID: {}", company.getId());
                    CarbonCreditAccount account = new CarbonCreditAccount();
                    account.setCompany(company);
                    account.setBalance(0L);
                    account.setEscrowedBalance(0L);
                    account.setTotalEarned(0L);
                    account.setTotalPurchased(0L);
                    account.setTotalSold(0L);
                    account.setTotalTransferred(0L);
                    account.setTotalRetired(0L);
                    return accountRepository.save(account);
                });
    }

    /**
     * Reconciles the cached CarbonCreditAccount.balance with the authoritative on-chain token balance.
     * Fault-tolerant: If blockchain connectivity fails, retains the last known cached balance.
     */
    @Transactional
    public CarbonCreditAccount reconcileBalance(Company company) {
        CarbonCreditAccount account = getOrCreateAccount(company);

        String walletAddress = company.getWalletAddress();
        if (walletAddress == null || walletAddress.isBlank()) {
            account.setBalance(0L);
            return accountRepository.save(account);
        }

        if (!blockchainProperties.isConfigured()) {
            logger.debug("Blockchain integration is not configured. Keeping cached balance for company ID: {}", company.getId());
            return account;
        }

        try {
            BigInteger onChainBalance = cctClient.balanceOf(walletAddress);
            long balance = onChainBalance != null ? onChainBalance.longValue() : 0L;
            account.setBalance(balance);
            return accountRepository.save(account);
        } catch (Exception e) {
            logger.warn("Failed to synchronize on-chain CCT balance for wallet {}: {}. Retaining cached balance of {}.",
                    walletAddress, e.getMessage(), account.getBalance());
            return account;
        }
    }

    /**
     * Retrieves safe company credit account statistics, reconciling balance if possible.
     */
    @Transactional
    public CompanyCreditsResponse getCompanyCredits(Long companyId) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        CarbonCreditAccount account = reconcileBalance(company);
        boolean walletVerified = company.getWalletAddress() != null && !company.getWalletAddress().isBlank();

        return new CompanyCreditsResponse(
                account.getBalance(),
                account.getEscrowedBalance(),
                account.getTotalEarned(),
                account.getTotalPurchased(),
                account.getTotalSold(),
                account.getTotalTransferred(),
                account.getTotalRetired(),
                company.getWalletAddress(),
                walletVerified
        );
    }
}
