package com.carboncredit.controller;

import com.carboncredit.dto.CreateListingConfirmRequest;
import com.carboncredit.dto.MarketplaceActionRequest;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.MarketplaceListing;
import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.entity.enums.MarketplaceListingStatus;
import com.carboncredit.entity.enums.UserRole;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.MarketplaceListingRepository;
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
import java.time.Instant;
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
class CompanyMarketplaceControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private MarketplaceListingRepository listingRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    private Company companyA;
    private Company companyB;
    private User userA;
    private User adminUser;
    private String tokenA;
    private String adminToken;

    @BeforeEach
    void setUp() {
        companyA = new Company();
        companyA.setName("Alpha Solar Energy");
        companyA.setRegistrationNumber("REG-ALPHA-01");
        companyA.setStatus(CompanyStatus.ACTIVE);
        companyA.setContactEmail("alpha@solar.com");
        companyA.setWalletAddress("0x70997970C51812dc3A010C7d01b50e0d17dc79C8");
        companyA = companyRepository.saveAndFlush(companyA);

        companyB = new Company();
        companyB.setName("Beta Wind Energy");
        companyB.setRegistrationNumber("REG-BETA-02");
        companyB.setStatus(CompanyStatus.ACTIVE);
        companyB.setContactEmail("beta@wind.com");
        companyB.setWalletAddress("0x3C44CdDdB6a900fa2b585dd299e03d12FA4293BC");
        companyB = companyRepository.saveAndFlush(companyB);

        userA = new User();
        userA.setName("Alice Trader");
        userA.setEmail("alice@alpha.com");
        userA.setPasswordHash(passwordEncoder.encode("Password123!"));
        userA.setRole(UserRole.COMPANY);
        userA.setCompany(companyA);
        userA.setEnabled(true);
        userA = userRepository.saveAndFlush(userA);
        tokenA = jwtService.generateToken(userA);

        adminUser = new User();
        adminUser.setName("Admin Root");
        adminUser.setEmail("admin@platform.com");
        adminUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        adminUser.setRole(UserRole.ADMIN);
        adminUser.setEnabled(true);
        adminUser = userRepository.saveAndFlush(adminUser);
        adminToken = jwtService.generateToken(adminUser);
    }

    @Test
    @DisplayName("GET /api/company/marketplace: successfully returns paginated active peer listings")
    void testBrowseMarketplace_Success() throws Exception {
        // Create an active listing owned by peer Company B
        MarketplaceListing listingB = new MarketplaceListing();
        listingB.setCompany(companyB);
        listingB.setBlockchainListingId(101L);
        listingB.setQuantity(50L);
        listingB.setRemainingQuantity(50L);
        listingB.setPricePerCredit(new BigDecimal("0.05000000"));
        listingB.setPricePerCreditWei("50000000000000000");
        listingB.setExpiration(Instant.now().plus(7, ChronoUnit.DAYS));
        listingB.setStatus(MarketplaceListingStatus.ACTIVE);
        listingRepository.saveAndFlush(listingB);

        // Create an active listing owned by Company A (own listing)
        MarketplaceListing listingA = new MarketplaceListing();
        listingA.setCompany(companyA);
        listingA.setBlockchainListingId(102L);
        listingA.setQuantity(30L);
        listingA.setRemainingQuantity(30L);
        listingA.setPricePerCredit(new BigDecimal("0.04000000"));
        listingA.setPricePerCreditWei("40000000000000000");
        listingA.setExpiration(Instant.now().plus(7, ChronoUnit.DAYS));
        listingA.setStatus(MarketplaceListingStatus.ACTIVE);
        listingRepository.saveAndFlush(listingA);

        mockMvc.perform(get("/api/company/marketplace")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].blockchainListingId").value(101))
                .andExpect(jsonPath("$.content[0].companyName").value("Beta Wind Energy"))
                .andExpect(jsonPath("$.content[0].ownListing").value(false))
                .andExpect(jsonPath("$.content[0].pricePerCreditWei").value("50000000000000000"));
    }

    @Test
    @DisplayName("GET /api/company/marketplace/listings: returns current company's own listings")
    void testGetMyListings_Success() throws Exception {
        MarketplaceListing listingA = new MarketplaceListing();
        listingA.setCompany(companyA);
        listingA.setBlockchainListingId(102L);
        listingA.setQuantity(30L);
        listingA.setRemainingQuantity(30L);
        listingA.setPricePerCredit(new BigDecimal("0.04000000"));
        listingA.setPricePerCreditWei("40000000000000000");
        listingA.setExpiration(Instant.now().plus(7, ChronoUnit.DAYS));
        listingA.setStatus(MarketplaceListingStatus.ACTIVE);
        listingRepository.saveAndFlush(listingA);

        mockMvc.perform(get("/api/company/marketplace/listings")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].blockchainListingId").value(102))
                .andExpect(jsonPath("$.content[0].ownListing").value(true));
    }

    @Test
    @DisplayName("GET /api/company/marketplace: rejects unauthenticated requests")
    void testBrowseMarketplace_Unauthenticated() throws Exception {
        mockMvc.perform(get("/api/company/marketplace")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/company/marketplace: rejects ADMIN role (COMPANY only)")
    void testBrowseMarketplace_AdminForbidden() throws Exception {
        mockMvc.perform(get("/api/company/marketplace")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/company/marketplace/listings: validates transaction hash format")
    void testCreateListing_Validation() throws Exception {
        CreateListingConfirmRequest req = new CreateListingConfirmRequest("invalid-hash");

        mockMvc.perform(post("/api/company/marketplace/listings")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }
}
