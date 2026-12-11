package com.carboncredit.repository;

import com.carboncredit.entity.*;
import com.carboncredit.entity.enums.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class UniqueConstraintTest {

    @Autowired private CompanyRepository companyRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private IoTDeviceRepository ioTDeviceRepository;
    @Autowired private EmissionReadingRepository emissionReadingRepository;
    @Autowired private MonthlySettlementRepository monthlySettlementRepository;
    @Autowired private CarbonCreditAccountRepository carbonCreditAccountRepository;
    @Autowired private BlockchainTransactionRepository blockchainTransactionRepository;

    private Company testCompany;
    private IoTDevice testDevice;

    @BeforeEach
    void setUp() {
        testCompany = new Company();
        testCompany.setName("Alpha Corp");
        testCompany.setRegistrationNumber("ALPHA-001");
        testCompany.setStatus(CompanyStatus.ACTIVE);
        testCompany = companyRepository.saveAndFlush(testCompany);

        testDevice = new IoTDevice();
        testDevice.setDeviceId("DEVICE-UNIQ-001");
        testDevice.setFlowRate(new BigDecimal("10.000000"));
        testDevice.setStatus(IoTDeviceStatus.ACTIVE);
        testDevice.setCompany(testCompany);
        testDevice = ioTDeviceRepository.saveAndFlush(testDevice);
    }

    @Test
    @DisplayName("EmissionReading: duplicate (deviceId + timestamp) must be rejected")
    void testDuplicateEmissionReadingRejected() {
        Instant fixedTimestamp = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        EmissionReading r1 = new EmissionReading();
        r1.setDevice(testDevice);
        r1.setCo2Ppm(new BigDecimal("400.0000"));
        r1.setFlowRate(testDevice.getFlowRate());
        r1.setEstimatedKgCo2(new BigDecimal("5.000000"));
        r1.setTimestamp(fixedTimestamp);
        r1.setValidationStatus(ValidationStatus.VALID);
        emissionReadingRepository.saveAndFlush(r1);

        EmissionReading r2 = new EmissionReading();
        r2.setDevice(testDevice);
        r2.setCo2Ppm(new BigDecimal("450.0000"));
        r2.setFlowRate(testDevice.getFlowRate());
        r2.setEstimatedKgCo2(new BigDecimal("5.500000"));
        r2.setTimestamp(fixedTimestamp);
        r2.setValidationStatus(ValidationStatus.VALID);

        assertThrows(DataIntegrityViolationException.class, () -> {
            emissionReadingRepository.saveAndFlush(r2);
        });
    }

    @Test
    @DisplayName("MonthlySettlement: duplicate (companyId + year + month) must be rejected")
    void testDuplicateMonthlySettlementRejected() {
        MonthlySettlement s1 = new MonthlySettlement();
        s1.setCompany(testCompany);
        s1.setYear(2026);
        s1.setMonth(5);
        s1.setStatus(SettlementStatus.PENDING);
        monthlySettlementRepository.saveAndFlush(s1);

        MonthlySettlement s2 = new MonthlySettlement();
        s2.setCompany(testCompany);
        s2.setYear(2026);
        s2.setMonth(5);
        s2.setStatus(SettlementStatus.CALCULATED);

        assertThrows(DataIntegrityViolationException.class, () -> {
            monthlySettlementRepository.saveAndFlush(s2);
        });
    }

    @Test
    @DisplayName("BlockchainTransaction: duplicate txHash must be rejected")
    void testDuplicateTxHashRejected() {
        String txHash = "0xaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

        BlockchainTransaction tx1 = new BlockchainTransaction();
        tx1.setTxHash(txHash);
        tx1.setTransactionType(BlockchainTransactionType.MINT);
        tx1.setStatus(BlockchainTransactionStatus.PENDING);
        blockchainTransactionRepository.saveAndFlush(tx1);

        BlockchainTransaction tx2 = new BlockchainTransaction();
        tx2.setTxHash(txHash);
        tx2.setTransactionType(BlockchainTransactionType.TRANSFER);
        tx2.setStatus(BlockchainTransactionStatus.CONFIRMED);

        assertThrows(DataIntegrityViolationException.class, () -> {
            blockchainTransactionRepository.saveAndFlush(tx2);
        });
    }

    @Test
    @DisplayName("CarbonCreditAccount: duplicate company account must be rejected")
    void testDuplicateCarbonCreditAccountRejected() {
        CarbonCreditAccount acc1 = new CarbonCreditAccount();
        acc1.setCompany(testCompany);
        acc1.setBalance(100L);
        carbonCreditAccountRepository.saveAndFlush(acc1);

        CarbonCreditAccount acc2 = new CarbonCreditAccount();
        acc2.setCompany(testCompany);
        acc2.setBalance(50L);

        assertThrows(DataIntegrityViolationException.class, () -> {
            carbonCreditAccountRepository.saveAndFlush(acc2);
        });
    }

    @Test
    @DisplayName("User: duplicate email must be rejected")
    void testDuplicateUserEmailRejected() {
        User u1 = new User();
        u1.setName("Alice");
        u1.setEmail("alice@example.com");
        u1.setRole(UserRole.ADMIN);
        userRepository.saveAndFlush(u1);

        User u2 = new User();
        u2.setName("Alice 2");
        u2.setEmail("alice@example.com");
        u2.setRole(UserRole.ADMIN);

        assertThrows(DataIntegrityViolationException.class, () -> {
            userRepository.saveAndFlush(u2);
        });
    }

    @Test
    @DisplayName("Company: duplicate registrationNumber must be rejected")
    void testDuplicateRegistrationNumberRejected() {
        Company c = new Company();
        c.setName("Duplicate Corp");
        c.setRegistrationNumber("ALPHA-001"); // same as testCompany
        c.setStatus(CompanyStatus.ACTIVE);

        assertThrows(DataIntegrityViolationException.class, () -> {
            companyRepository.saveAndFlush(c);
        });
    }
}
