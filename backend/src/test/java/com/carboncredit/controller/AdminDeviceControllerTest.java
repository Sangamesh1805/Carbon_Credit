package com.carboncredit.controller;

import com.carboncredit.dto.AdminDeviceRequest;
import com.carboncredit.dto.AdminDeviceStatusRequest;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.IoTDevice;
import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.entity.enums.IoTDeviceStatus;
import com.carboncredit.entity.enums.UserRole;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.IoTDeviceRepository;
import com.carboncredit.repository.UserRepository;
import com.carboncredit.security.JwtService;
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
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminDeviceControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private IoTDeviceRepository deviceRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    private User adminUser;
    private String adminToken;
    private Company testCompany;
    private IoTDevice existingDevice;

    @BeforeEach
    void setUp() {
        testCompany = new Company();
        testCompany.setName("Factory Solutions");
        testCompany.setRegistrationNumber("REG-FACT-001");
        testCompany.setStatus(CompanyStatus.ACTIVE);
        testCompany = companyRepository.saveAndFlush(testCompany);

        adminUser = new User();
        adminUser.setName("Device Administrator");
        adminUser.setEmail("dev-admin@platform.com");
        adminUser.setPasswordHash(passwordEncoder.encode("Pass1234!"));
        adminUser.setRole(UserRole.ADMIN);
        adminUser.setEnabled(true);
        adminUser = userRepository.saveAndFlush(adminUser);
        adminToken = jwtService.generateToken(adminUser);

        existingDevice = new IoTDevice();
        existingDevice.setDeviceId("DEV-EXISTING-01");
        existingDevice.setCompany(testCompany);
        existingDevice.setDeviceSecretHash(passwordEncoder.encode("existingSecret123"));
        existingDevice.setFlowRate(new BigDecimal("2.50"));
        existingDevice.setStatus(IoTDeviceStatus.ACTIVE);
        existingDevice = deviceRepository.saveAndFlush(existingDevice);
    }

    @Test
    @DisplayName("GET /api/admin/devices returns 200 with list of devices")
    void testGetDevices_Success() throws Exception {
        mockMvc.perform(get("/api/admin/devices")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.content[0].deviceId").value("DEV-EXISTING-01"));
    }

    @Test
    @DisplayName("POST /api/admin/devices provisions device and returns raw secret once with warning")
    void testProvisionDevice_Success() throws Exception {
        AdminDeviceRequest req = new AdminDeviceRequest();
        req.setDeviceId("DEV-NEW-99");
        req.setCompanyId(testCompany.getId());
        req.setFlowRate(new BigDecimal("3.75"));

        mockMvc.perform(post("/api/admin/devices")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.device.deviceId").value("DEV-NEW-99"))
                .andExpect(jsonPath("$.rawDeviceSecret", notNullValue()))
                .andExpect(jsonPath("$.warning", containsString("secret")));
    }

    @Test
    @DisplayName("POST /api/admin/devices rejects duplicate deviceId with 409 Conflict")
    void testProvisionDevice_Duplicate_Conflict() throws Exception {
        AdminDeviceRequest req = new AdminDeviceRequest();
        req.setDeviceId("DEV-EXISTING-01");
        req.setCompanyId(testCompany.getId());
        req.setFlowRate(new BigDecimal("1.00"));

        mockMvc.perform(post("/api/admin/devices")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("PATCH /api/admin/devices/{id}/status changes device status")
    void testUpdateDeviceStatus_Success() throws Exception {
        AdminDeviceStatusRequest req = new AdminDeviceStatusRequest();
        req.setStatus(IoTDeviceStatus.DECOMMISSIONED);

        mockMvc.perform(patch("/api/admin/devices/" + existingDevice.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECOMMISSIONED"));
    }
}
