package com.prepguard.config;

import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {
    public UUID id(Jwt jwt) {
        String value = jwt.getClaimAsString("user_id");
        if (value == null || value.isBlank()) {
            throw new AccessDeniedException("Authenticated token is missing the required user_id claim");
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            throw new AccessDeniedException("Authenticated token has an invalid user_id claim", exception);
        }
    }

    public String email(Jwt jwt) {
        String value = jwt.getClaimAsString("email");
        if (value == null || value.isBlank()) {
            throw new AccessDeniedException("Authenticated token is missing the required email claim");
        }
        return value;
    }

    public String fullName(Jwt jwt) {
        String name = jwt.getClaimAsString("name");
        return name == null || name.isBlank() ? email(jwt) : name;
    }
}
