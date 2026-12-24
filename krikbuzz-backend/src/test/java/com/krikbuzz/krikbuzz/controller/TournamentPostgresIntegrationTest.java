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
class TournamentPostgresIntegrationTest {
    private static final String ADMIN = "/api/admin/tournaments";
    @Autowired JdbcTemplate db;
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private static final String CUP = """
            {"name":" Coastal Cup ","startsOn":"2027-03-01","endsOn":"2027-03-07"}
            """;

    @Test
    void protectsRoutesAndValidatesRequests() throws Exception {
        var admin = user("admin").roles("ADMIN");
        var fan = user("fan").roles("FAN");
        mvc.perform(get("/api/tournaments")).andExpect(status().isUnauthorized());
        mvc.perform(post(ADMIN).with(fan).contentType(APPLICATION_JSON).content(CUP))
                .andExpect(status().isForbidden());
        mvc.perform(put(ADMIN + "/1").with(fan).contentType(APPLICATION_JSON).content(CUP))
                .andExpect(status().isForbidden());
        mvc.perform(delete(ADMIN + "/1").with(fan)).andExpect(status().isForbidden());
        mvc.perform(get("/api/tournaments?size=101").with(fan)).andExpect(status().isBadRequest());
        mvc.perform(post(ADMIN).with(admin).contentType(APPLICATION_JSON).content("""
                {"name":"   "}
                """)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.name").exists())
                .andExpect(jsonPath("$.validationErrors.startsOn").exists())
                .andExpect(jsonPath("$.validationErrors.endsOn").exists());
        mvc.perform(post(ADMIN).with(admin).contentType(APPLICATION_JSON)
                        .content(CUP.replace("03-07", "02-28")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.dateRangeValid").exists());
    }

    @Test
    void managesTournamentsAndFiltersInclusiveDates() throws Exception {
        var admin = user("admin").roles("ADMIN");
        var fan = user("fan").roles("FAN");
        mvc.perform(post(ADMIN).with(admin).contentType(APPLICATION_JSON).content(CUP))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Coastal Cup"));
        Long id = db.queryForObject("select id from tournaments where name='Coastal Cup'", Long.class);
        String path = ADMIN + "/" + id;
        for (String date : new String[]{"2027-03-01", "2027-03-07"}) {
            mvc.perform(get("/api/tournaments?search=coAST&size=1&activeOn=" + date).with(fan))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(id.intValue()));
        }
        mvc.perform(get("/api/tournaments?activeOn=2027-03-08").with(fan))
                .andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(get("/api/tournaments?search=unrelated").with(fan))
                .andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(put(path).with(admin).contentType(APPLICATION_JSON)
                        .content(CUP.replace("03-07", "03-01")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/tournaments/" + id).with(fan))
                .andExpect(jsonPath("$.endsOn").value("2027-03-01"));
        db.update("update matches set tournament_id=? where public_id='demo'", id);
        try {
            mvc.perform(delete(path).with(admin)).andExpect(status().isConflict());
            mvc.perform(get("/api/tournaments/" + id).with(fan)).andExpect(status().isOk());
        } finally {
            db.update("update matches set tournament_id=null where tournament_id=?", id);
        }
        mvc.perform(delete(path).with(admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/tournaments/" + id).with(fan)).andExpect(status().isNotFound());
    }
}
