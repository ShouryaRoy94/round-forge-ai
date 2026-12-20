package com.prepguard.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
        @NotBlank @Email @Size(max = 320) String email,
        @NotBlank @Size(min = 12, max = 72) String password,
        @NotBlank @Size(max = 200) String fullName
    ) {}

    public record LoginRequest(
        @NotBlank @Email @Size(max = 320) String email,
        @NotBlank @Size(max = 72) String password
    ) {}

    public record UserView(UUID id, String email, String fullName) {}

    public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UserView user
    ) {}
}
