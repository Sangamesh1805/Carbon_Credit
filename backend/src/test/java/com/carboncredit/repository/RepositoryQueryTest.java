package com.carboncredit.repository;

import com.carboncredit.entity.*;
import com.carboncredit.entity.enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RepositoryQueryTest {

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

    private Company companyA;
    private Company companyB;
    private IoTDevice deviceA;

    @BeforeEach
    void setUp() {
        companyA = new Company();
        companyA.setName("Company Alpha");
        companyA.setRegistrationNumber("REG-A-01");
        companyA.setWalletAddress("0xAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA");
        companyA.setStatus(CompanyStatus.ACTIVE);
        companyA = companyRepository.saveAndFlush(companyA);

        companyB = new Company();
        companyB.setName("Company Beta");
        companyB.setRegistrationNumber("REG-B-02");
        companyB.setWalletAddress("0xBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB");
        companyB.setStatus(CompanyStatus.ACTIVE);
        companyB = companyRepository.saveAndFlush(companyB);

        deviceA = new IoTDevice();
        deviceA.setDeviceId("DEVICE-A-001");
        deviceA.setName("Stack Alpha");
        deviceA.setCompany(companyA);
        deviceA.setFlowRate(new BigDecimal("12.000000"));
        deviceA.setStatus(IoTDeviceStatus.ACTIVE);
        deviceA = ioTDeviceRepository.saveAndFlush(deviceA);
    }

    @Test
    @DisplayName("UserRepository: findByEmail")
    void testUserRepository() {
        User user = new User();
        user.setName("Admin User");
        user.setEmail("admin@platform.example.com");
        user.setRole(UserRole.ADMIN);
        userRepository.saveAndFlush(user);

        Optional<User> found = userRepository.findByEmail("admin@platform.example.com");
        assertTrue(found.isPresent());
        assertEquals("Admin User", found.get().getName());
        assertTrue(userRepository.existsByEmail("admin@platform.example.com"));
        assertFalse(userRepository.existsByEmail("nonexistent@example.com"));
    }

    @Test
    @DisplayName("CompanyRepository: findByRegistrationNumber & findByWalletAddress")
    void testCompanyRepository() {
        Optional<Company> byReg = companyRepository.findByRegistrationNumber("REG-A-01");
        assertTrue(byReg.isPresent());
        assertEquals("Company Alpha", byReg.get().getName());

        Optional<Company> byWallet = companyRepository.findByWalletAddress("0xAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA");
        assertTrue(byWallet.isPresent());
        assertEquals("Company Alpha", byWallet.get().getName());
    }

    @Test
    @DisplayName("IoTDeviceRepository: findByDeviceId & findByCompanyId")
    void testIoTDeviceRepository() {
        Optional<IoTDevice> byDevId = ioTDeviceRepository.findByDeviceId("DEVICE-A-001");
        assertTrue(byDevId.isPresent());
        assertEquals("Stack Alpha", byDevId.get().getName());

        List<IoTDevice> byComp = ioTDeviceRepository.findByCompanyId(companyA.getId());
        assertEquals(1, byComp.size());
    }

    @Test
    @DisplayName("EmissionReadingRepository: findByDevice_DeviceIdAndTimestamp & paginated queries")
    void testEmissionReadingRepository() {
        Instant t1 = Instant.now().minus(2, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.SECONDS);
        Instant t2 = Instant.now().minus(1, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.SECONDS);

        EmissionReading r1 = new EmissionReading();
        r1.setDevice(deviceA);
        r1.setCo2Ppm(new BigDecimal("410.0000"));
        r1.setFlowRate(deviceA.getFlowRate());
        r1.setEstimatedKgCo2(new BigDecimal("5.000000"));
        r1.setTimestamp(t1);
        r1.setValidationStatus(ValidationStatus.VALID);
        emissionReadingRepository.saveAndFlush(r1);

        EmissionReading r2 = new EmissionReading();
        r2.setDevice(deviceA);
        r2.setCo2Ppm(new BigDecimal("420.0000"));
        r2.setFlowRate(deviceA.getFlowRate());
        r2.setEstimatedKgCo2(new BigDecimal("5.200000"));
        r2.setTimestamp(t2);
        r2.setValidationStatus(ValidationStatus.VALID);
        emissionReadingRepository.saveAndFlush(r2);

        Optional<EmissionReading> found = emissionReadingRepository.findByDevice_DeviceIdAndTimestamp("DEVICE-A-001", t1);
        assertTrue(found.isPresent());
        assertEquals(new BigDecimal("410.0000"), found.get().getCo2Ppm());

        Page<EmissionReading> page = emissionReadingRepository.findByDevice_Id(deviceA.getId(), PageRequest.of(0, 10));
        assertEquals(2, page.getTotalElements());

        Page<EmissionReading> compPage = emissionReadingRepository.findByDevice_CompanyId(companyA.getId(), PageRequest.of(0, 10));
        assertEquals(2, compPage.getTotalElements());
    }

    @Test
    @DisplayName("EmissionLimitRepository: findByCompanyId & findEffectiveLimit")
    void testEmissionLimitRepository() {
        Instant now = Instant.now();
        EmissionLimit limit = new EmissionLimit();
        limit.setCompany(companyA);
        limit.setLimitTonnes(new BigDecimal("500.0000"));
        limit.setPeriodType(PeriodType.MONTHLY);
        limit.setEffectiveFrom(now.minus(15, ChronoUnit.DAYS));
        limit.setEffectiveTo(now.plus(15, ChronoUnit.DAYS));
        emissionLimitRepository.saveAndFlush(limit);

        List<EmissionLimit> limits = emissionLimitRepository.findByCompanyId(companyA.getId());
        assertEquals(1, limits.size());

        Optional<EmissionLimit> effective = emissionLimitRepository.findEffectiveLimit(companyA.getId(), now);
        assertTrue(effective.isPresent());
        assertEquals(new BigDecimal("500.0000"), effective.get().getLimitTonnes());
    }

    @Test
    @DisplayName("MonthlySettlementRepository: findByCompanyIdAndYearAndMonth & paginated query")
    void testMonthlySettlementRepository() {
        MonthlySettlement s = new MonthlySettlement();
        s.setCompany(companyA);
        s.setYear(2026);
        s.setMonth(7);
        s.setStatus(SettlementStatus.SURPLUS);
        s.setCreditsIssued(25L);
        monthlySettlementRepository.saveAndFlush(s);

        Optional<MonthlySettlement> found = monthlySettlementRepository.findByCompanyIdAndYearAndMonth(companyA.getId(), 2026, 7);
        assertTrue(found.isPresent());
        assertEquals(25L, found.get().getCreditsIssued());

        Page<MonthlySettlement> page = monthlySettlementRepository.findByCompanyId(companyA.getId(), PageRequest.of(0, 10));
        assertEquals(1, page.getTotalElements());
    }

    @Test
    @DisplayName("CarbonCreditAccountRepository: findByCompanyId")
    void testCarbonCreditAccountRepository() {
        CarbonCreditAccount acc = new CarbonCreditAccount();
        acc.setCompany(companyA);
        acc.setBalance(150L);
        acc.setTotalEarned(200L);
        carbonCreditAccountRepository.saveAndFlush(acc);

        Optional<CarbonCreditAccount> found = carbonCreditAccountRepository.findByCompanyId(companyA.getId());
        assertTrue(found.isPresent());
        assertEquals(150L, found.get().getBalance());
    }

    @Test
    @DisplayName("MarketplaceListingRepository: findByBlockchainListingId & findByActiveTrue")
    void testMarketplaceListingRepository() {
        MarketplaceListing listing = new MarketplaceListing();
        listing.setCompany(companyA);
        listing.setBlockchainListingId(999L);
        listing.setQuantity(50L);
        listing.setRemainingQuantity(50L);
        listing.setPricePerCredit(new BigDecimal("30.00000000"));
        listing.setExpiration(Instant.now().plus(5, ChronoUnit.DAYS));
        listing.setActive(true);
        marketplaceListingRepository.saveAndFlush(listing);

        Optional<MarketplaceListing> found = marketplaceListingRepository.findByBlockchainListingId(999L);
        assertTrue(found.isPresent());
        assertEquals(50L, found.get().getQuantity());

        Page<MarketplaceListing> active = marketplaceListingRepository.findByActiveTrue(PageRequest.of(0, 10));
        assertEquals(1, active.getTotalElements());

        Page<MarketplaceListing> peerActive = marketplaceListingRepository.findByActiveTrueAndCompanyIdNot(companyB.getId(), PageRequest.of(0, 10));
        assertEquals(1, peerActive.getTotalElements());

        Page<MarketplaceListing> myActive = marketplaceListingRepository.findByCompanyIdAndStatus(companyA.getId(), com.carboncredit.entity.enums.MarketplaceListingStatus.ACTIVE, PageRequest.of(0, 10));
        assertEquals(1, myActive.getTotalElements());
    }

    @Test
    @DisplayName("CreditTransactionRepository: findByCompanyId paginated")
    void testCreditTransactionRepository() {
        CreditTransaction tx = new CreditTransaction();
        tx.setCompany(companyA);
        tx.setCounterpartyCompany(companyB);
        tx.setTransactionType(CreditTransactionType.TRANSFER);
        tx.setAmount(10L);
        tx.setStatus(CreditTransactionStatus.COMPLETED);
        creditTransactionRepository.saveAndFlush(tx);

        Page<CreditTransaction> page = creditTransactionRepository.findByCompanyId(companyA.getId(), PageRequest.of(0, 10));
        assertEquals(1, page.getTotalElements());
    }

    @Test
    @DisplayName("BlockchainTransactionRepository: findByTxHash & findByStatus")
    void testBlockchainTransactionRepository() {
        BlockchainTransaction btx = new BlockchainTransaction();
        btx.setTxHash("0x9999999999999999999999999999999999999999999999999999999999999999");
        btx.setTransactionType(BlockchainTransactionType.LIST);
        btx.setStatus(BlockchainTransactionStatus.PENDING);
        blockchainTransactionRepository.saveAndFlush(btx);

        Optional<BlockchainTransaction> found = blockchainTransactionRepository.findByTxHash(
                "0x9999999999999999999999999999999999999999999999999999999999999999");
        assertTrue(found.isPresent());

        List<BlockchainTransaction> pending = blockchainTransactionRepository.findByStatus(BlockchainTransactionStatus.PENDING);
        assertFalse(pending.isEmpty());
    }
}
