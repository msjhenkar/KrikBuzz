package com.krikbuzz.krikbuzz.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.http.MediaType.APPLICATION_JSON;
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
class PlayerPostgresIntegrationTest {
    private static final String ADMIN = "/api/admin/players";
    @Autowired JdbcTemplate db;
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void enforcesPermissionsAndValidation() throws Exception {
        var admin = user("admin").roles("ADMIN");
        var fan = user("fan").roles("FAN");
        mvc.perform(get("/api/players")).andExpect(status().isUnauthorized());
        mvc.perform(post(ADMIN).with(fan)).andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/teams/1/players/1").with(fan)).andExpect(status().isForbidden());
        mvc.perform(get("/api/players?size=101").with(fan)).andExpect(status().isBadRequest());
        mvc.perform(post(ADMIN).with(admin).contentType(APPLICATION_JSON).content("""
                {"name":"  ","role":"COACH"}
                """)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.name").exists())
                .andExpect(jsonPath("$.validationErrors.role").exists());
        mvc.perform(get("/api/teams/999999/players").with(fan)).andExpect(status().isNotFound());
    }

    @Test
    void managesPlayersAndRoster() throws Exception {
        var admin = user("admin").roles("ADMIN");
        var fan = user("fan").roles("FAN");
        mvc.perform(post(ADMIN).with(admin).contentType(APPLICATION_JSON).content("""
                {"name":"  Mira Shah  ","role":"BATTER"}
                """)).andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Mira Shah"))
                .andExpect(jsonPath("$.createdAt").exists());
        Long id = db.queryForObject("select id from players where name='Mira Shah'", Long.class);
        String path = ADMIN + "/" + id;
        mvc.perform(put(path).with(admin).contentType(APPLICATION_JSON).content("""
                {"name":"Mira Shah","role":"ALL_ROUNDER"}
                """)).andExpect(status().isOk());
        mvc.perform(get("/api/players?search=sHaH&size=1").with(fan))
                .andExpect(jsonPath("$.content[0].role").value("ALL_ROUNDER"));
        Long team = db.queryForObject("select id from teams where short_name='AUS'", Long.class);
        String membership = "/api/admin/teams/" + team + "/players/" + id;
        mvc.perform(put(membership).with(admin)).andExpect(status().isNoContent());
        mvc.perform(put(membership).with(admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/teams/" + team + "/players").with(fan))
                .andExpect(jsonPath("$[?(@.name == 'Mira Shah')]").isNotEmpty());
        mvc.perform(delete(path).with(admin)).andExpect(status().isConflict());
        mvc.perform(delete(membership).with(admin)).andExpect(status().isNoContent());
        mvc.perform(delete(membership).with(admin)).andExpect(status().isNotFound());
        Long over = db.queryForObject("select min(id) from overs where bowler_id is null", Long.class);
        db.update("update overs set bowler_id=? where id=?", id, over);
        try {
            mvc.perform(delete(path).with(admin)).andExpect(status().isConflict());
            mvc.perform(get("/api/players/" + id).with(fan)).andExpect(status().isOk());
        } finally {
            db.update("update overs set bowler_id=null where id=?", over);
        }
        mvc.perform(delete(path).with(admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/players/" + id).with(fan)).andExpect(status().isNotFound());
    }
}
