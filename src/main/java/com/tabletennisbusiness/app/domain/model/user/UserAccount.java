package com.tabletennisbusiness.app.domain.model.user;

import com.tabletennisbusiness.app.domain.exception.InvalidDomainValueException;

import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public record UserAccount(
        UserId id,
        String username,
        String passwordHash,
        String displayName,
        String credentials,
        Set<UserRole> roles,
        Instant createdAt
) {
    public UserAccount {
        Objects.requireNonNull(id, "UserAccount id must not be null");
        if (username == null || username.isBlank()) {
            throw new InvalidDomainValueException("username must not be blank");
        }
        username = username.trim().toLowerCase(Locale.ROOT);
        if (username.length() < 3 || username.length() > 50 || !username.matches("^[a-z0-9._-]+$")) {
            throw new InvalidDomainValueException("username must be 3-50 chars (letters, digits, ., _, -)");
        }
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new InvalidDomainValueException("passwordHash must not be blank");
        }
        displayName = (displayName == null || displayName.isBlank()) ? username : displayName.trim();
        credentials = (credentials == null || credentials.isBlank()) ? null : credentials.trim();

        EnumSet<UserRole> normalizedRoles = EnumSet.of(UserRole.USER);
        if (roles != null) {
            normalizedRoles.addAll(roles);
        }
        roles = Collections.unmodifiableSet(normalizedRoles);
        createdAt = createdAt == null ? Instant.now() : createdAt;
    }

    public boolean hasRole(UserRole role) {
        return roles.contains(role);
    }

    public boolean isReviewer() {
        return hasRole(UserRole.REVIEWER);
    }

    public boolean isAdmin() {
        return hasRole(UserRole.ADMIN);
    }
}
