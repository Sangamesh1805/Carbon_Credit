package com.carboncredit.controller;

import com.carboncredit.dto.AdminUserRequest;
import com.carboncredit.dto.AdminUserStatusRequest;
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

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminUserControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    private User adminUser;
    private String adminToken;
    private Company testCompany;
    private User testCompanyUser;

    @BeforeEach
    void setUp() {
        testCompany = new Company();
        testCompany.setName("Wind Turbines Co");
        testCompany.setRegistrationNumber("REG-WIND-001");
        testCompany.setIndustryType("Wind");
        testCompany.setStatus(CompanyStatus.ACTIVE);
        testCompany = companyRepository.saveAndFlush(testCompany);

        adminUser = new User();
        adminUser.setName("Root Administrator");
        adminUser.setEmail("root-admin-user@platform.com");
        adminUser.setPasswordHash(passwordEncoder.encode("SecretPass123!"));
        adminUser.setRole(UserRole.ADMIN);
        adminUser.setEnabled(true);
        adminUser = userRepository.saveAndFlush(adminUser);
        adminToken = jwtService.generateToken(adminUser);

        testCompanyUser = new User();
        testCompanyUser.setName("Existing User");
        testCompanyUser.setEmail("existing@wind.com");
        testCompanyUser.setPasswordHash(passwordEncoder.encode("SecretPass123!"));
        testCompanyUser.setRole(UserRole.COMPANY);
        testCompanyUser.setCompany(testCompany);
        testCompanyUser.setEnabled(true);
        testCompanyUser = userRepository.saveAndFlush(testCompanyUser);
    }

    @Test
    @DisplayName("GET /api/admin/companies/{companyId}/users returns 200 with company users")
    void testGetCompanyUsers_Success() throws Exception {
        mockMvc.perform(get("/api/admin/companies/" + testCompany.getId() + "/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.content[0].email").value("existing@wind.com"))
                .andExpect(jsonPath("$.content[0].role").value("COMPANY"));
    }

    @Test
    @DisplayName("POST /api/admin/companies/{companyId}/users enforces COMPANY role and creates user")
    void testCreateCompanyUser_Success() throws Exception {
        AdminUserRequest req = new AdminUserRequest();
        req.setName("New Engineer");
        req.setEmail("engineer@wind.com");
        req.setPassword("ValidPassword123!");

        mockMvc.perform(post("/api/admin/companies/" + testCompany.getId() + "/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.email").value("engineer@wind.com"))
                .andExpect(jsonPath("$.role").value("COMPANY"))
                .andExpect(jsonPath("$.companyId").value(testCompany.getId()))
                .andExpect(jsonPath("$.enabled").value(true));
    }

    @Test
    @DisplayName("POST /api/admin/companies/{companyId}/users rejects duplicate email with 409 Conflict")
    void testCreateCompanyUser_DuplicateEmail_Conflict() throws Exception {
        AdminUserRequest req = new AdminUserRequest();
        req.setName("Duplicate User");
        req.setEmail("existing@wind.com");
        req.setPassword("ValidPassword123!");

        mockMvc.perform(post("/api/admin/companies/" + testCompany.getId() + "/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("PATCH /api/admin/companies/{companyId}/users/{userId}/status enables/disables user")
    void testUpdateUserStatus_Success() throws Exception {
        AdminUserStatusRequest req = new AdminUserStatusRequest();
        req.setEnabled(false);

        mockMvc.perform(patch("/api/admin/companies/" + testCompany.getId() + "/users/" + testCompanyUser.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
    }
}
