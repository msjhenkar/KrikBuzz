package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.dto.auth.LoginRequest;
import com.krikbuzz.krikbuzz.dto.auth.SignupRequest;
import com.krikbuzz.krikbuzz.dto.auth.TokenResponse;
import com.krikbuzz.krikbuzz.dto.auth.UserResponse;
import com.krikbuzz.krikbuzz.entity.User;
import com.krikbuzz.krikbuzz.enums.Role;
import com.krikbuzz.krikbuzz.repository.UserRepository;
import com.krikbuzz.krikbuzz.security.JwtService;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.krikbuzz.krikbuzz.exception.DuplicateEmailException;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtService tokens;
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwords, JwtService tokens) {
        this.users = users;
        this.passwords = passwords;
        this.tokens = tokens;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public TokenResponse signup(SignupRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password exceeds BCrypt's 72-byte limit");
        }
        if (users.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateEmailException();
        }

        User user = new User();
        user.setDisplayName(request.displayName().strip());
        user.setEmail(request.email());
        user.setRole(Role.FAN);
        user.setPasswordHash(passwords.encode(request.password()));
        try {
            return authenticated(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            // Another signup can commit between the email check and the insert.
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && "users_email_lower".equals(violation.getConstraintName())) {
                    throw new DuplicateEmailException();
                }
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(long userId) {
        return users.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User profile not found"));
    }

    public TokenResponse login(LoginRequest request) {
        var user = users.findByEmailIgnoreCase(request.email());
        // Perform a BCrypt check even for unknown accounts.
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72
                || !passwords.matches(request.password(), hash) || user.isEmpty()) {
            throw new BadCredentialsException("Invalid email or password");
        }
        return authenticated(user.orElseThrow());
    }

    private TokenResponse authenticated(User user) {
        return new TokenResponse(tokens.generateToken(user), UserResponse.from(user));
    }
}
