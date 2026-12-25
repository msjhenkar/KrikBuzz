package com.krikbuzz.krikbuzz.controller;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@RestController
@RequiredArgsConstructor
public class StatisticsController {
    private final JdbcTemplate db;

    private static final String FIGURES = """
            select p.id as "playerId", p.name, count(f.match_id) matches,
                   count(*) filter(where batted) innings, coalesce(sum(runs),0) runs,
                   coalesce(max(runs),0) as "highestScore", coalesce(sum(outs),0) dismissals,
                   coalesce(sum(faced),0) as "ballsFaced", coalesce(sum(fours),0) fours,
                   coalesce(sum(sixes),0) sixes,
                   round(sum(runs)/nullif(sum(outs),0),2) as "battingAverage",
                   round(100*sum(runs)/nullif(sum(faced),0),2) as "strikeRate",
                   coalesce(sum(wickets),0) wickets, coalesce(sum(bowled),0) as "legalBalls",
                   coalesce(sum(conceded),0) as "runsConceded",
                   round(6*sum(conceded)/nullif(sum(bowled),0),2) economy,
                   round(sum(conceded)/nullif(sum(wickets),0),2) as "bowlingAverage"
            from players p left join player_figures f on p.id=f.player_id
            """;

    @GetMapping("/api/tournaments/{id}/leaderboards")
    public Map<String,List<Map<String,Object>>> leaders(@PathVariable long id,
                                                         @RequestParam(defaultValue="10") int limit) {
        if (limit < 1 || limit > 100) throw new ResponseStatusException(BAD_REQUEST, "Limit must be 1-100");
        requireTournament(id);
        String base = FIGURES + " where f.tournament_id=? group by p.id ";
        return Map.of("batting", db.queryForList(base +
                        "having bool_or(batted) order by runs desc, \"strikeRate\" desc nulls last,p.id limit ?", id, limit),
                "bowling", db.queryForList(base +
                        "having sum(bowled)>0 or sum(conceded)>0 or sum(wickets)>0 " +
                        "order by wickets desc, economy nulls last,p.id limit ?", id, limit));
    }

    private void requireTournament(long id) {
        if (!Boolean.TRUE.equals(db.queryForObject("select exists(select from tournaments where id=?)",
                Boolean.class, id))) throw new ResponseStatusException(NOT_FOUND, "Tournament not found");
    }

    @GetMapping("/api/players/{id}/stats")
    public Map<String,Object> career(@PathVariable long id) {
        return db.queryForList(FIGURES + " where p.id=? group by p.id", id).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Player not found"));
    }
}
