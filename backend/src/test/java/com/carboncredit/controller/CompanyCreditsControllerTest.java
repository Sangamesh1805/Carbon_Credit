package com.carboncredit.controller;

import com.carboncredit.dto.CreditRetireRequest;
import com.carboncredit.dto.CreditTransferRequest;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CompanyCreditsControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    private Company company;
    private User companyUser;
    private User adminUser;
    private String companyToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        company = new Company();
        company.setName("Eco Credits Global");
        company.setRegistrationNumber("REG-CREDITS-01");
        company.setStatus(CompanyStatus.ACTIVE);
        company.setContactEmail("credits@ecoglobal.com");
        company.setWalletAddress("0x70997970C51812dc3A010C7d01b50e0d17dc79C8");
        company = companyRepository.saveAndFlush(company);

        companyUser = new User();
        companyUser.setName("Eco Officer");
        companyUser.setEmail("officer@ecoglobal.com");
        companyUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        companyUser.setRole(UserRole.COMPANY);
        companyUser.setCompany(company);
        companyUser.setEnabled(true);
        companyUser = userRepository.saveAndFlush(companyUser);
        companyToken = jwtService.generateToken(companyUser);

        adminUser = new User();
        adminUser.setName("Platform Admin");
        adminUser.setEmail("admin-credits@platform.com");
        adminUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        adminUser.setRole(UserRole.ADMIN);
        adminUser.setEnabled(true);
        adminUser = userRepository.saveAndFlush(adminUser);
        adminToken = jwtService.generateToken(adminUser);
    }

    @Test
    @DisplayName("GET /api/company/credits returns 200 with credit overview for authenticated company")
    void testGetCompanyCredits_Success() throws Exception {
        mockMvc.perform(get("/api/company/credits")
                        .header("Authorization", "Bearer " + companyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").isNumber())
                .andExpect(jsonPath("$.escrowedBalance").value(0))
                .andExpect(jsonPath("$.totalEarned").isNumber())
                .andExpect(jsonPath("$.totalPurchased").value(0))
                .andExpect(jsonPath("$.totalSold").value(0))
                .andExpect(jsonPath("$.totalTransferred").isNumber())
                .andExpect(jsonPath("$.totalRetired").isNumber())
                .andExpect(jsonPath("$.walletAddress").value("0x70997970C51812dc3A010C7d01b50e0d17dc79C8"))
                .andExpect(jsonPath("$.walletVerified").value(true));
    }

    @Test
    @DisplayName("GET /api/company/credits/transactions returns 200 with paginated transactions")
    void testGetTransactions_Success() throws Exception {
        mockMvc.perform(get("/api/company/credits/transactions?page=0&size=10")
                        .header("Authorization", "Bearer " + companyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.pageable").exists());
    }

    @Test
    @DisplayName("POST /api/company/credits/transfer validates input constraints (amount > 0, valid wallet, txHash)")
    void testTransferCredits_ValidationErrors() throws Exception {
        // Test invalid amount (0)
        CreditTransferRequest badAmount = new CreditTransferRequest();
        badAmount.setRecipientWallet("0x3C44CdDdB6a900fa2b585dd299e03d12FA4293BC");
        badAmount.setAmount(0L);
        badAmount.setTxHash("0x1234");

        mockMvc.perform(post("/api/company/credits/transfer")
                        .header("Authorization", "Bearer " + companyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badAmount)))
                .andExpect(status().isBadRequest());

        // Test invalid wallet format
        CreditTransferRequest badWallet = new CreditTransferRequest();
        badWallet.setRecipientWallet("not-a-wallet");
        badWallet.setAmount(5L);
        badWallet.setTxHash("0x1234");

        mockMvc.perform(post("/api/company/credits/transfer")
                        .header("Authorization", "Bearer " + companyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badWallet)))
                .andExpect(status().isBadRequest());

        // Test blank txHash
        CreditTransferRequest blankHash = new CreditTransferRequest();
        blankHash.setRecipientWallet("0x3C44CdDdB6a900fa2b585dd299e03d12FA4293BC");
        blankHash.setAmount(5L);
        blankHash.setTxHash("   ");

        mockMvc.perform(post("/api/company/credits/transfer")
                        .header("Authorization", "Bearer " + companyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blankHash)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/company/credits/retire validates input constraints (amount > 0, non-blank txHash)")
    void testRetireCredits_ValidationErrors() throws Exception {
        CreditRetireRequest badRequest = new CreditRetireRequest();
        badRequest.setAmount(-1L);
        badRequest.setTxHash("");

        mockMvc.perform(post("/api/company/credits/retire")
                        .header("Authorization", "Bearer " + companyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Security RBAC: Unauthenticated requests return 401 Unauthorized")
    void testUnauthenticated_Returns401() throws Exception {
        mockMvc.perform(get("/api/company/credits"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/company/credits/transactions"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/company/credits/transfer"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/company/credits/retire"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Security RBAC: Admin role cannot access company credit endpoints (403 Forbidden)")
    void testAdminRole_CannotAccessCompanyCredits_Returns403() throws Exception {
        mockMvc.perform(get("/api/company/credits")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/company/credits/transactions")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/company/credits/transfer")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/company/credits/retire")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }
}
