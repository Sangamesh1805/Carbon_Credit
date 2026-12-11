package com.carboncredit.security;

import com.carboncredit.dto.LoginRequest;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.entity.enums.UserRole;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.UserRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthLoginTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String RAW_PASSWORD = "CorrectPassword123!";

    @BeforeEach
    void setUp() {
        Company company = new Company();
        company.setName("EcoCorp Solutions");
        company.setRegistrationNumber("ECO-99999");
        company.setContactEmail("contact@ecocorp.com");
        company.setIndustryType("Technology");
        company.setStatus(CompanyStatus.ACTIVE);
        company = companyRepository.save(company);

        // Active Company user
        User companyUser = new User();
        companyUser.setName("Alice Engineer");
        companyUser.setEmail("alice@ecocorp.com");
        companyUser.setPasswordHash(passwordEncoder.encode(RAW_PASSWORD));
        companyUser.setRole(UserRole.COMPANY);
        companyUser.setCompany(company);
        companyUser.setEnabled(true);
        userRepository.save(companyUser);

        // Active Admin user
        User adminUser = new User();
        adminUser.setName("Root Admin");
        adminUser.setEmail("admin@platform.com");
        adminUser.setPasswordHash(passwordEncoder.encode(RAW_PASSWORD));
        adminUser.setRole(UserRole.ADMIN);
        adminUser.setEnabled(true);
        userRepository.save(adminUser);

        // Disabled user
        User disabledUser = new User();
        disabledUser.setName("Inactive User");
        disabledUser.setEmail("disabled@ecocorp.com");
        disabledUser.setPasswordHash(passwordEncoder.encode(RAW_PASSWORD));
        disabledUser.setRole(UserRole.COMPANY);
        disabledUser.setCompany(company);
        disabledUser.setEnabled(false);
        userRepository.save(disabledUser);
    }

    @Test
    @DisplayName("4. Valid credentials return 200 and JWT")
    void validCredentials_return200AndJwt() throws Exception {
        LoginRequest request = new LoginRequest("alice@ecocorp.com", RAW_PASSWORD);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", not(emptyOrNullString())))
                .andExpect(jsonPath("$.tokenType", is("Bearer")))
                .andExpect(jsonPath("$.expiresIn", greaterThan(0)))
                .andExpect(jsonPath("$.user.email", is("alice@ecocorp.com")))
                .andExpect(jsonPath("$.user.name", is("Alice Engineer")))
                .andExpect(jsonPath("$.user.role", is("COMPANY")))
                .andExpect(jsonPath("$.user.companyId", notNullValue()))
                .andExpect(jsonPath("$.user.companyName", is("EcoCorp Solutions")));
    }

    @Test
    @DisplayName("5. Invalid password returns 401")
    void invalidPassword_returns401() throws Exception {
        LoginRequest request = new LoginRequest("alice@ecocorp.com", "WrongPassword999!");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.message", is("Invalid email or password")));
    }

    @Test
    @DisplayName("6. Unknown email returns 401")
    void unknownEmail_returns401() throws Exception {
        LoginRequest request = new LoginRequest("nonexistent@example.com", RAW_PASSWORD);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.message", is("Invalid email or password")));
    }

    @Test
    @DisplayName("7. Disabled user returns 401")
    void disabledUser_returns401() throws Exception {
        LoginRequest request = new LoginRequest("disabled@ecocorp.com", RAW_PASSWORD);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.message", is("Invalid email or password")));
    }

    @Test
    @DisplayName("8. Login response does not contain password or passwordHash")
    void loginResponse_doesNotContainPasswordOrPasswordHash() throws Exception {
        LoginRequest request = new LoginRequest("alice@ecocorp.com", RAW_PASSWORD);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andReturn();

        String responseString = result.getResponse().getContentAsString();
        assertThat(responseString).doesNotContain(RAW_PASSWORD);
        assertThat(responseString).doesNotContain("passwordHash");
        assertThat(responseString).doesNotContain("passwordResetTokenHash");
    }

    @Test
    @DisplayName("20. /api/auth/login remains public without Authorization header")
    void loginEndpoint_remainsPublic() throws Exception {
        LoginRequest request = new LoginRequest("admin@platform.com", RAW_PASSWORD);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()));
    }
}
