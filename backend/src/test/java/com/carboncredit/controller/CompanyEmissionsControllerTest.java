package com.carboncredit.controller;

import com.carboncredit.entity.Company;
import com.carboncredit.entity.EmissionLimit;
import com.carboncredit.entity.EmissionReading;
import com.carboncredit.entity.IoTDevice;
import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.entity.enums.IoTDeviceStatus;
import com.carboncredit.entity.enums.PeriodType;
import com.carboncredit.entity.enums.UserRole;
import com.carboncredit.entity.enums.ValidationStatus;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.EmissionLimitRepository;
import com.carboncredit.repository.EmissionReadingRepository;
import com.carboncredit.repository.IoTDeviceRepository;
import com.carboncredit.repository.UserRepository;
import com.carboncredit.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CompanyEmissionsControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private IoTDeviceRepository deviceRepository;
    @Autowired private EmissionLimitRepository limitRepository;
    @Autowired private EmissionReadingRepository readingRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Company company1;
    private Company company2;
    private User company1User;
    private User adminUser;
    private String company1Token;
    private String adminToken;
    private IoTDevice device1;
    private IoTDevice device2;

    @BeforeEach
    void setUp() {
        company1 = new Company();
        company1.setName("GreenTech Corp");
        company1.setRegistrationNumber("REG-GT-001");
        company1.setStatus(CompanyStatus.ACTIVE);
        company1.setContactEmail("contact@greentech.com");
        company1 = companyRepository.saveAndFlush(company1);

        company2 = new Company();
        company2.setName("Other Energy Ltd");
        company2.setRegistrationNumber("REG-OE-002");
        company2.setStatus(CompanyStatus.ACTIVE);
        company2.setContactEmail("contact@otherenergy.com");
        company2 = companyRepository.saveAndFlush(company2);

        company1User = new User();
        company1User.setName("Green User");
        company1User.setEmail("user@greentech.com");
        company1User.setPasswordHash(passwordEncoder.encode("Password123!"));
        company1User.setRole(UserRole.COMPANY);
        company1User.setCompany(company1);
        company1User.setEnabled(true);
        company1User = userRepository.saveAndFlush(company1User);
        company1Token = jwtService.generateToken(company1User);

        adminUser = new User();
        adminUser.setName("Admin User");
        adminUser.setEmail("admin@platform.com");
        adminUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        adminUser.setRole(UserRole.ADMIN);
        adminUser.setEnabled(true);
        adminUser = userRepository.saveAndFlush(adminUser);
        adminToken = jwtService.generateToken(adminUser);

        // Devices
        device1 = new IoTDevice();
        device1.setDeviceId("GT-DEV-001");
        device1.setName("GT Main Stack");
        device1.setCompany(company1);
        device1.setDeviceSecretHash("hash_secret_123");
        device1.setFlowRate(new BigDecimal("100.0"));
        device1.setStatus(IoTDeviceStatus.ACTIVE);
        device1.setLastSeenAt(Instant.now());
        device1 = deviceRepository.saveAndFlush(device1);

        device2 = new IoTDevice();
        device2.setDeviceId("OE-DEV-002");
        device2.setName("Other Main Stack");
        device2.setCompany(company2);
        device2.setDeviceSecretHash("hash_secret_456");
        device2.setFlowRate(new BigDecimal("200.0"));
        device2.setStatus(IoTDeviceStatus.ACTIVE);
        device2.setLastSeenAt(Instant.now());
        device2 = deviceRepository.saveAndFlush(device2);

        // Emission Limit for current month
        YearMonth currentMonth = YearMonth.now(ZoneOffset.UTC);
        Instant monthStart = currentMonth.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant monthEnd = currentMonth.plusMonths(1).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        EmissionLimit limit = new EmissionLimit();
        limit.setCompany(company1);
        limit.setLimitTonnes(new BigDecimal("500.0000"));
        limit.setPeriodType(PeriodType.MONTHLY);
        limit.setEffectiveFrom(monthStart);
        limit.setEffectiveTo(monthEnd);
        limitRepository.saveAndFlush(limit);

        // Reading for device1 (Company 1)
        EmissionReading reading1 = new EmissionReading();
        reading1.setDevice(device1);
        reading1.setCo2Ppm(new BigDecimal("420.50"));
        reading1.setFlowRate(new BigDecimal("100.00"));
        reading1.setEstimatedKgCo2(new BigDecimal("50000.0000")); // 50 tonnes
        reading1.setTimestamp(Instant.now());
        reading1.setValidationStatus(ValidationStatus.VALID);
        reading1.setValidationReason("Verified normal");
        readingRepository.saveAndFlush(reading1);

        // Reading for device2 (Company 2)
        EmissionReading reading2 = new EmissionReading();
        reading2.setDevice(device2);
        reading2.setCo2Ppm(new BigDecimal("600.00"));
        reading2.setFlowRate(new BigDecimal("200.00"));
        reading2.setEstimatedKgCo2(new BigDecimal("80000.0000")); // 80 tonnes
        reading2.setTimestamp(Instant.now());
        reading2.setValidationStatus(ValidationStatus.VALID);
        reading2.setValidationReason("Verified normal");
        readingRepository.saveAndFlush(reading2);
    }

    @Test
    @DisplayName("GET /api/company/emissions/summary requires authentication")
    void testGetSummaryUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/company/emissions/summary"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/company/emissions/summary returns 403 for ADMIN role")
    void testGetSummaryForbiddenForAdmin() throws Exception {
        mockMvc.perform(get("/api/company/emissions/summary")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/company/emissions/summary returns correct summary for authenticated company")
    void testGetSummarySuccess() throws Exception {
        mockMvc.perform(get("/api/company/emissions/summary")
                        .header("Authorization", "Bearer " + company1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasLimit", is(true)))
                .andExpect(jsonPath("$.limitTonnes", is(500.0)))
                .andExpect(jsonPath("$.verifiedTonnes", is(50.0)))
                .andExpect(jsonPath("$.remainingAllowanceTonnes", is(450.0)))
                .andExpect(jsonPath("$.deficit", is(false)))
                .andExpect(jsonPath("$.validCount", is(1)))
                .andExpect(jsonPath("$.latestReading.deviceId", is("GT-DEV-001")));
    }

    @Test
    @DisplayName("GET /api/company/emissions/readings enforces company isolation")
    void testGetReadingsCompanyIsolation() throws Exception {
        mockMvc.perform(get("/api/company/emissions/readings")
                        .header("Authorization", "Bearer " + company1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].deviceId", is("GT-DEV-001")))
                .andExpect(jsonPath("$.content[0].estimatedKgCo2", is(50000.0)));
    }

    @Test
    @DisplayName("GET /api/company/devices lists company devices with health and no secrets")
    void testGetCompanyDevices() throws Exception {
        mockMvc.perform(get("/api/company/devices")
                        .header("Authorization", "Bearer " + company1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].deviceId", is("GT-DEV-001")))
                .andExpect(jsonPath("$[0].name", is("GT Main Stack")))
                .andExpect(jsonPath("$[0].healthStatus", is("ONLINE")))
                .andExpect(jsonPath("$[0].latestReading.deviceId", is("GT-DEV-001")))
                .andExpect(jsonPath("$[0].deviceSecretHash").doesNotExist())
                .andExpect(jsonPath("$[0].secret").doesNotExist());
    }
}
