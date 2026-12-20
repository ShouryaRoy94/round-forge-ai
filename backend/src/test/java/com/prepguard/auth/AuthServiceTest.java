package com.prepguard.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.prepguard.interview.application.RequestRateLimiter;
import com.prepguard.interview.persistence.UserEntity;
import com.prepguard.interview.persistence.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

class AuthServiceTest {
    @Test
    void registrationNormalizesEmailAndPersistsOnlyEncodedPassword() {
        var users = mock(UserRepository.class);
        var passwordEncoder = mock(PasswordEncoder.class);
        var jwtEncoder = mock(JwtEncoder.class);
        var rateLimiter = mock(RequestRateLimiter.class);
        var service = new AuthService(users, passwordEncoder, jwtEncoder, rateLimiter);
        String password = "a-long-test-password";
        String passwordHash = "$2a$12$encoded-password-hash";
        when(users.existsByEmailIgnoreCase("candidate@example.com")).thenReturn(false);
        when(passwordEncoder.encode(password)).thenReturn(passwordHash);
        when(users.saveAndFlush(any(UserEntity.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
            .thenReturn(Jwt.withTokenValue("signed-token")
                .header("alg", "HS256")
                .claim("sub", "candidate-id")
                .build());

        var response = service.register(
            new AuthDtos.RegisterRequest(" Candidate@Example.com ", password, " Candidate "),
            "127.0.0.1"
        );

        var savedUser = ArgumentCaptor.forClass(UserEntity.class);
        verify(users).saveAndFlush(savedUser.capture());
        assertEquals("candidate@example.com", savedUser.getValue().getEmail());
        assertEquals("Candidate", savedUser.getValue().getFullName());
        assertEquals(passwordHash, savedUser.getValue().getPasswordHash());
        assertNotEquals(password, savedUser.getValue().getPasswordHash());
        assertEquals(savedUser.getValue().getId(), response.user().id());
        assertEquals("signed-token", response.accessToken());
    }

    @Test
    void loginUsesOneGenericErrorForUnknownEmails() {
        var users = mock(UserRepository.class);
        var service = new AuthService(
            users, mock(PasswordEncoder.class), mock(JwtEncoder.class),
            mock(RequestRateLimiter.class)
        );
        when(users.findByEmailIgnoreCase("unknown@example.com")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class, () -> service.login(
            new AuthDtos.LoginRequest("unknown@example.com", "a-long-test-password"),
            "127.0.0.1"
        ));
    }

}
