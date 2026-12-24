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
class TeamPostgresIntegrationTest {
    private static final String ADMIN = "/api/admin/teams";
    @Autowired JdbcTemplate db;
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void lifecycle() throws Exception {
        var admin = user("admin").roles("ADMIN");
        var fan = user("fan").roles("FAN");
        String body = """
                {"name":" Falcons ","shortName":"FLC"}
                """;
        mvc.perform(get("/api/teams")).andExpect(status().isUnauthorized());
        mvc.perform(post(ADMIN).with(fan)).andExpect(status().isForbidden());
        mvc.perform(post(ADMIN).with(admin).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(ADMIN).with(admin).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Falcons"));
        Long id = db.queryForObject("select id from teams where short_name='FLC'", Long.class);
        String path = ADMIN + "/" + id;
        mvc.perform(post(ADMIN).with(admin).contentType(APPLICATION_JSON).content(body.replace("FLC", "flc")))
                .andExpect(status().isConflict());
        mvc.perform(put(path).with(admin).contentType(APPLICATION_JSON).content(body.replace("FLC", "ind")))
                .andExpect(status().isConflict());
        mvc.perform(put(path).with(admin).contentType(APPLICATION_JSON).content(body.replace("Falcons", "Eagles")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/teams?search=flc&size=1").with(fan))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].name").value("Eagles"));
        mvc.perform(get("/api/teams?page=-1").with(fan)).andExpect(status().isBadRequest());
        Long manager = db.queryForObject("""
                insert into users(email,display_name,password_hash,role)
                values ('team@example.org','Manager','unused','FAN') returning id
                """, Long.class);
        mvc.perform(put(path + "/manager").with(admin).contentType(APPLICATION_JSON)
                .content("{\"managerId\":" + manager + "}")).andExpect(status().isOk());
        mvc.perform(get("/api/teams/" + id).with(fan)).andExpect(jsonPath("$.managerId").value(manager.intValue()));
        mvc.perform(delete(path).with(admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/teams/" + id).with(fan)).andExpect(status().isNotFound());
    }

    @Test
    void protectsPlayersAndMatchHistory() throws Exception {
        var admin = user("admin").roles("ADMIN");
        Long id = db.queryForObject("select id from teams where short_name='IND'", Long.class);
        mvc.perform(delete(ADMIN + "/" + id).with(admin)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Remove players before deleting the team"));
        db.update("delete from team_players where team_id=?", id);
        try {
            mvc.perform(delete(ADMIN + "/" + id).with(admin)).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Team is still referenced by other records"));
        } finally {
            db.update("insert into team_players select ?, id from players where name like 'IND %'", id);
        }
    }
}
