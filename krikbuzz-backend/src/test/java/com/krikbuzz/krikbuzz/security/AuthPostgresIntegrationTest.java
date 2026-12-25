package com.krikbuzz.krikbuzz.security;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:${KRIKBUZZ_AUTH_TEST_PORT}/postgres",
        "spring.flyway.user=${SPRING_DATASOURCE_USERNAME}",
        "spring.flyway.password=${SPRING_DATASOURCE_PASSWORD}",
        "spring.flyway.url=jdbc:postgresql://127.0.0.1:${KRIKBUZZ_AUTH_TEST_PORT}/postgres"
})
@EnabledIfEnvironmentVariable(named = "KRIKBUZZ_AUTH_TEST_PORT", matches = "[0-9]+")
@Import(AuthPostgresIntegrationTest.AdminProbe.class)
class AuthPostgresIntegrationTest {
    @RestController
    static class AdminProbe {
        @GetMapping("/api/admin/integration-probe")
        String admin() {
            return "ok";
        }
    }

    @Autowired JdbcTemplate db;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtEncoder signer;
    private MockMvc mvc;
    private final String email = UUID.randomUUID() + "@example.org";
    private final String password = UUID.randomUUID().toString();

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private ResultActions signup(String address) throws Exception {
        return mvc.perform(post("/api/auth/signup").contentType(APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", address, "password", password,
                        "displayName", "Asha"))));
    }

    @Test
    void contractSignupAndLoginReturnUsableTokensAndTheSameFan() throws Exception {
        var request = json.writeValueAsString(Map.of("name", "Asha", "email", email,
                "password", password, "role", "ADMIN"));
        var signup = mvc.perform(post("/api/auth/signup").contentType(APPLICATION_JSON).content(request))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.user.name").value("Asha"))
                .andExpect(jsonPath("$.user.role").value("FAN"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(signup).get("token").asString();
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
        login(email, password).andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.name").value("Asha"));
    }

    private long register() throws Exception {
        String body = signup(email).andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("FAN"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    private ResultActions login(String address, String secret) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", address, "password", secret))));
    }

    private String bearer() throws Exception {
        String body = login(" " + email.toUpperCase(java.util.Locale.ROOT) + " ", password)
                .andExpect(status().isOk()).andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("accessToken").asString();
    }

    @Test
    void registrationPersistsBcryptAndLoginRetrievesCurrentProfile() throws Exception {
        long id = register();
        String hash = db.queryForObject("select password_hash from users where id=?", String.class, id);
        assertThat(hash).startsWith("$2").isNotEqualTo(password);
        assertThat(encoder.matches(password, hash)).isTrue();
        assertThat(db.queryForObject("select role from users where id=?", String.class, id)).isEqualTo("FAN");
        String token = bearer();
        db.update("update users set display_name='Updated' where id=?", id);
        mvc.perform(get("/api/auth/me").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value((int) id))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.displayName").value("Updated"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void rejectsDuplicateAfterTrimmingAndCaseFolding() throws Exception {
        register();
        signup(" " + email.toUpperCase(java.util.Locale.ROOT) + " ")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email already registered"));
        assertThat(db.queryForObject("select count(*) from users where lower(btrim(email))=?",
                Long.class, email)).isEqualTo(1L);
    }

    @Test
    void incorrectPasswordAndUnknownUserReturnSameError() throws Exception {
        register();
        for (String address : new String[]{email, "unknown-" + email}) {
            login(address, "wrong").andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid email or password"))
                    .andExpect(jsonPath("$.accessToken").doesNotExist());
        }
    }

    @Test
    void newLoginUsesPersistedAdminRole() throws Exception {
        long id = register();
        String path = "/api/admin/integration-probe";
        mvc.perform(get(path).header("Authorization", bearer())).andExpect(status().isForbidden());
        db.update("update users set role='ADMIN' where id=?", id);
        mvc.perform(get(path).header("Authorization", bearer()))
                .andExpect(status().isOk()).andExpect(content().string("ok"));
    }

    @Test
    void rejectsExpiredAndMalformedTokens() throws Exception {
        long id = register();
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(SecurityBeans.ISSUER).subject(Long.toString(id))
                .claim("role", "FAN").issuedAt(now.minusSeconds(120)).expiresAt(now.minusSeconds(60)).build();
        String expired = signer.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        for (String token : new String[]{expired, "broken"}) {
            mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        }
    }
}
