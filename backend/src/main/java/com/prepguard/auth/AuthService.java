package com.prepguard.auth;

import com.prepguard.interview.application.RequestRateLimiter;
import com.prepguard.interview.persistence.UserEntity;
import com.prepguard.interview.persistence.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final long TOKEN_LIFETIME_SECONDS = 3600;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final RequestRateLimiter rateLimiter;

    public AuthService(
        UserRepository users,
        PasswordEncoder passwordEncoder,
        JwtEncoder jwtEncoder,
        RequestRateLimiter rateLimiter
    ) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.rateLimiter = rateLimiter;
    }

    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request, String clientAddress) {
        rateLimiter.check("register:" + clientAddress, 5, 3600);
        validateBcryptPasswordLength(request.password());
        String email = normalizeEmail(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new IllegalStateException("An account with that email already exists");
        }
        UserEntity user;
        try {
            user = users.saveAndFlush(new UserEntity(
                email,
                passwordEncoder.encode(request.password()),
                request.fullName().strip()
            ));
        } catch (DataIntegrityViolationException exception) {
            throw new IllegalStateException("An account with that email already exists", exception);
        }
        return createToken(user);
    }

    @Transactional(readOnly = true)
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request, String clientAddress) {
        rateLimiter.check("login:" + clientAddress, 10, 60);
        validateBcryptPasswordLength(request.password());
        String email = normalizeEmail(request.email());
        UserEntity user = users.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new BadCredentialsException("Email or password is incorrect"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Email or password is incorrect");
        }
        return createToken(user);
    }

    private AuthDtos.AuthResponse createToken(UserEntity user) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
            .issuer("round-forge-ai")
            .issuedAt(now)
            .expiresAt(now.plusSeconds(TOKEN_LIFETIME_SECONDS))
            .subject(user.getId().toString())
            .claim("user_id", user.getId().toString())
            .claim("email", user.getEmail())
            .claim("name", user.getFullName())
            .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AuthDtos.AuthResponse(
            token,
            "Bearer",
            TOKEN_LIFETIME_SECONDS,
            new AuthDtos.UserView(user.getId(), user.getEmail(), user.getFullName())
        );
    }

    private String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private void validateBcryptPasswordLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must be no more than 72 UTF-8 bytes");
        }
    }
}
