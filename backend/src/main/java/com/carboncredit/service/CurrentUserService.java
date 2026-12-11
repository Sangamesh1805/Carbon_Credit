package com.carboncredit.service;

import com.carboncredit.entity.Company;
import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.UserRole;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.UserRepository;
import com.carboncredit.security.UserPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service providing access to the currently authenticated user and company context.
 *
 * Enforces company ownership: Company users can only access their own company's data
 * resolved directly from the authenticated session, never trusting client-supplied IDs.
 */
@Service
public class CurrentUserService {

    private final UserRepository userRepository;

    public CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Gets the authenticated UserPrincipal from the SecurityContext.
     */
    public UserPrincipal getCurrentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new AuthenticationCredentialsNotFoundException("No authenticated user in security context");
        }
        return (UserPrincipal) authentication.getPrincipal();
    }

    /**
     * Returns the ID of the currently authenticated user.
     */
    public Long getCurrentUserId() {
        return getCurrentPrincipal().getId();
    }

    /**
     * Retrieves the full User entity from the database for the currently authenticated user.
     */
    @Transactional(readOnly = true)
    public User getCurrentUser() {
        Long userId = getCurrentUserId();
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));
    }

    /**
     * Retrieves the Company entity for the currently authenticated COMPANY user.
     * Throws AccessDeniedException if the user is an ADMIN.
     */
    @Transactional(readOnly = true)
    public Company getCurrentCompany() {
        requireCompanyUser();
        User user = getCurrentUser();
        if (user.getCompany() == null) {
            throw new IllegalStateException("Authenticated COMPANY user is not associated with any company");
        }
        return user.getCompany();
    }

    /**
     * Returns the company ID for the currently authenticated COMPANY user.
     * Throws AccessDeniedException if the user is an ADMIN.
     */
    public Long getCurrentCompanyId() {
        requireCompanyUser();
        Long companyId = getCurrentPrincipal().getCompanyId();
        if (companyId == null) {
            throw new IllegalStateException("Authenticated COMPANY user has no company ID in principal");
        }
        return companyId;
    }

    /**
     * Enforces that the current user has the ADMIN role.
     */
    public void requireAdmin() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal.getRole() != UserRole.ADMIN) {
            throw new AccessDeniedException("Access denied: ADMIN role required");
        }
    }

    /**
     * Enforces that the current user has the COMPANY role.
     */
    public void requireCompanyUser() {
        UserPrincipal principal = getCurrentPrincipal();
        if (principal.getRole() != UserRole.COMPANY) {
            throw new AccessDeniedException("Access denied: COMPANY role required");
        }
    }

    /**
     * Checks if the currently authenticated user is an ADMIN.
     */
    public boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getRole() == UserRole.ADMIN;
        }
        return false;
    }

    /**
     * Checks if the currently authenticated user is a COMPANY user.
     */
    public boolean isCompanyUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getRole() == UserRole.COMPANY;
        }
        return false;
    }

    /**
     * Checks if there is an active authenticated user.
     */
    public boolean isAuthenticated() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && (auth.getPrincipal() instanceof UserPrincipal);
    }
}
