package com.carboncredit.controller;

import com.carboncredit.entity.*;
import com.carboncredit.entity.enums.*;
import com.carboncredit.repository.*;
import com.carboncredit.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SettlementIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private IoTDeviceRepository ioTDeviceRepository;
    @Autowired private EmissionReadingRepository emissionReadingRepository;
    @Autowired private EmissionLimitRepository emissionLimitRepository;
    @Autowired private MonthlySettlementRepository monthlySettlementRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Company companyA;
    private Company companyB;
    private User adminUser;
    private User userA;
    private User userB;
    private String adminToken;
    private String companyAToken;
    private String companyBToken;

    private IoTDevice deviceA;

    private static final int YEAR = 2026;
    private static final int MONTH = 7; // July 2026

    private Instant periodStart;
    private Instant periodEnd;

    @BeforeEach
    void setUp() {
        YearMonth ym = YearMonth.of(YEAR, MONTH);
        periodStart = ym.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        periodEnd = ym.plusMonths(1).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        // 1. Admin
        adminUser = new User();
        adminUser.setName("Platform Admin");
        adminUser.setEmail("admin-settlement@platform.com");
        adminUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        adminUser.setRole(UserRole.ADMIN);
        adminUser.setEnabled(true);
        adminUser = userRepository.saveAndFlush(adminUser);
        adminToken = jwtService.generateToken(adminUser);

        // 2. Company A & User A
        companyA = new Company();
        companyA.setName("Acme Solar Ltd");
        companyA.setRegistrationNumber("REG-ACME-77");
        companyA.setStatus(CompanyStatus.ACTIVE);
        companyA = companyRepository.saveAndFlush(companyA);

        userA = new User();
        userA.setName("Alice Acme");
        userA.setEmail("alice@acme.com");
        userA.setPasswordHash(passwordEncoder.encode("Password123!"));
        userA.setRole(UserRole.COMPANY);
        userA.setCompany(companyA);
        userA.setEnabled(true);
        userA = userRepository.saveAndFlush(userA);
        companyAToken = jwtService.generateToken(userA);

        // 3. Company B & User B
        companyB = new Company();
        companyB.setName("Beta Wind Ltd");
        companyB.setRegistrationNumber("REG-BETA-88");
        companyB.setStatus(CompanyStatus.ACTIVE);
        companyB = companyRepository.saveAndFlush(companyB);

        userB = new User();
        userB.setName("Bob Beta");
        userB.setEmail("bob@beta.com");
        userB.setPasswordHash(passwordEncoder.encode("Password123!"));
        userB.setRole(UserRole.COMPANY);
        userB.setCompany(companyB);
        userB.setEnabled(true);
        userB = userRepository.saveAndFlush(userB);
        companyBToken = jwtService.generateToken(userB);

        // 4. Device for Company A
        deviceA = new IoTDevice();
        deviceA.setDeviceId("DEVICE-ACME-01");
        deviceA.setName("Sensor A");
        deviceA.setCompany(companyA);
        deviceA.setFlowRate(new BigDecimal("10.000000"));
        deviceA.setStatus(IoTDeviceStatus.ACTIVE);
        deviceA = ioTDeviceRepository.saveAndFlush(deviceA);
    }

    private void setupLimitAndReadings(Company company, IoTDevice device, BigDecimal limitTonnes, BigDecimal readingKg) {
        EmissionLimit limit = new EmissionLimit();
        limit.setCompany(company);
        limit.setLimitTonnes(limitTonnes);
        limit.setPeriodType(PeriodType.MONTHLY);
        limit.setEffectiveFrom(periodStart);
        limit.setEffectiveTo(periodEnd);
        emissionLimitRepository.saveAndFlush(limit);

        EmissionReading reading = new EmissionReading();
        reading.setDevice(device);
        reading.setCo2Ppm(new BigDecimal("500.0000"));
        reading.setFlowRate(device.getFlowRate());
        reading.setEstimatedKgCo2(readingKg);
        reading.setTimestamp(periodStart.plus(10, ChronoUnit.DAYS));
        reading.setValidationStatus(ValidationStatus.VALID);
        emissionReadingRepository.saveAndFlush(reading);
    }

    @Test
    @DisplayName("30. ADMIN can trigger manual settlement via POST /api/admin/settlements/{companyId}/{year}/{month}")
    void admin_canTriggerManualSettlement() throws Exception {
        setupLimitAndReadings(companyA, deviceA, new BigDecimal("100.0000"), new BigDecimal("75000.000000")); // 75 t -> surplus 25 t

        mockMvc.perform(post("/api/admin/settlements/{companyId}/{year}/{month}", companyA.getId(), YEAR, MONTH)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyId", is(companyA.getId().intValue())))
                .andExpect(jsonPath("$.companyName", is("Acme Solar Ltd")))
                .andExpect(jsonPath("$.year", is(YEAR)))
                .andExpect(jsonPath("$.month", is(MONTH)))
                .andExpect(jsonPath("$.emissionLimit", is(100.0000)))
                .andExpect(jsonPath("$.verifiedEmission", is(75.0000)))
                .andExpect(jsonPath("$.surplus", is(25.0000)))
                .andExpect(jsonPath("$.deficit", is(0.0000)))
                .andExpect(jsonPath("$.creditsIssued", is(25)))
                .andExpect(jsonPath("$.creditsRequired", is(0)))
                .andExpect(jsonPath("$.creditsRetired", is(0)))
                .andExpect(jsonPath("$.status", is("SURPLUS")))
                .andExpect(jsonPath("$.settledAt", notNullValue()));
    }

    @Test
    @DisplayName("31. COMPANY cannot trigger settlement and receives 403 Forbidden")
    void company_cannotTriggerManualSettlement() throws Exception {
        mockMvc.perform(post("/api/admin/settlements/{companyId}/{year}/{month}", companyA.getId(), YEAR, MONTH)
                        .header("Authorization", "Bearer " + companyAToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    @DisplayName("38. ADMIN can trigger DEMO settlement via POST /api/admin/settlements/demo/{companyId}/{year}/{month}")
    void admin_canTriggerDemoSettlement() throws Exception {
        Instant now = Instant.now();
        // Limit covering current time
        EmissionLimit limit = new EmissionLimit();
        limit.setCompany(companyA);
        limit.setLimitTonnes(new BigDecimal("50.0000"));
        limit.setPeriodType(PeriodType.MONTHLY);
        limit.setEffectiveFrom(now.minus(1, ChronoUnit.HOURS));
        limit.setEffectiveTo(now.plus(1, ChronoUnit.HOURS));
        emissionLimitRepository.saveAndFlush(limit);

        // Reading within last 2 minutes (demo window is 5 minutes)
        EmissionReading reading = new EmissionReading();
        reading.setDevice(deviceA);
        reading.setCo2Ppm(new BigDecimal("500.0000"));
        reading.setFlowRate(deviceA.getFlowRate());
        reading.setEstimatedKgCo2(new BigDecimal("10000.000000")); // 10 t
        reading.setTimestamp(now.minus(2, ChronoUnit.MINUTES));
        reading.setValidationStatus(ValidationStatus.VALID);
        emissionReadingRepository.saveAndFlush(reading);

        mockMvc.perform(post("/api/admin/settlements/demo/{companyId}/{year}/{month}", companyA.getId(), YEAR, MONTH)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyId", is(companyA.getId().intValue())))
                .andExpect(jsonPath("$.verifiedEmission", is(10.0000)))
                .andExpect(jsonPath("$.surplus", is(40.0000)))
                .andExpect(jsonPath("$.creditsIssued", is(40)))
                .andExpect(jsonPath("$.status", is("SURPLUS")));
    }

    @Test
    @DisplayName("33. ADMIN can list settlements with filtering and pagination")
    void admin_canListSettlementsWithFilters() throws Exception {
        MonthlySettlement settlementA = new MonthlySettlement();
        settlementA.setCompany(companyA);
        settlementA.setYear(YEAR);
        settlementA.setMonth(MONTH);
        settlementA.setEmissionLimit(new BigDecimal("100.0000"));
        settlementA.setVerifiedEmission(new BigDecimal("80.0000"));
        settlementA.setSurplus(new BigDecimal("20.0000"));
        settlementA.setDeficit(BigDecimal.ZERO);
        settlementA.setCreditsIssued(20L);
        settlementA.setCreditsRequired(0L);
        settlementA.setCreditsRetired(0L);
        settlementA.setStatus(SettlementStatus.SURPLUS);
        settlementA.setSettledAt(Instant.now());
        settlementA = monthlySettlementRepository.saveAndFlush(settlementA);

        // List all settlements as admin
        mockMvc.perform(get("/api/admin/settlements")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(1))));

        // Filter by companyId
        mockMvc.perform(get("/api/admin/settlements")
                        .param("companyId", companyA.getId().toString())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].companyId", is(companyA.getId().intValue())));

        // Get single settlement by ID
        mockMvc.perform(get("/api/admin/settlements/{id}", settlementA.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(settlementA.getId().intValue())))
                .andExpect(jsonPath("$.status", is("SURPLUS")));
    }

    @Test
    @DisplayName("32. COMPANY can only view its own settlements and cannot access another company's settlement")
    void company_canOnlyViewOwnSettlements() throws Exception {
        // Settlement for Company A
        MonthlySettlement settlementA = new MonthlySettlement();
        settlementA.setCompany(companyA);
        settlementA.setYear(YEAR);
        settlementA.setMonth(MONTH);
        settlementA.setEmissionLimit(new BigDecimal("100.0000"));
        settlementA.setVerifiedEmission(new BigDecimal("80.0000"));
        settlementA.setSurplus(new BigDecimal("20.0000"));
        settlementA.setDeficit(BigDecimal.ZERO);
        settlementA.setCreditsIssued(20L);
        settlementA.setCreditsRequired(0L);
        settlementA.setCreditsRetired(0L);
        settlementA.setStatus(SettlementStatus.SURPLUS);
        settlementA.setSettledAt(Instant.now());
        settlementA = monthlySettlementRepository.saveAndFlush(settlementA);

        // Settlement for Company B
        MonthlySettlement settlementB = new MonthlySettlement();
        settlementB.setCompany(companyB);
        settlementB.setYear(YEAR);
        settlementB.setMonth(MONTH);
        settlementB.setEmissionLimit(new BigDecimal("100.0000"));
        settlementB.setVerifiedEmission(new BigDecimal("110.0000"));
        settlementB.setSurplus(BigDecimal.ZERO);
        settlementB.setDeficit(new BigDecimal("10.0000"));
        settlementB.setCreditsIssued(0L);
        settlementB.setCreditsRequired(10L);
        settlementB.setCreditsRetired(0L);
        settlementB.setStatus(SettlementStatus.CREDIT_REQUIRED);
        settlementB.setSettledAt(Instant.now());
        settlementB = monthlySettlementRepository.saveAndFlush(settlementB);

        // Company A lists own settlements -> should see Company A's settlement
        mockMvc.perform(get("/api/company/settlements")
                        .header("Authorization", "Bearer " + companyAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].companyId", is(companyA.getId().intValue())));

        // Company A accesses own settlement by ID -> 200 OK
        mockMvc.perform(get("/api/company/settlements/{id}", settlementA.getId())
                        .header("Authorization", "Bearer " + companyAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(settlementA.getId().intValue())));

        // Company A tries to access Company B's settlement by ID -> 403 Forbidden!
        mockMvc.perform(get("/api/company/settlements/{id}", settlementB.getId())
                        .header("Authorization", "Bearer " + companyAToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    @DisplayName("Unauthenticated request to settlement endpoints returns 401 Unauthorized")
    void unauthenticatedRequests_return401() throws Exception {
        mockMvc.perform(get("/api/admin/settlements"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/company/settlements"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Controlled error (400 Bad Request) when settling without an applicable emission limit")
    void missingLimit_returns400BadRequest() throws Exception {
        // Readings exist, but NO limit exists for companyA
        EmissionReading reading = new EmissionReading();
        reading.setDevice(deviceA);
        reading.setCo2Ppm(new BigDecimal("500.0000"));
        reading.setFlowRate(deviceA.getFlowRate());
        reading.setEstimatedKgCo2(new BigDecimal("50000.000000"));
        reading.setTimestamp(periodStart.plus(10, ChronoUnit.DAYS));
        reading.setValidationStatus(ValidationStatus.VALID);
        emissionReadingRepository.saveAndFlush(reading);

        mockMvc.perform(post("/api/admin/settlements/{companyId}/{year}/{month}", companyA.getId(), YEAR, MONTH)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("No applicable monthly emission limit found")));
    }
}
