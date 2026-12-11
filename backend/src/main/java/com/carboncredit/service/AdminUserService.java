package com.carboncredit.service;

import com.carboncredit.dto.AdminUserRequest;
import com.carboncredit.dto.AdminUserResponse;
import com.carboncredit.dto.AdminUserStatusRequest;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.UserRole;
import com.carboncredit.exception.ConflictException;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AdminUserService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserService.class);

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminUserService(UserRepository userRepository,
                            CompanyRepository companyRepository,
                            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Page<AdminUserResponse> getUsersByCompany(Long companyId, Pageable pageable) {
        if (!companyRepository.existsById(companyId)) {
            throw new ResourceNotFoundException("Company not found with id: " + companyId);
        }
        return userRepository.findByCompanyId(companyId, pageable)
                .map(AdminUserResponse::fromEntity);
    }

    public AdminUserResponse createUserForCompany(Long companyId, AdminUserRequest request) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + companyId));

        if (userRepository.existsByEmail(request.getEmail().trim().toLowerCase())) {
            throw new ConflictException("User with email already exists: " + request.getEmail());
        }

        User user = new User();
        user.setEmail(request.getEmail().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setName(request.getName().trim());
        // Locked role: company users created by admin ALWAYS have role COMPANY
        user.setRole(UserRole.COMPANY);
        user.setCompany(company);
        user.setEnabled(true);

        User saved = userRepository.save(user);
        log.info("Created user id={} email={} for company id={}", saved.getId(), saved.getEmail(), companyId);
        return AdminUserResponse.fromEntity(saved);
    }

    public AdminUserResponse updateUserStatus(Long companyId, Long userId, AdminUserStatusRequest request) {
        User user = userRepository.findByIdAndCompanyId(userId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + userId + " for company " + companyId));

        user.setEnabled(request.getEnabled());
        User saved = userRepository.save(user);
        log.info("Updated enabled status to {} for user id={} company id={}", request.getEnabled(), userId, companyId);
        return AdminUserResponse.fromEntity(saved);
    }
}
