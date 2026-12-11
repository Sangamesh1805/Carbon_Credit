package com.carboncredit.security;

import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.UserRole;
import com.carboncredit.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PasswordEncoderTest {

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("1. PasswordEncoder hashes a password using BCrypt")
    void passwordEncoder_hashesPasswordUsingBcrypt() {
        String rawPassword = "SecurePassword123!";
        String encoded = passwordEncoder.encode(rawPassword);

        assertThat(encoded).isNotNull();
        assertThat(encoded).isNotEqualTo(rawPassword);
        assertThat(encoded).startsWith("$2a$");
        assertThat(encoded).hasSize(60);
    }

    @Test
    @DisplayName("2. Raw password matches generated BCrypt hash")
    void rawPassword_matchesGeneratedBcryptHash() {
        String rawPassword = "SecurePassword123!";
        String wrongPassword = "WrongPassword456!";
        String encoded = passwordEncoder.encode(rawPassword);

        assertThat(passwordEncoder.matches(rawPassword, encoded)).isTrue();
        assertThat(passwordEncoder.matches(wrongPassword, encoded)).isFalse();
    }

    @Test
    @DisplayName("3. Raw password is never persisted as plaintext")
    void rawPassword_isNeverPersistedAsPlaintext() {
        String rawPassword = "SuperSecretPassword99!";
        String hashedPassword = passwordEncoder.encode(rawPassword);

        User user = new User();
        user.setName("Security Audit User");
        user.setEmail("audit@example.com");
        user.setPasswordHash(hashedPassword);
        user.setRole(UserRole.ADMIN);
        user.setEnabled(true);

        User saved = userRepository.saveAndFlush(user);

        User fetched = userRepository.findById(saved.getId()).orElseThrow();
        assertThat(fetched.getPasswordHash()).isNotNull();
        assertThat(fetched.getPasswordHash()).isNotEqualTo(rawPassword);
        assertThat(fetched.getPasswordHash()).startsWith("$2a$");
        assertThat(fetched.getPasswordHash()).doesNotContain(rawPassword);
    }
}
