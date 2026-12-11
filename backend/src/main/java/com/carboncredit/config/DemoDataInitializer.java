package com.carboncredit.config;

import com.carboncredit.entity.Company;
import com.carboncredit.entity.EmissionLimit;
import com.carboncredit.entity.IoTDevice;
import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.entity.enums.IoTDeviceStatus;
import com.carboncredit.entity.enums.PeriodType;
import com.carboncredit.entity.enums.UserRole;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.EmissionLimitRepository;
import com.carboncredit.repository.IoTDeviceRepository;
import com.carboncredit.repository.UserRepository;
import com.carboncredit.service.CreditAccountService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Initializes baseline demo data in MySQL if absent.
 * Excluded in test profile to maintain pure test isolation.
 */
@Component
@Profile("!test")
public class DemoDataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final IoTDeviceRepository iotDeviceRepository;
    private final EmissionLimitRepository emissionLimitRepository;
    private final CreditAccountService creditAccountService;
    private final PasswordEncoder passwordEncoder;

    public DemoDataInitializer(UserRepository userRepository,
                               CompanyRepository companyRepository,
                               IoTDeviceRepository iotDeviceRepository,
                               EmissionLimitRepository emissionLimitRepository,
                               CreditAccountService creditAccountService,
                               PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.iotDeviceRepository = iotDeviceRepository;
        this.emissionLimitRepository = emissionLimitRepository;
        this.creditAccountService = creditAccountService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        log.info("Checking baseline demo data...");

        // 1. Admin User
        if (userRepository.findByEmail("admin@platform.com").isEmpty()) {
            User admin = new User();
            admin.setName("Platform Administrator");
            admin.setEmail("admin@platform.com");
            admin.setPasswordHash(passwordEncoder.encode("Admin123!"));
            admin.setRole(UserRole.ADMIN);
            admin.setEnabled(true);
            userRepository.save(admin);
            log.info("Seeded Admin: admin@platform.com");
        }

        // 2. Company A (GreenTech Industries)
        Company companyA = companyRepository.findByRegistrationNumber("REG-GT-001").orElseGet(() -> {
            Company c = new Company();
            c.setName("GreenTech Industries");
            c.setRegistrationNumber("REG-GT-001");
            c.setIndustryType("Manufacturing");
            c.setContactEmail("contact@greentech.com");
            c.setStatus(CompanyStatus.ACTIVE);
            c.setWalletAddress("0x70997970C51812dc3A010C7d01b50e0d17dc79C8"); // Hardhat Account #1
            return companyRepository.save(c);
        });

        // Company A User
        if (userRepository.findByEmail("user@greentech.com").isEmpty()) {
            User userA = new User();
            userA.setName("GreenTech Operator");
            userA.setEmail("user@greentech.com");
            userA.setPasswordHash(passwordEncoder.encode("Password123!"));
            userA.setRole(UserRole.COMPANY);
            userA.setCompany(companyA);
            userA.setEnabled(true);
            userRepository.save(userA);
            log.info("Seeded Company A User: user@greentech.com");
        }

        // Company A Credit Account
        creditAccountService.getOrCreateAccount(companyA);

        // Company A IoT Device
        if (iotDeviceRepository.findByDeviceId("ESP32-GT-001").isEmpty()) {
            IoTDevice devA = new IoTDevice();
            devA.setDeviceId("ESP32-GT-001");
            devA.setName("Stack Monitor A1");
            devA.setCompany(companyA);
            devA.setFlowRate(new BigDecimal("250.000000"));
            devA.setDeviceSecretHash(passwordEncoder.encode("secret-gt-001"));
            devA.setStatus(IoTDeviceStatus.ACTIVE);
            devA.setLastSeenAt(Instant.now());
            iotDeviceRepository.save(devA);
            log.info("Seeded Device: ESP32-GT-001");
        }

        // Company A Emission Limit (for current year and month)
        LocalDate now = LocalDate.now();
        Instant monthStart = now.withDayOfMonth(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant monthEnd = now.withDayOfMonth(now.lengthOfMonth()).atTime(23, 59, 59).atZone(ZoneOffset.UTC).toInstant();

        if (emissionLimitRepository.findEffectiveLimit(companyA.getId(), monthStart).isEmpty()) {
            EmissionLimit limitA = new EmissionLimit();
            limitA.setCompany(companyA);
            limitA.setPeriodType(PeriodType.MONTHLY);
            limitA.setLimitTonnes(new BigDecimal("100.0000"));
            limitA.setEffectiveFrom(monthStart);
            limitA.setEffectiveTo(monthEnd);
            emissionLimitRepository.save(limitA);
            log.info("Seeded Limit for Company A: 100 tCO2");
        }

        // 3. Company B (EcoCarbon Corp)
        Company companyB = companyRepository.findByRegistrationNumber("REG-EC-002").orElseGet(() -> {
            Company c = new Company();
            c.setName("EcoCarbon Corp");
            c.setRegistrationNumber("REG-EC-002");
            c.setIndustryType("Energy");
            c.setContactEmail("contact@ecocarbon.com");
            c.setStatus(CompanyStatus.ACTIVE);
            // Non-verified wallet initially so verification flow can be demonstrated or set directly
            c.setWalletAddress(null);
            return companyRepository.save(c);
        });

        // Company B User
        if (userRepository.findByEmail("user@ecocarbon.com").isEmpty()) {
            User userB = new User();
            userB.setName("EcoCarbon Operator");
            userB.setEmail("user@ecocarbon.com");
            userB.setPasswordHash(passwordEncoder.encode("Password123!"));
            userB.setRole(UserRole.COMPANY);
            userB.setCompany(companyB);
            userB.setEnabled(true);
            userRepository.save(userB);
            log.info("Seeded Company B User: user@ecocarbon.com");
        }

        // Company B Credit Account
        creditAccountService.getOrCreateAccount(companyB);

        // Company B IoT Device
        if (iotDeviceRepository.findByDeviceId("ESP32-EC-001").isEmpty()) {
            IoTDevice devB = new IoTDevice();
            devB.setDeviceId("ESP32-EC-001");
            devB.setName("Turbine Sensor B1");
            devB.setCompany(companyB);
            devB.setFlowRate(new BigDecimal("350.000000"));
            devB.setDeviceSecretHash(passwordEncoder.encode("secret-ec-002"));
            devB.setStatus(IoTDeviceStatus.ACTIVE);
            devB.setLastSeenAt(Instant.now());
            iotDeviceRepository.save(devB);
            log.info("Seeded Device: ESP32-EC-001");
        }

        // Company B Emission Limit
        if (emissionLimitRepository.findEffectiveLimit(companyB.getId(), monthStart).isEmpty()) {
            EmissionLimit limitB = new EmissionLimit();
            limitB.setCompany(companyB);
            limitB.setPeriodType(PeriodType.MONTHLY);
            limitB.setLimitTonnes(new BigDecimal("100.0000"));
            limitB.setEffectiveFrom(monthStart);
            limitB.setEffectiveTo(monthEnd);
            emissionLimitRepository.save(limitB);
            log.info("Seeded Limit for Company B: 100 tCO2");
        }

        log.info("Demo data check complete.");
    }
}
