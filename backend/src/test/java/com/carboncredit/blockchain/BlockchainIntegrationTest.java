package com.carboncredit.blockchain;

import com.carboncredit.config.BlockchainProperties;
import com.carboncredit.entity.BlockchainTransaction;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.MonthlySettlement;
import com.carboncredit.entity.enums.BlockchainTransactionStatus;
import com.carboncredit.entity.enums.SettlementStatus;
import com.carboncredit.repository.BlockchainTransactionRepository;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.MonthlySettlementRepository;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.http.HttpService;

import java.io.IOException;
import java.math.BigInteger;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Live integration test connecting Spring Boot -> Web3j -> Hardhat Local -> CarbonCreditToken.
 *
 * Verifies:
 * 1. Configured issuer connects and chain ID is 31337
 * 2. Platform issuer possesses MINTER_ROLE on deployed CCT contract
 * 3. Backend submits CCT mint transaction
 * 4. Transaction hash is captured and initially persisted
 * 5. Receipt is polled and detected (1-confirmation rule)
 * 6. BlockchainTransaction becomes CONFIRMED
 * 7. Company wallet receives the exact whole-number CCT amount (verified via balanceOf)
 * 8. Attempting to mint the same settlement again is rejected (duplicate prevention)
 *
 * Automatically skips if Hardhat Local node is not running on 127.0.0.1:8545.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Live Hardhat Local Blockchain Integration Tests")
class BlockchainIntegrationTest {

    private static final Logger logger = LoggerFactory.getLogger(BlockchainIntegrationTest.class);

    private static final String HARDHAT_RPC = "http://127.0.0.1:8545";
    private static final long HARDHAT_CHAIN_ID = 31337L;
    // Hardhat Account #0 (Platform Issuer)
    private static final String HARDHAT_ISSUER_PRIVATE_KEY =
            "0xac0974bec39a17e36ba4a6b4d238ff944bacb478cbed5efcae784d7bf4f2ff80";
    // Hardhat Account #1 (Company Wallet)
    private static final String HARDHAT_COMPANY_WALLET =
            "0x70997970C51812dc3A010C7d01b50e0d17dc79C8";

    @Autowired private CompanyRepository companyRepository;
    @Autowired private MonthlySettlementRepository settlementRepository;
    @Autowired private BlockchainTransactionRepository transactionRepository;

    private BlockchainProperties liveProperties;
    private BlockchainConnectionService connectionService;
    private PlatformIssuerWalletService issuerWalletService;
    private CarbonCreditTokenClient cctClient;
    private SettlementIdEncoder settlementIdEncoder;
    private BlockchainMintingService mintingService;

    @BeforeEach
    void checkHardhatAndSetup() {
        // Probe Hardhat local RPC
        boolean hardhatAvailable = isHardhatAvailable();
        Assumptions.assumeTrue(hardhatAvailable,
                "Hardhat Local node is not reachable at " + HARDHAT_RPC + ". Skipping live blockchain test.");

        liveProperties = new BlockchainProperties();
        liveProperties.setRpcUrl(HARDHAT_RPC);
        liveProperties.setChainId(HARDHAT_CHAIN_ID);
        liveProperties.setPlatformPrivateKey(HARDHAT_ISSUER_PRIVATE_KEY);
        liveProperties.setPollTimeoutSeconds(15);

        connectionService = new BlockchainConnectionService(liveProperties);
        issuerWalletService = new PlatformIssuerWalletService(liveProperties);
        settlementIdEncoder = new SettlementIdEncoder();
    }

    private boolean isHardhatAvailable() {
        try {
            Web3j probe = Web3j.build(new HttpService(HARDHAT_RPC));
            var net = probe.netVersion().send();
            return net != null && !net.hasError();
        } catch (Exception e) {
            return false;
        }
    }

