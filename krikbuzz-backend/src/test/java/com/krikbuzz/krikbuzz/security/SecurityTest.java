package com.krikbuzz.krikbuzz.security;

import com.krikbuzz.krikbuzz.entity.User;
import com.krikbuzz.krikbuzz.enums.Role;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.support.TestPropertySourceUtils;

import static org.assertj.core.api.Assertions.*;

class SecurityTest {
    private static String randomKey() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    @Test
    void rejectsBadSecrets() {
        for (String secret : new String[]{"", "invalid!", "YWJj"}) {
            assertThatThrownBy(() -> new SecurityBeans().jwtSigningKey(secret))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("JWT_SECRET");
        }
    }

    @Test
    void bcryptSaltsAndVerifiesPasswords() {
        PasswordEncoder encoder = new SecurityBeans().passwordEncoder();
        String hash = encoder.encode("example");
        assertThat(hash).isNotEqualTo(encoder.encode("example"));
        assertThat(encoder.matches("example", hash)).isTrue();
        assertThat(encoder.matches("wrong", hash)).isFalse();
    }

    @Test
    void issuesAndVerifiesTokensWithExternalKey() {
        try (var context = new AnnotationConfigApplicationContext()) {
            TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context, "JWT_SECRET=" + randomKey());
            context.register(SecurityBeans.class, JwtService.class);
            context.refresh();
            var service = context.getBean(JwtService.class);
            var user = new User();
            org.springframework.test.util.ReflectionTestUtils.setField(user, "id", 42L);
            user.setPasswordHash("private");
            for (var role : Role.values()) {
                user.setRole(role);
                String token = service.generateToken(user);
                Jwt jwt = service.validateToken(token);
                assertThat(jwt.getSubject()).isEqualTo("42");
                assertThat(jwt.getClaims()).containsEntry("role", role.name())
                        .containsOnlyKeys("iss", "sub", "iat", "exp", "role");
                var issuedAt = jwt.getIssuedAt();
                var expiresAt = jwt.getExpiresAt();
                assertThat(issuedAt).isNotNull();
                assertThat(expiresAt).isNotNull();
                assertThat(Duration.between(issuedAt, expiresAt)).isEqualTo(Duration.ofMinutes(15));
                int index = token.lastIndexOf('.') + 1;
                String modified = token.substring(0, index) + (token.charAt(index) == 'A' ? 'B' : 'A')
                        + token.substring(index + 1);
                assertThatThrownBy(() -> service.validateToken(modified)).isInstanceOf(JwtException.class);
            }
            assertThatThrownBy(() -> service.validateToken("broken")).isInstanceOf(JwtException.class);
        }
    }

    @Test
    void rejectsInvalidSignedClaims() {
        var beans = new SecurityBeans();
        var key = beans.jwtSigningKey(randomKey());
        var service = new JwtService(beans.jwtEncoder(key), beans.jwtDecoder(key));
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        Instant now = Instant.now();
        for (String invalid : new String[]{"expired", "missing", "issuer", "role", "subject", "overflow"}) {
            var claims = JwtClaimsSet.builder()
                    .issuer(invalid.equals("issuer") ? "other" : SecurityBeans.ISSUER)
                    .subject(switch (invalid) {
                        case "subject" -> "bad";
                        case "overflow" -> "9223372036854775808";
                        default -> "42";
                    })
                    .claim("role", invalid.equals("role") ? "UNKNOWN" : "FAN");
            if (!invalid.equals("missing")) {
                claims.expiresAt(invalid.equals("expired") ? now.minusSeconds(30) : now.plusSeconds(300));
            }
            String token = beans.jwtEncoder(key).encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
            assertThatThrownBy(() -> service.validateToken(token)).as(invalid).isInstanceOf(JwtValidationException.class);
        }
    }
}
