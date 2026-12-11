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

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RoleBasedAccessControlTest {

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

    private String adminToken;
    private String companyToken;

    @BeforeEach
    void setUp() {
        // Create Admin user (no company)
        User admin = new User();
        admin.setName("Super Admin");
        admin.setEmail("superadmin@platform.com");
        admin.setPasswordHash(passwordEncoder.encode("AdminPass123!"));
        admin.setRole(UserRole.ADMIN);
        admin.setEnabled(true);
        admin = userRepository.save(admin);
        adminToken = jwtService.generateToken(admin);

        // Create Company and Company user
        Company company = new Company();
        company.setName("Solar Grid Ltd");
        company.setRegistrationNumber("SOL-777");
        company.setContactEmail("contact@solargrid.com");
        company.setIndustryType("Solar");
        company.setStatus(CompanyStatus.ACTIVE);
        company = companyRepository.save(company);

        User companyUser = new User();
        companyUser.setName("Bob Solar");
        companyUser.setEmail("bob@solargrid.com");
        companyUser.setPasswordHash(passwordEncoder.encode("CompanyPass123!"));
        companyUser.setRole(UserRole.COMPANY);
        companyUser.setCompany(company);
        companyUser.setEnabled(true);
        companyUser = userRepository.save(companyUser);
        companyToken = jwtService.generateToken(companyUser);
    }

    @Test
    @DisplayName("13. ADMIN can access /api/admin/**")
    void admin_canAccessAdminEndpoint() throws Exception {
        mockMvc.perform(get("/api/admin/ping")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("admin-access-granted")));
    }

    @Test
    @DisplayName("14. COMPANY cannot access /api/admin/** and receives 403 Forbidden")
    void companyUser_cannotAccessAdminEndpoint_returns403() throws Exception {
        mockMvc.perform(get("/api/admin/ping")
                        .header("Authorization", "Bearer " + companyToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")))
                .andExpect(jsonPath("$.message", is("Access denied: insufficient permissions")));
    }

    @Test
    @DisplayName("15. COMPANY can access /api/company/**")
    void companyUser_canAccessCompanyEndpoint() throws Exception {
        mockMvc.perform(get("/api/company/ping")
                        .header("Authorization", "Bearer " + companyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("company-access-granted")));
    }

    @Test
    @DisplayName("16. ADMIN cannot be treated as a COMPANY user and receives 403 on /api/company/**")
    void admin_cannotAccessCompanyEndpoint_returns403() throws Exception {
        mockMvc.perform(get("/api/company/ping")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")))
                .andExpect(jsonPath("$.message", is("Access denied: insufficient permissions")));
    }
}
