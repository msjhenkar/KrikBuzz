package com.krikbuzz.krikbuzz.security;

import com.krikbuzz.krikbuzz.controller.AuthController;
import com.krikbuzz.krikbuzz.controller.HealthController;
import com.krikbuzz.krikbuzz.exception.GlobalExceptionHandler;
import com.krikbuzz.krikbuzz.repository.UserRepository;
import com.krikbuzz.krikbuzz.service.AuthService;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.json.JsonMapper;


import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import com.krikbuzz.krikbuzz.entity.User;
import com.krikbuzz.krikbuzz.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.security.Principal;
import java.security.SecureRandom;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringJUnitWebConfig(SecurityConfigTest.WebConfig.class)
class SecurityConfigTest {
    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, SecurityBeans.class, JwtService.class, AuthService.class,
            AuthController.class, HealthController.class, GlobalExceptionHandler.class,
            SecurityErrorResponseWriter.class, JwtAuthenticationEntryPoint.class,
            JwtAccessDeniedHandler.class, ProbeController.class})
    static class WebConfig {
        @Bean
        JsonMapper jsonMapper() {
            return JsonMapper.builder().build();
        }
    }

    @RestController
    static class ProbeController {
        @RequestMapping({"/ws", "/api/auth/other",
                "/api/me", "/api/admin", "/api/admin/matches/1"})
        String probe(Principal principal) {
            return principal == null ? "public" : principal.getName();
        }
    }

    @DynamicPropertySource
    static void key(DynamicPropertyRegistry registry) {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        registry.add("JWT_SECRET", () -> Base64.getEncoder().encodeToString(bytes));
    }

    @Test
    void onlyHandshakeGetIsPublicUnderWs() throws Exception {
        mvc.perform(get("/ws")).andExpect(status().isOk());
        mvc.perform(post("/ws")).andExpect(status().isUnauthorized());
        mvc.perform(get("/ws/other")).andExpect(status().isUnauthorized());
    }

    @Autowired JwtService tokens;
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String bearer(Role role) {
        var user = new User();
        ReflectionTestUtils.setField(user, "id", 42L);
        user.setRole(role);
        return "Bearer " + tokens.generateToken(user);
    }

    @Test
    void profileUsesVerifiedSubjectAndCurrentDatabaseFields() throws Exception {
        var user = new User();
        ReflectionTestUtils.setField(user, "id", 42L);
        user.setDisplayName("Updated name");
        user.setEmail("asha@example.com");
        user.setRole(Role.FAN);
        user.setPasswordHash("private");
        when(users.findById(42L)).thenReturn(Optional.of(user));

        mvc.perform(get("/api/auth/me").param("id", "99")
                        .header("Authorization", bearer(Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(content().json("""
                        {"id":42,"displayName":"Updated name","email":"asha@example.com","role":"FAN"}
                        """, org.springframework.test.json.JsonCompareMode.STRICT));
        verify(users).findById(42L);
        verifyNoMoreInteractions(users);
    }

    @Test
    void profileRejectsMissingOrInvalidTokensBeforeDatabaseAccess() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.path").value("/api/auth/me"));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer broken"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        verifyNoInteractions(users);
    }

    @Test
    void profileReturnsNotFoundForDeletedAccount() throws Exception {
        when(users.findById(42L)).thenReturn(Optional.empty());
        mvc.perform(get("/api/auth/me").header("Authorization", bearer(Role.FAN)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/auth/me"))
                .andExpect(jsonPath("$.message").value("User profile not found"));
    }

    @Test
    void missingTokenReturnsUnauthorizedJson() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Authentication is required or token is invalid"))
                .andExpect(jsonPath("$.path").value("/api/me"))
                .andExpect(jsonPath("$.validationErrors").isMap())
                .andExpect(jsonPath("$.validationErrors").isEmpty());
    }

    @Test
    void invalidTokenReturnsUnauthorizedJson() throws Exception {
        mvc.perform(get("/api/me").header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer error=\"invalid_token\""))
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Authentication is required or token is invalid"))
                .andExpect(jsonPath("$.path").value("/api/me"))
                .andExpect(jsonPath("$.validationErrors").isMap())
                .andExpect(jsonPath("$.validationErrors").isEmpty());
    }

    @Test
    void fanAccessingAdminEndpointReturnsForbiddenJson() throws Exception {
        mvc.perform(get("/api/admin").header("Authorization", bearer(Role.FAN)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("You do not have permission to access this resource"))
                .andExpect(jsonPath("$.path").value("/api/admin"))
                .andExpect(jsonPath("$.validationErrors").isMap())
                .andExpect(jsonPath("$.validationErrors").isEmpty());
    }

    @Test
    void onlySpecifiedMethodsArePublic() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk())
                .andExpect(content().json("""
                        {"status":"UP"}
                        """));
        mvc.perform(post("/api/auth/signup").contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(users);
        mvc.perform(post("/api/health")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/login")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/signup")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/other")).andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatesEachRequestWithoutCreatingASession() throws Exception {
        mvc.perform(get("/api/me").header("Authorization", bearer(Role.FAN)))
                .andExpect(status().isOk()).andExpect(content().string("42"))
                .andExpect(result -> assertThat(result.getRequest().getSession(false)).isNull());
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.startsWith("Bearer")))
                .andExpect(result -> assertThat(result.getRequest().getSession(false)).isNull());
        mvc.perform(get("/api/me").header("Authorization", "Bearer broken"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void onlyAnAdminTokenGrantsAdminAccess() throws Exception {
        mvc.perform(get("/api/admin")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin").header("Authorization", bearer(Role.FAN)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/matches/1").header("Authorization", bearer(Role.FAN))
                .header("X-Role", "ADMIN").param("role", "ADMIN")).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/matches/1").header("Authorization", bearer(Role.ADMIN)))
                .andExpect(status().isOk());
    }
    @MockitoBean UserRepository users;
    @Autowired PasswordEncoder passwords;

    private static final String SIGNUP = """
            {"displayName":" Asha ", "email":" asha@example.com ", "password":"example-password"}
            """;
    private static final String LOGIN = """
            {"email":"ASHA@example.com", "password":"example-password"}
            """;

    @Test
    void signupAndLoginProduceAUsableFanToken() throws Exception {
        when(users.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            assertThat(saved.getRole()).isEqualTo(Role.FAN);
            assertThat(passwords.matches("example-password", saved.getPasswordHash())).isTrue();
            ReflectionTestUtils.setField(saved, "id", 42L);
            when(users.findByEmailIgnoreCase("ASHA@example.com")).thenReturn(Optional.of(saved));
            when(users.findById(42L)).thenReturn(Optional.of(saved));
            return saved;
        });
        mvc.perform(post("/api/auth/signup").contentType(APPLICATION_JSON).content(SIGNUP))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("FAN"))
                .andExpect(jsonPath("$.displayName").value("Asha"))
                .andExpect(jsonPath("$.email").value("asha@example.com"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
        String body = mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(LOGIN))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        String token = JsonMapper.builder().build().readTree(body).get("accessToken").asString();
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.role").value("FAN"));
        mvc.perform(get("/api/admin").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void duplicateEmailAndConcurrentInsertBothReturnConflict() throws Exception {
        when(users.existsByEmailIgnoreCase("asha@example.com")).thenReturn(true, false);
        var violation = mock(org.hibernate.exception.ConstraintViolationException.class);
        when(violation.getConstraintName()).thenReturn("users_email_lower");
        when(users.saveAndFlush(any(User.class))).thenThrow(
                new org.springframework.dao.DataIntegrityViolationException("duplicate", violation));
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(post("/api/auth/signup").contentType(APPLICATION_JSON).content(SIGNUP))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.error").value("Conflict"))
                    .andExpect(jsonPath("$.message")
                            .value("Email already registered"))
                    .andExpect(jsonPath("$.path")
                            .value("/api/auth/signup"))
                    .andExpect(jsonPath("$.validationErrors").isMap())
                    .andExpect(jsonPath("$.validationErrors").isEmpty());
        }
        verify(users, times(1)).saveAndFlush(any(User.class));
    }

    @Test
    void unknownAccountAndWrongPasswordReturnUnauthorized() throws Exception {
        var user = new User();
        user.setPasswordHash(passwords.encode("different"));
        when(users.findByEmailIgnoreCase("ASHA@example.com"))
                .thenReturn(Optional.empty()).thenReturn(Optional.of(user));
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(LOGIN))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid email or password"));
        }
    }

    @Test
    void invalidSignupReturnsFieldErrors() throws Exception {

        String request = """
                {
                  "displayName": "",
                  "email": "invalid",
                  "password": ""
                }
                """;

        mvc.perform(post("/api/auth/signup")
                        .contentType(APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors.email")
                        .value("Invalid email format"))
                .andExpect(jsonPath("$.validationErrors.displayName")
                        .value("Display name is required"))
                .andExpect(jsonPath("$.validationErrors.password")
                        .value("Password is required"));

        verifyNoInteractions(users);
    }

}