    @Test
    @DisplayName("End-to-End: Hardhat connect -> MINTER_ROLE check -> CCT mint -> CONFIRMED -> balanceOf -> Duplicate protection")
    void testEndToEndMintAndDuplicateProtection() throws IOException {
        long actualChainId = connectionService.getChainId();
        assertEquals(HARDHAT_CHAIN_ID, actualChainId, "Chain ID must match Hardhat Local (31337)");

        // Read deployed contract address from system/env or deploy.js standard deployment address
        String cctAddress = System.getenv("CCT_CONTRACT_ADDRESS");
        if (cctAddress == null || cctAddress.isBlank() || "0x0000000000000000000000000000000000000000".equals(cctAddress)) {
            // Standard first deployed contract address on Hardhat local: 0x5FbDB2315678afecb367f032d93F642f64180aa3
            cctAddress = "0x5FbDB2315678afecb367f032d93F642f64180aa3";
        }
        liveProperties.setCctContractAddress(cctAddress);

        cctClient = new CarbonCreditTokenClient(connectionService, issuerWalletService, liveProperties);

        // Verify CCT contract code is deployed at address
        var code = connectionService.getWeb3j().ethGetCode(cctAddress, org.web3j.protocol.core.DefaultBlockParameterName.LATEST).send();
        Assumptions.assumeTrue(code.getCode() != null && code.getCode().length() > 2,
                "CCT contract is not deployed at " + cctAddress + ". Run 'npm run deploy:local' in blockchain dir.");

        // 1. Verify Issuer public address
        assertEquals("0xf39fd6e51aad88f6f4ce6ab8827279cfffb92266",
                issuerWalletService.getIssuerAddress().toLowerCase());

        // 2. Verify MINTER_ROLE
        boolean hasMinterRole = cctClient.issuerHasMinterRole();
        assertTrue(hasMinterRole, "Platform issuer must hold MINTER_ROLE on CCT contract");

        // 3. Verify decimals = 0
        assertEquals(0, cctClient.decimals());

        // Record initial balance of company wallet
        BigInteger initialBalance = cctClient.balanceOf(HARDHAT_COMPANY_WALLET);
        logger.info("Company wallet initial balance: {} CCT", initialBalance);

        // Create test company and surplus settlement in DB
        Company company = new Company();
        company.setName("Live Test Green Corp");
        company.setRegistrationNumber("LIVE-TEST-" + System.currentTimeMillis());
        company.setStatus(com.carboncredit.entity.enums.CompanyStatus.ACTIVE);
        company.setWalletAddress(HARDHAT_COMPANY_WALLET);
        company = companyRepository.saveAndFlush(company);

        MonthlySettlement settlement = new MonthlySettlement();
        settlement.setCompany(company);
        settlement.setYear(2026);
        settlement.setMonth(11);
        settlement.setStatus(SettlementStatus.SURPLUS);
        long creditsToMint = 15L;
        settlement.setCreditsIssued(creditsToMint);
        settlement = settlementRepository.saveAndFlush(settlement);

        // Find an unminted settlement ID if previous test executions already minted earlier IDs
        while (cctClient.isSettlementProcessed(settlementIdEncoder.encode(settlement.getId()))) {
            MonthlySettlement nextSettlement = new MonthlySettlement();
            nextSettlement.setCompany(company);
            nextSettlement.setYear(2026 + (int)(settlement.getId() / 12));
            nextSettlement.setMonth((int) (settlement.getId() % 12 + 1));
            nextSettlement.setStatus(SettlementStatus.SURPLUS);
            nextSettlement.setCreditsIssued(creditsToMint);
            settlement = settlementRepository.saveAndFlush(nextSettlement);
        }

        mintingService = new BlockchainMintingService(
                liveProperties,
                connectionService,
                cctClient,
                settlementIdEncoder,
                transactionRepository,
                settlementRepository
        );

        // 4. Execute CCT mint
        Optional<BlockchainTransaction> txOpt = mintingService.mintCreditsForSettlement(settlement.getId());

        assertTrue(txOpt.isPresent(), "Mint transaction must be created");
        BlockchainTransaction tx = txOpt.get();

        // 5. Verify transaction hash and CONFIRMED status
        assertNotNull(tx.getTxHash());
        assertTrue(tx.getTxHash().startsWith("0x"));
        assertEquals(BlockchainTransactionStatus.CONFIRMED, tx.getStatus());
        assertEquals(1, tx.getConfirmations(), "Must have 1 confirmation");
        assertNotNull(tx.getBlockNumber());
        assertNotNull(tx.getConfirmedAt());

        // 6. Verify settlement status became ISSUED
        MonthlySettlement updatedSettlement = settlementRepository.findById(settlement.getId()).orElseThrow();
        assertEquals(SettlementStatus.ISSUED, updatedSettlement.getStatus());

        // 7. Verify on-chain balance increased by exactly whole credits
        BigInteger finalBalance = cctClient.balanceOf(HARDHAT_COMPANY_WALLET);
        assertEquals(initialBalance.add(BigInteger.valueOf(creditsToMint)), finalBalance,
                "Company wallet balance must increase by exactly " + creditsToMint + " CCT");

        // 8. Verify duplicate mint prevention in Service (returns existing transaction)
        Optional<BlockchainTransaction> dupTxOpt = mintingService.mintCreditsForSettlement(settlement.getId());
        assertTrue(dupTxOpt.isPresent());
        assertEquals(tx.getTxHash(), dupTxOpt.get().getTxHash(), "Must return existing transaction without creating duplicate");

        // Verify balance did not change on duplicate service call
        BigInteger postDupBalance = cctClient.balanceOf(HARDHAT_COMPANY_WALLET);
        assertEquals(finalBalance, postDupBalance, "Duplicate mint must not increase balance");

        // 9. Verify on-chain duplicate rejection directly in smart contract
        byte[] alreadyMintedSettlementId = settlementIdEncoder.encode(settlement.getId());
        assertThrows(IOException.class, () ->
                cctClient.sendMintTransaction(alreadyMintedSettlementId, HARDHAT_COMPANY_WALLET, BigInteger.valueOf(creditsToMint)),
                "On-chain smart contract must revert when attempting to mint with an already processed settlement ID");
    }
}
