package com.carboncredit.dto;

import com.carboncredit.entity.User;
import com.carboncredit.entity.enums.UserRole;

import java.time.Instant;

/**
 * Response DTO for admin user operations.
 * Never exposes passwordHash, passwordResetTokenHash, or passwordResetExpiresAt.
 */
public class AdminUserResponse {

    private Long id;
    private String name;
    private String email;
    private UserRole role;
    private Long companyId;
    private String companyName;
    private boolean enabled;
    private Instant createdAt;
    private Instant updatedAt;

    public AdminUserResponse() {}

    public AdminUserResponse(Long id, String name, String email, UserRole role,
                             Long companyId, String companyName, boolean enabled,
                             Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.role = role;
        this.companyId = companyId;
        this.companyName = companyName;
        this.enabled = enabled;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static AdminUserResponse fromEntity(User user) {
        if (user == null) return null;
        Long compId = user.getCompany() != null ? user.getCompany().getId() : null;
        String compName = user.getCompany() != null ? user.getCompany().getName() : null;
        return new AdminUserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                compId,
                compName,
                user.isEnabled(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
