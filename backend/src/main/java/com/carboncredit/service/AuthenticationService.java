package com.carboncredit.service;

import com.carboncredit.dto.LoginRequest;
import com.carboncredit.dto.LoginResponse;
import com.carboncredit.dto.UserResponse;
import com.carboncredit.entity.User;
import com.carboncredit.repository.UserRepository;
import com.carboncredit.security.JwtService;
import com.carboncredit.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service handling user authentication and JWT issuance.
 *
 * NOTE: Credentials, hashes, and tokens must NEVER be logged.
 * Authentication failures use generic messages to prevent user enumeration.
 */
@Service
public class AuthenticationService {

    private static final Logger logger = LoggerFactory.getLogger(AuthenticationService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthenticationService(UserRepository userRepository,
                                 PasswordEncoder passwordEncoder,
                                 JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    /**
     * Authenticates a user with email and password, returning a JWT and safe profile.
     */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        // Locate user by email
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> {
                    logger.warn("Authentication failed for email: {} (user not found)", request.getEmail());
                    return new BadCredentialsException("Invalid email or password");
                });

        // Check if account is enabled
        if (!user.isEnabled()) {
            logger.warn("Authentication failed for user ID: {} (account disabled)", user.getId());
            throw new BadCredentialsException("Invalid email or password");
        }

        // Verify password hash
        if (user.getPasswordHash() == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            logger.warn("Authentication failed for user ID: {} (bad credentials)", user.getId());
            throw new BadCredentialsException("Invalid email or password");
        }

        // Create principal and issue JWT
        UserPrincipal principal = UserPrincipal.create(user);
        String token = jwtService.generateToken(principal);

        logger.info("User successfully authenticated: ID={}, role={}", user.getId(), user.getRole());

        Long companyId = null;
        String companyName = null;
        if (user.getCompany() != null) {
            companyId = user.getCompany().getId();
            companyName = user.getCompany().getName();
        }

        UserResponse userResponse = new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                companyId,
                companyName
        );

        return new LoginResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs(),
                userResponse
        );
    }
}
