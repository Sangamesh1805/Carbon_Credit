package com.carboncredit.security;

import com.carboncredit.entity.Company;
import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.entity.enums.UserRole;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.UserRepository;
import com.carboncredit.service.CurrentUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CurrentUserServiceTest {

    @Autowired
    private CurrentUserService currentUserService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User adminUser;
    private User companyUser;
    private Company company;

    @BeforeEach
    void setUp() {
        // Admin
        User admin = new User();
        admin.setName("Platform Admin");
        admin.setEmail("admin@carbon.org");
        admin.setPasswordHash(passwordEncoder.encode("SecretAdmin123!"));
        admin.setRole(UserRole.ADMIN);
        admin.setEnabled(true);
        adminUser = userRepository.save(admin);

        // Company
        company = new Company();
        company.setName("Wind Farm Technologies");
        company.setRegistrationNumber("WIND-456");
        company.setContactEmail("ops@windfarm.com");
        company.setIndustryType("Wind");
        company.setStatus(CompanyStatus.ACTIVE);
        company = companyRepository.save(company);

        // Company User
        User compUser = new User();
        compUser.setName("Diana Wind");
        compUser.setEmail("diana@windfarm.com");
        compUser.setPasswordHash(passwordEncoder.encode("SecretWind123!"));
        compUser.setRole(UserRole.COMPANY);
        compUser.setCompany(company);
        compUser.setEnabled(true);
        companyUser = userRepository.save(compUser);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(User user) {
        UserPrincipal principal = UserPrincipal.create(user);
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("17. Current-user service correctly resolves the authenticated user")
    void currentUserService_resolvesAuthenticatedUser() {
        authenticateAs(companyUser);

        assertThat(currentUserService.isAuthenticated()).isTrue();
        assertThat(currentUserService.getCurrentUserId()).isEqualTo(companyUser.getId());
        User resolved = currentUserService.getCurrentUser();
        assertThat(resolved).isNotNull();
        assertThat(resolved.getEmail()).isEqualTo("diana@windfarm.com");
        assertThat(resolved.getName()).isEqualTo("Diana Wind");
    }

    @Test
    @DisplayName("18. COMPANY user resolves their own company and company ID")
    void companyUser_resolvesOwnCompanyAndId() {
        authenticateAs(companyUser);

        assertThat(currentUserService.isCompanyUser()).isTrue();
        assertThat(currentUserService.isAdmin()).isFalse();
        assertThat(currentUserService.getCurrentCompanyId()).isEqualTo(company.getId());

        Company resolvedCompany = currentUserService.getCurrentCompany();
        assertThat(resolvedCompany).isNotNull();
        assertThat(resolvedCompany.getId()).isEqualTo(company.getId());
        assertThat(resolvedCompany.getName()).isEqualTo("Wind Farm Technologies");

        // requireCompanyUser should succeed without error
        currentUserService.requireCompanyUser();

        // requireAdmin should fail for company user
        assertThatThrownBy(() -> currentUserService.requireAdmin())
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("ADMIN role required");
    }

    @Test
    @DisplayName("19. ADMIN has no company association and accessing company throws AccessDeniedException")
    void admin_hasNoCompanyAssociation() {
        authenticateAs(adminUser);

        assertThat(currentUserService.isAdmin()).isTrue();
        assertThat(currentUserService.isCompanyUser()).isFalse();

        // requireAdmin should succeed
        currentUserService.requireAdmin();

        // requireCompanyUser should fail
        assertThatThrownBy(() -> currentUserService.requireCompanyUser())
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("COMPANY role required");

        // Attempting to resolve company ID or company entity for Admin must fail
        assertThatThrownBy(() -> currentUserService.getCurrentCompanyId())
                .isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> currentUserService.getCurrentCompany())
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Unauthenticated context throws AuthenticationCredentialsNotFoundException")
    void unauthenticated_throwsException() {
        SecurityContextHolder.clearContext();

        assertThat(currentUserService.isAuthenticated()).isFalse();
        assertThatThrownBy(() -> currentUserService.getCurrentPrincipal())
                .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }
}
