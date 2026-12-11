package com.carboncredit.iot;

import com.carboncredit.dto.IoTReadingRequest;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.EmissionReading;
import com.carboncredit.entity.IoTDevice;
import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.entity.enums.IoTDeviceStatus;
import com.carboncredit.entity.enums.UserRole;
import com.carboncredit.entity.enums.ValidationStatus;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.EmissionReadingRepository;
import com.carboncredit.repository.IoTDeviceRepository;
import com.carboncredit.repository.UserRepository;
import com.carboncredit.security.JwtService;
import com.carboncredit.service.IoTDeviceAuthenticationService;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class IoTReadingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IoTDeviceRepository ioTDeviceRepository;

    @Autowired
    private EmissionReadingRepository emissionReadingRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private IoTDeviceAuthenticationService deviceAuthService;

    private Company testCompany;
    private IoTDevice activeDevice;
    private IoTDevice inactiveDevice;
    private IoTDevice decommissionedDevice;
    private User companyUser;

    private static final String DEVICE_ID = "ESP32-001";
    private static final String RAW_SECRET = "DeviceSecureSecret123!";
    private static final BigDecimal AUTHORITATIVE_FLOW_RATE = new BigDecimal("0.500000");

    @BeforeEach
    void setUp() {
        testCompany = new Company();
        testCompany.setName("CarbonTech Industries");
        testCompany.setRegistrationNumber("REG-CT-101");
        testCompany.setContactEmail("ops@carbontech.com");
        testCompany.setIndustryType("Manufacturing");
        testCompany.setStatus(CompanyStatus.ACTIVE);
        testCompany = companyRepository.save(testCompany);

        // Active IoT Device
        activeDevice = deviceAuthService.createTestDevice(
                DEVICE_ID,
                RAW_SECRET,
                testCompany,
                AUTHORITATIVE_FLOW_RATE,
                IoTDeviceStatus.ACTIVE
        );

        // Inactive IoT Device
        inactiveDevice = deviceAuthService.createTestDevice(
                "ESP32-INACTIVE",
                RAW_SECRET,
                testCompany,
                AUTHORITATIVE_FLOW_RATE,
                IoTDeviceStatus.INACTIVE
        );

        // Decommissioned IoT Device
        decommissionedDevice = deviceAuthService.createTestDevice(
                "ESP32-DECOMMISSIONED",
                RAW_SECRET,
                testCompany,
                AUTHORITATIVE_FLOW_RATE,
                IoTDeviceStatus.DECOMMISSIONED
        );

        // Company User for human JWT checks
        companyUser = new User();
        companyUser.setName("Operator Bob");
        companyUser.setEmail("operator@carbontech.com");
        companyUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        companyUser.setRole(UserRole.COMPANY);
        companyUser.setCompany(testCompany);
        companyUser.setEnabled(true);
        companyUser = userRepository.save(companyUser);
    }

    // =========================================================================
    // 1. Device Authentication Tests
    // =========================================================================

    @Test
    @DisplayName("1. Valid deviceId + secret succeeds")
    void validDeviceIdAndSecret_succeeds() throws Exception {
        Instant timestamp = Instant.now().minusSeconds(10);
        IoTReadingRequest request = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("450.25"), timestamp
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deviceId", is(DEVICE_ID)))
                .andExpect(jsonPath("$.validationStatus", is("VALID")))
                .andExpect(jsonPath("$.readingId", notNullValue()));
    }

    @Test
    @DisplayName("2. Unknown device returns 401")
    void unknownDevice_returns401() throws Exception {
        IoTReadingRequest request = new IoTReadingRequest(
                "ESP32-NONEXISTENT", RAW_SECRET, new BigDecimal("450.25"), Instant.now()
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.message", is("Invalid device credentials")));
    }

    @Test
    @DisplayName("3. Wrong secret returns 401")
    void wrongSecret_returns401() throws Exception {
        IoTReadingRequest request = new IoTReadingRequest(
                DEVICE_ID, "WrongSecret999!", new BigDecimal("450.25"), Instant.now()
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.message", is("Invalid device credentials")));
    }

    @Test
    @DisplayName("4. Inactive device returns 401")
    void inactiveDevice_returns401() throws Exception {
        IoTReadingRequest request = new IoTReadingRequest(
                inactiveDevice.getDeviceId(), RAW_SECRET, new BigDecimal("450.25"), Instant.now()
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.message", is("Invalid device credentials")));
    }

    @Test
    @DisplayName("5. Decommissioned device returns 401")
    void decommissionedDevice_returns401() throws Exception {
        IoTReadingRequest request = new IoTReadingRequest(
                decommissionedDevice.getDeviceId(), RAW_SECRET, new BigDecimal("450.25"), Instant.now()
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.message", is("Invalid device credentials")));
    }

    @Test
    @DisplayName("6. Device secret is never returned in response")
    void deviceSecret_isNeverReturnedInResponse() throws Exception {
        IoTReadingRequest request = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("450.25"), Instant.now().minusSeconds(5)
        );

        MvcResult result = mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        assertThat(responseBody).doesNotContain(RAW_SECRET);
        assertThat(responseBody).doesNotContain("deviceSecretHash");
        assertThat(responseBody).doesNotContain("deviceSecret");
    }

    @Test
    @DisplayName("7. Device secret is never stored plaintext")
    void deviceSecret_isNeverStoredPlaintext() {
        IoTDevice device = ioTDeviceRepository.findByDeviceId(DEVICE_ID).orElseThrow();
        assertThat(device.getDeviceSecretHash()).isNotEqualTo(RAW_SECRET);
        assertThat(device.getDeviceSecretHash()).startsWith("$2a$");
        assertThat(passwordEncoder.matches(RAW_SECRET, device.getDeviceSecretHash())).isTrue();
    }

    // =========================================================================
    // 2. Reading Ingestion & Authoritative Backend Resolution Tests
    // =========================================================================

    @Test
    @DisplayName("8. Valid reading is persisted")
    void validReading_isPersisted() throws Exception {
        Instant timestamp = Instant.now().minusSeconds(15);
        IoTReadingRequest request = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("450.25"), timestamp
        );

        MvcResult result = mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andReturn();

        List<EmissionReading> readings = emissionReadingRepository.findAll();
        assertThat(readings).hasSize(1);
        EmissionReading saved = readings.get(0);
        assertThat(saved.getDevice().getDeviceId()).isEqualTo(DEVICE_ID);
        assertThat(saved.getCo2Ppm()).isEqualByComparingTo(new BigDecimal("450.2500"));
        assertThat(saved.getValidationStatus()).isEqualTo(ValidationStatus.VALID);
    }

    @Test
    @DisplayName("8b. Hardware Telemetry: Stores rawAdc and voltageMv with prototype CO2 estimate")
    void hardwareReading_storesRawAdcAndVoltageMv() throws Exception {
        Instant timestamp = Instant.now().minusSeconds(10);
        IoTReadingRequest request = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("462.50"), 1320, 1056, timestamp
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rawAdc").value(1320))
                .andExpect(jsonPath("$.voltageMv").value(1056))
                .andExpect(jsonPath("$.validationStatus").value("VALID"));

        EmissionReading saved = emissionReadingRepository.findAll().get(0);
        assertThat(saved.getRawAdc()).isEqualTo(1320);
        assertThat(saved.getVoltageMv()).isEqualTo(1056);
        assertThat(saved.getCo2Ppm()).isEqualByComparingTo(new BigDecimal("462.5000"));
    }

    @Test
    @DisplayName("9. Backend resolves company from device")
    void backendResolvesCompanyFromDevice() throws Exception {
        Instant timestamp = Instant.now().minusSeconds(10);
        IoTReadingRequest request = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("450.25"), timestamp
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        EmissionReading saved = emissionReadingRepository.findAll().get(0);
        assertThat(saved.getDevice().getCompany().getId()).isEqualTo(testCompany.getId());
        assertThat(saved.getDevice().getCompany().getName()).isEqualTo("CarbonTech Industries");
    }

    @Test
    @DisplayName("10. Backend resolves flowRate from IoTDevice")
    void backendResolvesFlowRateFromIoTDevice() throws Exception {
        Instant timestamp = Instant.now().minusSeconds(10);
        IoTReadingRequest request = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("450.25"), timestamp
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        EmissionReading saved = emissionReadingRepository.findAll().get(0);
        assertThat(saved.getFlowRate()).isEqualByComparingTo(AUTHORITATIVE_FLOW_RATE);
    }

    @Test
    @DisplayName("11. Client-supplied flowRate is not accepted/trusted")
    void clientSuppliedFlowRate_isIgnored() throws Exception {
        Instant timestamp = Instant.now().minusSeconds(10);
        // Client attempts to spoof flowRate = 999.999
        Map<String, Object> maliciousPayload = Map.of(
                "deviceId", DEVICE_ID,
                "deviceSecret", RAW_SECRET,
                "co2Ppm", 450.25,
                "timestamp", timestamp.toString(),
                "flowRate", 999.999
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(maliciousPayload)))
                .andExpect(status().isOk());

        EmissionReading saved = emissionReadingRepository.findAll().get(0);
        // Authoritative flow rate must remain 0.500000, NOT 999.999
        assertThat(saved.getFlowRate()).isEqualByComparingTo(AUTHORITATIVE_FLOW_RATE);
    }

    @Test
    @DisplayName("12. Client-supplied companyId is not accepted/trusted")
    void clientSuppliedCompanyId_isIgnored() throws Exception {
        Instant timestamp = Instant.now().minusSeconds(10);
        // Client attempts to spoof companyId = 9999
        Map<String, Object> maliciousPayload = Map.of(
                "deviceId", DEVICE_ID,
                "deviceSecret", RAW_SECRET,
                "co2Ppm", 450.25,
                "timestamp", timestamp.toString(),
                "companyId", 9999
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(maliciousPayload)))
                .andExpect(status().isOk());

        EmissionReading saved = emissionReadingRepository.findAll().get(0);
        assertThat(saved.getDevice().getCompany().getId()).isEqualTo(testCompany.getId());
    }

    @Test
    @DisplayName("13. Client-supplied estimated emission is not accepted/trusted")
    void clientSuppliedEstimatedEmission_isIgnored() throws Exception {
        Instant timestamp = Instant.now().minusSeconds(10);
        // Client attempts to claim estimatedKgCo2 = 0.000001
        Map<String, Object> maliciousPayload = Map.of(
                "deviceId", DEVICE_ID,
                "deviceSecret", RAW_SECRET,
                "co2Ppm", 450.25,
                "timestamp", timestamp.toString(),
                "estimatedKgCo2", 0.000001
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(maliciousPayload)))
                .andExpect(status().isOk());

        EmissionReading saved = emissionReadingRepository.findAll().get(0);
        // First reading has duration 0 -> 0.000000 kg, NOT 0.000001
        assertThat(saved.getEstimatedKgCo2()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    // =========================================================================
    // 3. Calculation & Duration Tests
    // =========================================================================

    @Test
    @DisplayName("16. First reading has no invented duration -> 0 emission")
    void firstReading_hasZeroEmission() throws Exception {
        Instant t1 = Instant.now().minusSeconds(60);
        IoTReadingRequest request = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("500.00"), t1
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedKgCo2", is(0.0)));

        EmissionReading saved = emissionReadingRepository.findAll().get(0);
        assertThat(saved.getEstimatedKgCo2()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("17. Subsequent reading duration is calculated correctly and emissions computed")
    void subsequentReading_calculatesDurationAndEmissionsCorrectly() throws Exception {
        Instant t1 = Instant.now().minusSeconds(60);
        Instant t2 = Instant.now().minusSeconds(30); // 30 seconds after t1

        // Reading 1: first reading
        IoTReadingRequest r1 = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("500.00"), t1
        );
        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedKgCo2", is(0.0)));

        // Reading 2: 30s duration
        // flowRate = 0.5, duration = 30s, co2Ppm = 500
        // CO2_kg = 0.5 * 30 * (500 / 1,000,000) * 1.96 = 0.014700 kg
        IoTReadingRequest r2 = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("500.00"), t2
        );
        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedKgCo2", is(0.0147)));

        List<EmissionReading> readings = emissionReadingRepository.findAll();
        assertThat(readings).hasSize(2);
        assertThat(readings.get(1).getEstimatedKgCo2()).isEqualByComparingTo(new BigDecimal("0.014700"));
    }

    // =========================================================================
    // 4. Validation Tests
    // =========================================================================

    @Test
    @DisplayName("20. Out-of-range CO2 produces INVALID reading and does not update lastSeenAt")
    void outOfRangeCo2_producesInvalidReading_doesNotUpdateLastSeenAt() throws Exception {
        Instant beforeTest = activeDevice.getLastSeenAt();
        Instant timestamp = Instant.now().minusSeconds(10);

        // CO2 = 15,000 (exceeds max 10,000)
        IoTReadingRequest request = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("15000.00"), timestamp
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validationStatus", is("INVALID")))
                .andExpect(jsonPath("$.estimatedKgCo2", is(0.0)));

        EmissionReading saved = emissionReadingRepository.findAll().get(0);
        assertThat(saved.getValidationStatus()).isEqualTo(ValidationStatus.INVALID);
        assertThat(saved.getEstimatedKgCo2()).isEqualByComparingTo(BigDecimal.ZERO);

        IoTDevice deviceAfter = ioTDeviceRepository.findByDeviceId(DEVICE_ID).orElseThrow();
        assertThat(deviceAfter.getLastSeenAt()).isEqualTo(beforeTest);
    }

    @Test
    @DisplayName("21. Malformed/missing timestamp returns 400 Bad Request")
    void malformedTimestamp_returns400() throws Exception {
        Map<String, Object> payload = Map.of(
                "deviceId", DEVICE_ID,
                "deviceSecret", RAW_SECRET,
                "co2Ppm", 450.25
                // missing timestamp
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    @DisplayName("22. Future timestamp beyond skew tolerance returns 400")
    void futureTimestamp_returns400() throws Exception {
        Instant farFuture = Instant.now().plusSeconds(300); // 5 min in future
        IoTReadingRequest request = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("450.25"), farFuture
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    @DisplayName("23. Severe timestamp chronological anomaly returns INVALID")
    void chronologicalAnomaly_returnsInvalid() throws Exception {
        Instant t1 = Instant.now().minusSeconds(30);
        Instant tEarlier = Instant.now().minusSeconds(90);

        // Reading 1: at t1
        IoTReadingRequest r1 = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("450.00"), t1
        );
        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r1)))
                .andExpect(status().isOk());

        // Reading 2: at tEarlier (out of chronological order)
        IoTReadingRequest r2 = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("450.00"), tEarlier
        );
        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validationStatus", is("INVALID")));
    }

    @Test
    @DisplayName("24. Suspicious deterministic anomaly: jump returns SUSPICIOUS and 0 emissions")
    void suddenJump_returnsSuspicious() throws Exception {
        Instant t1 = Instant.now().minusSeconds(60);
        Instant t2 = Instant.now().minusSeconds(30);

        // Reading 1: 400 ppm
        IoTReadingRequest r1 = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("400.00"), t1
        );
        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r1)))
                .andExpect(status().isOk());

        // Reading 2: 2500 ppm (jump = 2100 > max 1000)
        IoTReadingRequest r2 = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("2500.00"), t2
        );
        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validationStatus", is("SUSPICIOUS")))
                .andExpect(jsonPath("$.estimatedKgCo2", is(0.0)));

        List<EmissionReading> readings = emissionReadingRepository.findAll();
        assertThat(readings).hasSize(2);
        assertThat(readings.get(1).getValidationStatus()).isEqualTo(ValidationStatus.SUSPICIOUS);
        assertThat(readings.get(1).getEstimatedKgCo2()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    // =========================================================================
    // 5. Duplicate / Replay Protection Tests
    // =========================================================================

    @Test
    @DisplayName("25. Same device + timestamp cannot create duplicate reading")
    void duplicateTimestamp_doesNotCreateSecondReading() throws Exception {
        Instant timestamp = Instant.now().minusSeconds(20).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        IoTReadingRequest request = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("450.25"), timestamp
        );

        // First attempt
        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validationStatus", is("VALID")));

        // Duplicate replay attempt
        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validationStatus", is("DUPLICATE")));

        // Only 1 record in database
        List<EmissionReading> readings = emissionReadingRepository.findAll();
        assertThat(readings).hasSize(1);
    }

    @Test
    @DisplayName("26. Duplicate does not double-count emissions")
    void duplicate_doesNotDoubleCountEmissions() throws Exception {
        Instant t1 = Instant.now().minusSeconds(60).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        Instant t2 = Instant.now().minusSeconds(30).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);

        IoTReadingRequest r1 = new IoTReadingRequest(DEVICE_ID, RAW_SECRET, new BigDecimal("500.00"), t1);
        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r1)))
                .andExpect(status().isOk());

        IoTReadingRequest r2 = new IoTReadingRequest(DEVICE_ID, RAW_SECRET, new BigDecimal("500.00"), t2);
        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedKgCo2", is(0.0147)));

        // Replay r2
        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validationStatus", is("DUPLICATE")))
                .andExpect(jsonPath("$.estimatedKgCo2", is(0.0)));

        List<EmissionReading> readings = emissionReadingRepository.findAll();
        assertThat(readings).hasSize(2);
    }

    @Test
    @DisplayName("27. Duplicate does not update lastSeenAt")
    void duplicate_doesNotUpdateLastSeenAt() throws Exception {
        Instant t1 = Instant.now().minusSeconds(60).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        IoTReadingRequest r1 = new IoTReadingRequest(DEVICE_ID, RAW_SECRET, new BigDecimal("500.00"), t1);

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r1)))
                .andExpect(status().isOk());

        IoTDevice deviceAfterFirst = ioTDeviceRepository.findByDeviceId(DEVICE_ID).orElseThrow();
        Instant lastSeenFirst = deviceAfterFirst.getLastSeenAt();
        assertThat(lastSeenFirst).isEqualTo(t1);

        // Replay r1
        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validationStatus", is("DUPLICATE")));

        IoTDevice deviceAfterDuplicate = ioTDeviceRepository.findByDeviceId(DEVICE_ID).orElseThrow();
        assertThat(deviceAfterDuplicate.getLastSeenAt()).isEqualTo(lastSeenFirst);
    }

    // =========================================================================
    // 6. Device Health (lastSeenAt) Tests
    // =========================================================================

    @Test
    @DisplayName("28. Accepted valid reading updates lastSeenAt")
    void acceptedValidReading_updatesLastSeenAt() throws Exception {
        Instant t1 = Instant.now().minusSeconds(10).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        IoTReadingRequest request = new IoTReadingRequest(DEVICE_ID, RAW_SECRET, new BigDecimal("450.25"), t1);

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        IoTDevice device = ioTDeviceRepository.findByDeviceId(DEVICE_ID).orElseThrow();
        assertThat(device.getLastSeenAt()).isEqualTo(t1);
    }

    @Test
    @DisplayName("29. Invalid reading does not update lastSeenAt")
    void invalidReading_doesNotUpdateLastSeenAt() throws Exception {
        Instant initialLastSeen = activeDevice.getLastSeenAt();
        Instant timestamp = Instant.now().minusSeconds(10);

        // Out-of-bounds CO2
        IoTReadingRequest request = new IoTReadingRequest(
                DEVICE_ID, RAW_SECRET, new BigDecimal("100.00"), timestamp
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validationStatus", is("INVALID")));

        IoTDevice device = ioTDeviceRepository.findByDeviceId(DEVICE_ID).orElseThrow();
        assertThat(device.getLastSeenAt()).isEqualTo(initialLastSeen);
    }

    @Test
    @DisplayName("31. Authentication failure does not update lastSeenAt")
    void authFailure_doesNotUpdateLastSeenAt() throws Exception {
        Instant initialLastSeen = activeDevice.getLastSeenAt();

        IoTReadingRequest request = new IoTReadingRequest(
                DEVICE_ID, "WrongSecret!", new BigDecimal("450.25"), Instant.now()
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());

        IoTDevice device = ioTDeviceRepository.findByDeviceId(DEVICE_ID).orElseThrow();
        assertThat(device.getLastSeenAt()).isEqualTo(initialLastSeen);
    }

    // =========================================================================
    // 7. Security Separation Tests
    // =========================================================================

    @Test
    @DisplayName("32. Human JWT cannot authenticate as IoT device")
    void humanJwt_cannotAuthenticateAsIoTDevice() throws Exception {
        String token = jwtService.generateToken(companyUser);

        // Request has human JWT Bearer header, but NO device credentials in body
        Map<String, Object> bodyWithoutDeviceCredentials = Map.of(
                "co2Ppm", 450.25,
                "timestamp", Instant.now().toString()
        );

        mockMvc.perform(post("/api/iot/readings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bodyWithoutDeviceCredentials)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }

    @Test
    @DisplayName("33. Missing IoT credentials returns 401")
    void missingIoTCredentials_returns401() throws Exception {
        Map<String, Object> body = Map.of(
                "co2Ppm", 450.25,
                "timestamp", Instant.now().toString()
        );

        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.message", is("Invalid device credentials")));
    }

    @Test
    @DisplayName("34. /api/iot/readings is not publicly accessible without credentials")
    void iotEndpoint_notPubliclyAccessibleWithoutCredentials() throws Exception {
        // GET on /api/iot/readings without auth
        mockMvc.perform(get("/api/iot/readings"))
                .andExpect(status().isUnauthorized());

        // POST without payload/credentials
        mockMvc.perform(post("/api/iot/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }
}
