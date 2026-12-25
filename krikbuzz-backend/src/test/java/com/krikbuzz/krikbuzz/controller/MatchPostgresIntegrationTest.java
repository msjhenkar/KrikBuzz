package com.krikbuzz.krikbuzz.controller;

import org.junit.jupiter.api.BeforeEach;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.flyway.user=${SPRING_DATASOURCE_USERNAME}",
        "spring.flyway.password=${SPRING_DATASOURCE_PASSWORD}",
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:${KRIKBUZZ_AUTH_TEST_PORT}/postgres",
        "spring.flyway.url=jdbc:postgresql://127.0.0.1:${KRIKBUZZ_AUTH_TEST_PORT}/postgres"
})
@EnabledIfEnvironmentVariable(named = "KRIKBUZZ_AUTH_TEST_PORT", matches = "[0-9]+")
class MatchPostgresIntegrationTest {
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void fanCanBrowseLiveMatchesAndReadDemo() throws Exception {
        mvc.perform(get("/api/matches")).andExpect(status().isOk());
        mvc.perform(post("/api/matches/demo/simulate").with(user("fan"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/matches?status=live&size=1").with(user("fan")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].status").value("live"));
        mvc.perform(get("/api/matches/demo").with(user("fan")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.publicId").value("demo"))
                .andExpect(jsonPath("$.tournamentId").doesNotExist());
        mvc.perform(get("/api/matches?size=0").with(user("fan"))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/matches?status=invalid").with(user("fan"))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/matches/missing").with(user("fan"))).andExpect(status().isNotFound());
    }
}
