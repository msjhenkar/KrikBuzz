package com.krikbuzz.krikbuzz.dto.auth;

import com.krikbuzz.krikbuzz.entity.User;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class AuthDtoTest {
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void validatesInputs() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(new SignupRequest(" ", "invalid", ""))).hasSize(3);
            assertThat(validator.validate(new LoginRequest(null, " "))).hasSize(2);
            assertThat(validator.validate(new SignupRequest("Asha", " asha@example.com ", "example"))).isEmpty();
        }
    }

    @Test
    void passwordsAreInputOnly() {
        String input = """
                {"email":" asha@example.com ", "password":" private "}
                """;
        var login = json.readValue(input, LoginRequest.class);
        var signup = json.readValue(input, SignupRequest.class);
        assertThat(login.email()).isEqualTo("asha@example.com");
        assertThat(signup.email()).isEqualTo(login.email());
        assertThat(login.password()).isEqualTo(" private ");
        assertThat(signup.password()).isEqualTo(login.password());
        for (Object request : new Object[]{login, signup}) {
            assertThat(json.writeValueAsString(request)).doesNotContain("password", "private");
            assertThat(request.toString()).doesNotContain("private");
        }
    }

    @Test
    void responsesMatchThePublicContract() {
        var user = new User();
        user.setPasswordHash("sensitive");
        assertThat(json.readTree(json.writeValueAsString(UserResponse.from(user))))
                .isEqualTo(json.readTree("""
                        {"id":null,"displayName":null,"email":null,"role":"FAN"}
                        """));
        var token = new TokenResponse("sample-token", UserResponse.from(user));
        var body = json.readTree(json.writeValueAsString(token));
        assertThat(body.get("token").asString()).isEqualTo("sample-token");
        assertThat(body.get("accessToken")).isEqualTo(body.get("token"));
        assertThat(body.get("user").get("role").asString()).isEqualTo("FAN");
        assertThat(body.toString()).doesNotContain("sensitive");
        assertThat(token.toString()).doesNotContain("sample-token");
    }
}
