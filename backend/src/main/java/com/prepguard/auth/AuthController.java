package com.prepguard.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    public AuthDtos.AuthResponse register(
        @Valid @RequestBody AuthDtos.RegisterRequest request,
        HttpServletRequest servletRequest
    ) {
        return auth.register(request, clientAddress(servletRequest));
    }

    @PostMapping("/login")
    public AuthDtos.AuthResponse login(
        @Valid @RequestBody AuthDtos.LoginRequest request,
        HttpServletRequest servletRequest
    ) {
        return auth.login(request, clientAddress(servletRequest));
    }

    private String clientAddress(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}
