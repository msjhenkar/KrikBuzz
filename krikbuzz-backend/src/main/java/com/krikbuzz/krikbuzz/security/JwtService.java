package com.krikbuzz.krikbuzz.security;

import com.krikbuzz.krikbuzz.entity.User;
import java.time.Duration;
import java.time.Instant;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private static final Duration LIFETIME = Duration.ofMinutes(15);
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;

    public JwtService(JwtEncoder encoder, JwtDecoder decoder) {
        this.encoder = encoder;
        this.decoder = decoder;
    }

    public String generateToken(User user) {
        if (user.getId() == null || user.getId() <= 0 || user.getRole() == null) {
            throw new IllegalArgumentException("A saved user with a role is required");
        }
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .issuer(SecurityBeans.ISSUER)
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(LIFETIME))
                .claim("role", user.getRole().name())
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /** Returns verified claims or throws JwtException for an invalid token. */
    public Jwt validateToken(String token) {
        return decoder.decode(token);
    }
}
