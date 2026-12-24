package com.krikbuzz.krikbuzz.controller;

import com.krikbuzz.krikbuzz.dto.auth.LoginRequest;
import com.krikbuzz.krikbuzz.dto.auth.SignupRequest;
import com.krikbuzz.krikbuzz.dto.auth.TokenResponse;
import com.krikbuzz.krikbuzz.dto.auth.UserResponse;
import com.krikbuzz.krikbuzz.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {

        this.auth = auth;
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse signup(@Valid @RequestBody SignupRequest request) {
        return auth.signup(request);
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return auth.login(request);
    }


}
