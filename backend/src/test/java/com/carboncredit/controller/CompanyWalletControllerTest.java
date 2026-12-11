package com.carboncredit.controller;

import com.carboncredit.dto.WalletVerificationRequest;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.entity.enums.UserRole;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.UserRepository;
import com.carboncredit.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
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
import org.web3j.crypto.ECKeyPair;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CompanyWalletControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    private Company companyA;
    private Company companyB;
    private User userA;
    private User userB;
    private User adminUser;
    private String companyAToken;
    private String companyBToken;
    private String adminToken;

    private ECKeyPair keyPairA;
    private String walletAddressA;

    @BeforeEach
    void setUp() throws Exception {
        keyPairA = Keys.createEcKeyPair();
        walletAddressA = Keys.toChecksumAddress("0x" + Keys.getAddress(keyPairA));

        // Company A
        companyA = new Company();
        companyA.setName("Solaris Clean Energy");
        companyA.setRegistrationNumber("REG-SOLARIS-01");
        companyA.setStatus(CompanyStatus.ACTIVE);
        companyA.setContactEmail("ops@solaris.com");
        companyA = companyRepository.saveAndFlush(companyA);

        userA = new User();
        userA.setName("Alice Solaris");
        userA.setEmail("alice@solaris.com");
        userA.setPasswordHash(passwordEncoder.encode("Password123!"));
        userA.setRole(UserRole.COMPANY);
        userA.setCompany(companyA);
        userA.setEnabled(true);
        userA = userRepository.saveAndFlush(userA);
        companyAToken = jwtService.generateToken(userA);

        // Company B
        companyB = new Company();
        companyB.setName("Terra Capture Corp");
        companyB.setRegistrationNumber("REG-TERRA-02");
        companyB.setStatus(CompanyStatus.ACTIVE);
        companyB.setContactEmail("info@terra.com");
        companyB = companyRepository.saveAndFlush(companyB);

        userB = new User();
        userB.setName("Bob Terra");
        userB.setEmail("bob@terra.com");
        userB.setPasswordHash(passwordEncoder.encode("Password123!"));
        userB.setRole(UserRole.COMPANY);
        userB.setCompany(companyB);
        userB.setEnabled(true);
        userB = userRepository.saveAndFlush(userB);
        companyBToken = jwtService.generateToken(userB);

        // Admin User
        adminUser = new User();
        adminUser.setName("Platform Super Admin");
        adminUser.setEmail("admin-wallet@platform.com");
        adminUser.setPasswordHash(passwordEncoder.encode("Password123!"));
        adminUser.setRole(UserRole.ADMIN);
        adminUser.setEnabled(true);
        adminUser = userRepository.saveAndFlush(adminUser);
        adminToken = jwtService.generateToken(adminUser);
    }

    private String signMessage(String message, ECKeyPair keyPair) {
        Sign.SignatureData sigData = Sign.signPrefixedMessage(message.getBytes(StandardCharsets.UTF_8), keyPair);
        ByteBuffer bb = ByteBuffer.allocate(65);
        bb.put(sigData.getR());
        bb.put(sigData.getS());
        bb.put(sigData.getV());
        return Numeric.toHexString(bb.array());
    }

    @Test
    @DisplayName("POST /api/company/wallet/challenge creates a valid single-use nonce for authenticated company")
    void testRequestChallenge_Success() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/company/wallet/challenge")
                        .header("Authorization", "Bearer " + companyAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.challenge").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.message", containsString("Company: " + companyA.getId())))
                .andReturn();

        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        String challenge = root.get("challenge").asText();

        Company reloaded = companyRepository.findById(companyA.getId()).orElseThrow();
        assertEquals(challenge, reloaded.getWalletVerificationNonce());
        assertNotNull(reloaded.getWalletVerificationExpiresAt());
    }

    @Test
    @DisplayName("POST /api/company/wallet/verify successfully verifies signature and clears challenge")
    void testVerifyWallet_Success() throws Exception {
        // 1. Request challenge
        MvcResult challengeResult = mockMvc.perform(post("/api/company/wallet/challenge")
                        .header("Authorization", "Bearer " + companyAToken))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode challengeNode = objectMapper.readTree(challengeResult.getResponse().getContentAsString());
        String messageToSign = challengeNode.get("message").asText();

        // 2. Sign message with keyPairA
        String signature = signMessage(messageToSign, keyPairA);

        // 3. Submit verification
        WalletVerificationRequest request = new WalletVerificationRequest(walletAddressA, signature);

        mockMvc.perform(post("/api/company/wallet/verify")
                        .header("Authorization", "Bearer " + companyAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyId").value(companyA.getId()))
                .andExpect(jsonPath("$.companyName").value("Solaris Clean Energy"))
                .andExpect(jsonPath("$.walletAddress").value(walletAddressA))
                .andExpect(jsonPath("$.walletVerified").value(true));

        // 4. Verify entity state in DB
        Company reloaded = companyRepository.findById(companyA.getId()).orElseThrow();
        assertEquals(walletAddressA, reloaded.getWalletAddress());
        assertNull(reloaded.getWalletVerificationNonce());
        assertNull(reloaded.getWalletVerificationExpiresAt());
    }

    @Test
    @DisplayName("POST /api/company/wallet/verify rejects mismatched wallet address")
    void testVerifyWallet_WrongClaimedAddress_Fails() throws Exception {
        MvcResult challengeResult = mockMvc.perform(post("/api/company/wallet/challenge")
                        .header("Authorization", "Bearer " + companyAToken))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode challengeNode = objectMapper.readTree(challengeResult.getResponse().getContentAsString());
        String messageToSign = challengeNode.get("message").asText();

        String signature = signMessage(messageToSign, keyPairA);

        // Claim a different address than keyPairA
        ECKeyPair otherKey = Keys.createEcKeyPair();
        String claimedOtherAddress = Keys.toChecksumAddress("0x" + Keys.getAddress(otherKey));

        WalletVerificationRequest request = new WalletVerificationRequest(claimedOtherAddress, signature);

        mockMvc.perform(post("/api/company/wallet/verify")
                        .header("Authorization", "Bearer " + companyAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("does not match")));
    }

    @Test
    @DisplayName("POST /api/company/wallet/verify rejects expired challenge")
    void testVerifyWallet_ExpiredChallenge_Fails() throws Exception {
        companyA.setWalletVerificationNonce("stale-nonce-123");
        companyA.setWalletVerificationExpiresAt(Instant.now().minusSeconds(30));
        companyRepository.saveAndFlush(companyA);

        String signature = "0x" + "aa".repeat(65);
        WalletVerificationRequest request = new WalletVerificationRequest(walletAddressA, signature);

        mockMvc.perform(post("/api/company/wallet/verify")
                        .header("Authorization", "Bearer " + companyAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("expired")));
    }

    @Test
    @DisplayName("POST /api/company/wallet/verify rejects when challenge is reused (single use)")
    void testVerifyWallet_ReusedChallenge_Fails() throws Exception {
        // 1. First challenge & verification
        MvcResult challengeResult = mockMvc.perform(post("/api/company/wallet/challenge")
                        .header("Authorization", "Bearer " + companyAToken))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode challengeNode = objectMapper.readTree(challengeResult.getResponse().getContentAsString());
        String messageToSign = challengeNode.get("message").asText();
        String signature = signMessage(messageToSign, keyPairA);

        WalletVerificationRequest request = new WalletVerificationRequest(walletAddressA, signature);

        mockMvc.perform(post("/api/company/wallet/verify")
                        .header("Authorization", "Bearer " + companyAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        // 2. Second verification with same signature must fail because nonce is now cleared
        mockMvc.perform(post("/api/company/wallet/verify")
                        .header("Authorization", "Bearer " + companyAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("No active wallet verification challenge")));
    }

    @Test
    @DisplayName("Company cannot verify another company's challenge")
    void testVerifyWallet_CannotVerifyOtherCompanyChallenge() throws Exception {
        // 1. Company A requests challenge
        MvcResult challengeResult = mockMvc.perform(post("/api/company/wallet/challenge")
                        .header("Authorization", "Bearer " + companyAToken))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode challengeNode = objectMapper.readTree(challengeResult.getResponse().getContentAsString());
        String messageCompanyA = challengeNode.get("message").asText();

        // Sign message containing Company A's ID
        String signature = signMessage(messageCompanyA, keyPairA);

        // 2. Company B tries to submit this verification
        WalletVerificationRequest request = new WalletVerificationRequest(walletAddressA, signature);

        // Company B has NO active challenge, so it must fail
        mockMvc.perform(post("/api/company/wallet/verify")
                        .header("Authorization", "Bearer " + companyBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("No active wallet verification challenge")));
    }

    @Test
    @DisplayName("GET /api/company/wallet and /api/company/profile return safe wallet info")
    void testGetWalletAndProfile_SafeInformation() throws Exception {
        companyA.setWalletAddress(walletAddressA);
        companyRepository.saveAndFlush(companyA);

        mockMvc.perform(get("/api/company/wallet")
                        .header("Authorization", "Bearer " + companyAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyId").value(companyA.getId()))
                .andExpect(jsonPath("$.walletAddress").value(walletAddressA))
                .andExpect(jsonPath("$.walletVerified").value(true))
                .andExpect(jsonPath("$.walletVerificationNonce").doesNotExist())
                .andExpect(jsonPath("$.walletVerificationExpiresAt").doesNotExist());

        mockMvc.perform(get("/api/company/profile")
                        .header("Authorization", "Bearer " + companyAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyId").value(companyA.getId()))
                .andExpect(jsonPath("$.walletAddress").value(walletAddressA))
                .andExpect(jsonPath("$.walletVerified").value(true));
    }

    @Test
    @DisplayName("Security RBAC: Unauthenticated requests return 401 Unauthorized")
    void testUnauthenticated_Returns401() throws Exception {
        mockMvc.perform(post("/api/company/wallet/challenge"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/company/wallet"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Security RBAC: Admin role cannot access company wallet endpoints (403 Forbidden)")
    void testAdminRole_CannotAccessCompanyWallet_Returns403() throws Exception {
        mockMvc.perform(post("/api/company/wallet/challenge")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/company/wallet")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }
}
