package com.carboncredit.repository;

import com.carboncredit.entity.*;
import com.carboncredit.entity.enums.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class EntityMappingTest {

    @Autowired private CompanyRepository companyRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private IoTDeviceRepository ioTDeviceRepository;
    @Autowired private EmissionReadingRepository emissionReadingRepository;
    @Autowired private EmissionLimitRepository emissionLimitRepository;
    @Autowired private MonthlySettlementRepository monthlySettlementRepository;
    @Autowired private CarbonCreditAccountRepository carbonCreditAccountRepository;
    @Autowired private MarketplaceListingRepository marketplaceListingRepository;
    @Autowired private CreditTransactionRepository creditTransactionRepository;
    @Autowired private BlockchainTransactionRepository blockchainTransactionRepository;

    @Test
    @DisplayName("Should successfully persist and retrieve all 10 domain entities")
    void testPersistAndRetrieveAllTenEntities() {
        // 1. Company
        Company company = new Company();
        company.setName("EcoTech Industries");
        company.setRegistrationNumber("REG-2026-001");
        company.setIndustryType("Manufacturing");
        company.setContactEmail("contact@ecotech.example.com");
        company.setWalletAddress("0x71C84192e3333333333333333333333333333333");
        company.setStatus(CompanyStatus.ACTIVE);
        company = companyRepository.save(company);
        assertNotNull(company.getId());
        assertNotNull(company.getCreatedAt());

        // 2. User
        User user = new User();
        user.setName("John Doe");
        user.setEmail("john@ecotech.example.com");
        user.setPasswordHash("$2a$10$hashedPasswordPlaceholder");
        user.setRole(UserRole.COMPANY);
        user.setCompany(company);
        user.setEnabled(true);
        user = userRepository.save(user);
        assertNotNull(user.getId());
        assertEquals("john@ecotech.example.com", user.getEmail());

        // 3. IoTDevice
        IoTDevice device = new IoTDevice();
        device.setDeviceId("ESP32-DEV-001");
        device.setDeviceSecretHash("$2a$10$deviceSecretHashPlaceholder");
        device.setName("Chimney Sensor 1");
        device.setCompany(company);
        device.setFlowRate(new BigDecimal("15.500000"));
        device.setStatus(IoTDeviceStatus.ACTIVE);
        device.setLastSeenAt(Instant.now());
        device = ioTDeviceRepository.save(device);
        assertNotNull(device.getId());
        assertEquals(new BigDecimal("15.500000"), device.getFlowRate());

        // 4. EmissionReading
        Instant readingTime = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        EmissionReading reading = new EmissionReading();
        reading.setDevice(device);
        reading.setCo2Ppm(new BigDecimal("412.5000"));
        reading.setFlowRate(device.getFlowRate());
        reading.setEstimatedKgCo2(new BigDecimal("6.393750"));
        reading.setTimestamp(readingTime);
        reading.setValidationStatus(ValidationStatus.VALID);
        reading = emissionReadingRepository.save(reading);
        assertNotNull(reading.getId());
        assertEquals(new BigDecimal("412.5000"), reading.getCo2Ppm());

        // 5. EmissionLimit
        EmissionLimit limit = new EmissionLimit();
        limit.setCompany(company);
        limit.setLimitTonnes(new BigDecimal("100.0000"));
        limit.setPeriodType(PeriodType.MONTHLY);
        limit.setEffectiveFrom(Instant.now().minus(30, ChronoUnit.DAYS));
        limit.setEffectiveTo(Instant.now().plus(365, ChronoUnit.DAYS));
        limit = emissionLimitRepository.save(limit);
        assertNotNull(limit.getId());
        assertEquals(new BigDecimal("100.0000"), limit.getLimitTonnes());

        // 6. MonthlySettlement
        MonthlySettlement settlement = new MonthlySettlement();
        settlement.setCompany(company);
        settlement.setYear(2026);
        settlement.setMonth(8);
        settlement.setEmissionLimit(new BigDecimal("100.0000"));
        settlement.setVerifiedEmission(new BigDecimal("85.5000"));
        settlement.setSurplus(new BigDecimal("14.5000"));
        settlement.setDeficit(BigDecimal.ZERO);
        settlement.setCreditsIssued(14L);
        settlement.setCreditsRequired(0L);
        settlement.setCreditsRetired(0L);
        settlement.setStatus(SettlementStatus.ISSUED);
        settlement.setSettledAt(Instant.now());
        settlement = monthlySettlementRepository.save(settlement);
        assertNotNull(settlement.getId());
        assertEquals(14L, settlement.getCreditsIssued());

        // 7. CarbonCreditAccount
        CarbonCreditAccount account = new CarbonCreditAccount();
        account.setCompany(company);
        account.setBalance(14L);
        account.setEscrowedBalance(0L);
        account.setTotalEarned(14L);
        account.setTotalPurchased(0L);
        account.setTotalSold(0L);
        account.setTotalTransferred(0L);
        account.setTotalRetired(0L);
        account = carbonCreditAccountRepository.save(account);
        assertNotNull(account.getId());
        assertEquals(14L, account.getBalance());

        // 8. MarketplaceListing
        MarketplaceListing listing = new MarketplaceListing();
        listing.setCompany(company);
        listing.setBlockchainListingId(101L);
        listing.setQuantity(10L);
        listing.setRemainingQuantity(10L);
        listing.setPricePerCredit(new BigDecimal("25.50000000"));
        listing.setExpiration(Instant.now().plus(7, ChronoUnit.DAYS));
        listing.setActive(true);
        listing = marketplaceListingRepository.save(listing);
        assertNotNull(listing.getId());
        assertEquals(new BigDecimal("25.50000000"), listing.getPricePerCredit());

        // 9. BlockchainTransaction
        BlockchainTransaction btx = new BlockchainTransaction();
        btx.setTxHash("0x1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef");
        btx.setTransactionType(BlockchainTransactionType.MINT);
        btx.setStatus(BlockchainTransactionStatus.CONFIRMED);
        btx.setCompany(company);
        btx.setSettlement(settlement);
        btx.setConfirmations(12);
        btx.setBlockNumber(100500L);
        btx.setSubmittedAt(Instant.now().minus(10, ChronoUnit.MINUTES));
        btx.setConfirmedAt(Instant.now());
        btx = blockchainTransactionRepository.save(btx);
        assertNotNull(btx.getId());
        assertEquals("0x1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef", btx.getTxHash());

        // 10. CreditTransaction
        CreditTransaction ctx = new CreditTransaction();
        ctx.setCompany(company);
        ctx.setTransactionType(CreditTransactionType.ISSUANCE);
        ctx.setAmount(14L);
        ctx.setSettlement(settlement);
        ctx.setBlockchainTransaction(btx);
        ctx.setStatus(CreditTransactionStatus.COMPLETED);
        ctx.setTimestamp(Instant.now());
        ctx = creditTransactionRepository.save(ctx);
        assertNotNull(ctx.getId());
        assertEquals(14L, ctx.getAmount());
        assertEquals(CreditTransactionType.ISSUANCE, ctx.getTransactionType());
    }
}
