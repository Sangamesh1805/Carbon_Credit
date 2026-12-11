package com.carboncredit.controller;

import com.carboncredit.dto.AdminCompanyRequest;
import com.carboncredit.dto.AdminCompanyStatusRequest;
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
class AdminCompanyControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    private User adminUser;
    private User companyUser;
    private String adminToken;
    private String companyToken;
    private Company testCompany;

    @BeforeEach
    void setUp() {
        testCompany = new Company();
        testCompany.setName("Acme Renewables");
        testCompany.setRegistrationNumber("REG-ACME-001");
        testCompany.setIndustryType("Energy");
        testCompany.setContactEmail("info@acme.com");
        testCompany.setStatus(CompanyStatus.ACTIVE);
        testCompany = companyRepository.saveAndFlush(testCompany);

        adminUser = new User();
        adminUser.setName("System Administrator");
        adminUser.setEmail("admin-comp-test@platform.com");
        adminUser.setPasswordHash(passwordEncoder.encode("Pass1234!"));
        adminUser.setRole(UserRole.ADMIN);
        adminUser.setEnabled(true);
        adminUser = userRepository.saveAndFlush(adminUser);
        adminToken = jwtService.generateToken(adminUser);

        companyUser = new User();
        companyUser.setName("Company User");
        companyUser.setEmail("comp-user-test@acme.com");
        companyUser.setPasswordHash(passwordEncoder.encode("Pass1234!"));
        companyUser.setRole(UserRole.COMPANY);
        companyUser.setCompany(testCompany);
        companyUser.setEnabled(true);
        companyUser = userRepository.saveAndFlush(companyUser);
        companyToken = jwtService.generateToken(companyUser);
    }

    @Test
    @DisplayName("GET /api/admin/companies as ADMIN returns 200 and list")
    void testGetCompanies_Admin_Success() throws Exception {
        mockMvc.perform(get("/api/admin/companies")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", notNullValue()))
                .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.content[0].name", notNullValue()));
    }

    @Test
    @DisplayName("GET /api/admin/companies as COMPANY user returns 403 Forbidden")
    void testGetCompanies_CompanyUser_Forbidden() throws Exception {
        mockMvc.perform(get("/api/admin/companies")
                        .header("Authorization", "Bearer " + companyToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/admin/companies creates company successfully")
    void testCreateCompany_Success() throws Exception {
        AdminCompanyRequest req = new AdminCompanyRequest();
        req.setName("SolarTech Industries");
        req.setRegistrationNumber("REG-SOLAR-002");
        req.setIndustryType("Solar");
        req.setContactEmail("contact@solartech.com");
        req.setStatus(CompanyStatus.ACTIVE);

        mockMvc.perform(post("/api/admin/companies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.name").value("SolarTech Industries"))
                .andExpect(jsonPath("$.registrationNumber").value("REG-SOLAR-002"));
    }

    @Test
    @DisplayName("POST /api/admin/companies with duplicate registration number returns 409 Conflict")
    void testCreateCompany_DuplicateRegNo_Conflict() throws Exception {
        AdminCompanyRequest req = new AdminCompanyRequest();
        req.setName("Duplicate Acme");
        req.setRegistrationNumber("REG-ACME-001");
        req.setIndustryType("Energy");
        req.setStatus(CompanyStatus.ACTIVE);

        mockMvc.perform(post("/api/admin/companies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("PATCH /api/admin/companies/{id}/status updates status")
    void testUpdateCompanyStatus_Success() throws Exception {
        AdminCompanyStatusRequest statusReq = new AdminCompanyStatusRequest();
        statusReq.setStatus(CompanyStatus.SUSPENDED);

        mockMvc.perform(patch("/api/admin/companies/" + testCompany.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));
    }
}
