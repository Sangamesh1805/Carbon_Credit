package com.carboncredit.controller;

import com.carboncredit.config.SettlementProperties;
import com.carboncredit.dto.DemoSettlementRequest;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.entity.enums.UserRole;
import com.carboncredit.repository.CompanyRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminSettlementDemoTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private SettlementProperties settlementProperties;
    @Autowired private ObjectMapper objectMapper;

    private User adminUser;
    private String adminToken;
    private Company testCompany;

    @BeforeEach
    void setUp() {
        testCompany = new Company();
        testCompany.setName("Demo Settlement Co");
        testCompany.setRegistrationNumber("REG-DEMO-001");
        testCompany.setStatus(CompanyStatus.ACTIVE);
        testCompany = companyRepository.saveAndFlush(testCompany);

        adminUser = new User();
        adminUser.setName("Settlement Admin");
        adminUser.setEmail("set-admin@platform.com");
        adminUser.setPasswordHash(passwordEncoder.encode("SecretPass123!"));
        adminUser.setRole(UserRole.ADMIN);
        adminUser.setEnabled(true);
        adminUser = userRepository.saveAndFlush(adminUser);
        adminToken = jwtService.generateToken(adminUser);
    }

    @Test
    @DisplayName("POST /api/admin/settlements/demo rejects when settlement mode is NORMAL")
    void testDemoSettlement_RejectedInNormalMode() throws Exception {
        settlementProperties.setMode(SettlementProperties.Mode.NORMAL);

        DemoSettlementRequest req = new DemoSettlementRequest();
        req.setCompanyId(testCompany.getId());
        req.setYear(2026);
        req.setMonth(3);

        mockMvc.perform(post("/api/admin/settlements/demo")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }
}
