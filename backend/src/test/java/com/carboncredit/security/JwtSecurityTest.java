package com.carboncredit.security;

import com.carboncredit.entity.Company;
import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.entity.enums.UserRole;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class JwtSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User testUser;

    @BeforeEach
    void setUp() {
        Company company = new Company();
        company.setName("Veritas Carbon");
        company.setRegistrationNumber("VER-12345");
        company.setContactEmail("info@veritas.com");
        company.setIndustryType("Energy");
        company.setStatus(CompanyStatus.ACTIVE);
        company = companyRepository.save(company);

        User user = new User();
        user.setName("John Veritas");
        user.setEmail("john@veritas.com");
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setRole(UserRole.COMPANY);
        user.setCompany(company);
        user.setEnabled(true);
        testUser = userRepository.save(user);
    }

    @Test
    @DisplayName("9. Valid JWT authenticates the request to a protected endpoint")
    void validJwt_authenticatesRequest() throws Exception {
        String token = jwtService.generateToken(testUser);

        mockMvc.perform(get("/api/other-protected/ping")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("authenticated-access-granted")));
    }

    @Test
    @DisplayName("10. Expired JWT returns 401 Unauthorized")
    void expiredJwt_returns401() throws Exception {
        // Build a token that expired 5 seconds ago
        Map<String, Object> claims = Map.of(
                "userId", testUser.getId(),
                "email", testUser.getEmail(),
                "role", testUser.getRole().name()
        );
        String expiredToken = jwtService.buildToken(claims, testUser.getEmail(), -5000);

        mockMvc.perform(get("/api/other-protected/ping")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.error", is("Unauthorized")));
    }

    @Test
    @DisplayName("11. Invalid JWT returns 401 Unauthorized")
    void invalidJwt_returns401() throws Exception {
        String invalidToken = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJmYWtlIn0.invalidSignature";

        mockMvc.perform(get("/api/other-protected/ping")
                        .header("Authorization", "Bearer " + invalidToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.error", is("Unauthorized")));
    }

    @Test
    @DisplayName("12. Missing JWT on protected endpoint returns 401 Unauthorized")
    void missingJwt_onProtectedEndpoint_returns401() throws Exception {
        mockMvc.perform(get("/api/other-protected/ping"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.error", is("Unauthorized")));
    }

    @Test
    @DisplayName("21. /api/health remains public without JWT")
    void healthEndpoint_remainsPublic() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("UP")))
                .andExpect(jsonPath("$.service", is("carbon-credit-platform")));
    }

    @Test
    @DisplayName("22. Unknown protected routes are not accidentally public")
    void unknownRoutes_areNotPublic_returns401() throws Exception {
        mockMvc.perform(get("/api/some-unknown-unconfigured-endpoint"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.error", is("Unauthorized")));
    }
}
