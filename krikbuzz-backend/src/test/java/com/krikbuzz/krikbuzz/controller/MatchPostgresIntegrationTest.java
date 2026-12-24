package com.krikbuzz.krikbuzz.controller;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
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
class MatchPostgresIntegrationTest {
    private static final String ADMIN = "/api/admin/matches";
    @Autowired JdbcTemplate db;
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Autowired JsonMapper json;
    private final LocalDate day = LocalDate.now(ZoneOffset.UTC).plusYears(2).withDayOfYear(1);

    private String fixture(Long tournament, long home, long away, LocalDate start) {
        return """
                {"tournamentId":%s,"homeTeamId":%d,"awayTeamId":%d,"startsAt":"%sT12:00:00Z",
                 "venue":" Central Oval ","format":"T20","oversPerInnings":20}
                """.formatted(tournament, home, away, start);
    }

    private ResultActions schedule(String body) throws Exception {
        return mvc.perform(post(ADMIN).with(user("admin").roles("ADMIN"))
                .contentType(APPLICATION_JSON).content(body));
    }

    private String create(String body) throws Exception {
        String result = schedule(body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("scheduled"))
                .andExpect(jsonPath("$.venue").value("Central Oval"))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(result).get("publicId").asString();
    }

    private ResultActions transition(String id, String status, Long winner) throws Exception {
        return mvc.perform(patch(ADMIN + "/" + id + "/status").with(user("admin").roles("ADMIN"))
                .contentType(APPLICATION_JSON).content("""
                        {"status":"%s","winnerTeamId":%s}
                        """.formatted(status, winner)));
    }

    private long team(String code) {
        return db.queryForObject("insert into teams(name,short_name) values (?,?) returning id",
                Long.class, code, code);
    }

    @Test
    void validatesRequestsAndAccess() throws Exception {
        var fan = user("fan").roles("FAN");
        mvc.perform(get("/api/matches")).andExpect(status().isUnauthorized());
        mvc.perform(post(ADMIN).with(fan)).andExpect(status().isForbidden());
        mvc.perform(put(ADMIN + "/demo").with(fan)).andExpect(status().isForbidden());
        mvc.perform(patch(ADMIN + "/demo/status").with(fan)).andExpect(status().isForbidden());
        mvc.perform(get("/api/matches/missing").with(fan)).andExpect(status().isNotFound());
        mvc.perform(get("/api/matches?status=unknown").with(fan)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/matches?size=101").with(fan)).andExpect(status().isBadRequest());
        schedule(fixture(null, 1, 1, day)).andExpect(status().isBadRequest());
        schedule(fixture(null, 1, 2, LocalDate.now(ZoneOffset.UTC).minusDays(1)))
                .andExpect(status().isBadRequest());
        schedule(fixture(null, 1, 2, day).replace(":20}", ":0}")).andExpect(status().isBadRequest());
        schedule(fixture(null, 1, 999999, day)).andExpect(status().isNotFound());
        schedule(fixture(999999L, 1, 2, day)).andExpect(status().isNotFound());
    }

    @Test
    void serializesConcurrentBookingsWithReversedTeams() throws Exception {
        long home = team("Blue");
        long away = team("Gold");
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return schedule(fixture(null, home, away, day)).andReturn().getResponse().getStatus();
            });
            var second = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return schedule(fixture(null, away, home, day)).andReturn().getResponse().getStatus();
            });
            assertThat(java.util.List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        }
    }

    @Test
    void schedulesReschedulesAndProtectsTournamentDates() throws Exception {
        long home = team("North");
        long away = team("South");
        Long cup = db.queryForObject("""
                insert into tournaments(name,starts_on,ends_on) values ('Match Cup',?,?) returning id
                """, Long.class, day, day.plusDays(1));
        schedule(fixture(cup, home, away, day.plusDays(2))).andExpect(status().isBadRequest());
        String id = create(fixture(cup, home, away, day));
        schedule(fixture(null, away, home, day)).andExpect(status().isConflict());
        var admin = user("admin").roles("ADMIN");
        mvc.perform(put("/api/admin/tournaments/" + cup).with(admin).contentType(APPLICATION_JSON)
                .content("""
                        {"name":"Match Cup","startsOn":"%s","endsOn":"%s"}
                        """.formatted(day.plusDays(1), day.plusDays(2)))).andExpect(status().isConflict());
        mvc.perform(put(ADMIN + "/" + id).with(admin).contentType(APPLICATION_JSON)
                .content(fixture(cup, away, home, day.plusDays(1))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.homeTeamId").value((int) away));
        mvc.perform(get("/api/matches?tournamentId=" + cup + "&status=scheduled&size=1").with(user("fan")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].publicId").value(id))
                .andExpect(jsonPath("$.page.totalElements").value(1));
        transition(id, "completed", home).andExpect(status().isConflict());
        transition(id, "abandoned", null).andExpect(status().isOk());
        transition(id, "live", null).andExpect(status().isConflict());
    }

    @Test
    void synchronizesRunsAndProtectsLiveTeamsAndResults() throws Exception {
        long home = team("East");
        long away = team("West");
        String body = fixture(null, home, away, day);
        String id = create(body);
        String other = create(fixture(null, away, home, day.plusDays(1)));
        transition(id, "live", home).andExpect(status().isBadRequest());
        transition(id, "live", null).andExpect(status().isOk());
        transition(other, "live", null).andExpect(status().isConflict());
        mvc.perform(put(ADMIN + "/" + id).with(user("admin").roles("ADMIN"))
                .contentType(APPLICATION_JSON).content(body)).andExpect(status().isConflict());
        transition(id, "completed", 999999L).andExpect(status().isBadRequest());
        transition(id, "completed", away).andExpect(status().isOk());
        transition(id, "abandoned", null).andExpect(status().isConflict());
        mvc.perform(get("/api/matches/" + id).with(user("fan")))
                .andExpect(jsonPath("$.winnerTeamId").value((int) away));
        mvc.perform(get("/api/matches?status=completed").with(user("fan")))
                .andExpect(jsonPath("$.content[0].winnerTeamId").value((int) away));
        assertThat(db.queryForObject("""
                select count(*) from match_runs r join matches m on m.id=r.match_id
                where m.public_id=? and r.status=m.status and r.status='completed'
                  and r.started_at is not null and r.ended_at is not null and r.winner_team_id=?
                """, Integer.class, id, away)).isEqualTo(1);
        transition(other, "live", null).andExpect(status().isOk());
        transition(other, "abandoned", null).andExpect(status().isOk());
    }
}
