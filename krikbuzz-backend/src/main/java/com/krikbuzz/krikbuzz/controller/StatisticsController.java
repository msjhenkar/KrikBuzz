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

    @GetMapping("/api/tournaments/{id}/standings")
    public List<Map<String,Object>> standings(@PathVariable long id) {
        requireTournament(id);
        return db.queryForList("""
                with fixtures as (
                    select m.*, r.id run_id, r.winner_team_id
                    from matches m left join lateral (
                        select id,winner_team_id from match_runs where match_id=m.id
                        order by run_number desc limit 1
                    ) r on true where m.tournament_id=?
                ), scores as (
                    select f.id, s.batting_team_id, s.runs,
                        case when s.wickets >= least(10, (select count(*)-1 from match_squads
                             where match_run_id=f.run_id and team_id=s.batting_team_id))
                             then coalesce(i.ball_limit,6*f.overs_per_innings) else s.legal_balls end balls,
                        i.innings_number, i.revised, i.target, i.ball_limit
                    from fixtures f join innings i on i.match_run_id=f.run_id
                    join scorecards s on s.innings_id=i.id
                    where f.status='completed' and i.innings_number<=2
                ), sides as (
                    select f.id,t.id team,t.name,f.status,f.winner_team_id,
                        case when opp.revised then opp.target-1 else own.runs end scored,
                        case when opp.revised then opp.ball_limit else own.balls end faced,
                        case when own.revised then own.target-1 else opp.runs end conceded,
                        case when own.revised then own.ball_limit else opp.balls end bowled
                    from fixtures f join teams t on t.id in (f.home_team_id,f.away_team_id)
                    left join scores own on own.id=f.id and own.batting_team_id=t.id
                    left join scores opp on opp.id=f.id and opp.batting_team_id<>t.id and own.id is not null
                ), totals as (
                    select team as "teamId",name,
                        count(*) filter(where status in ('completed','abandoned')) played,
                        count(*) filter(where status='completed' and winner_team_id=team) won,
                        count(*) filter(where status='completed' and winner_team_id<>team) lost,
                        count(*) filter(where status='completed' and winner_team_id is null) tied,
                        count(*) filter(where status='abandoned') abandoned,
                        coalesce(round(6*sum(scored) filter(where conceded is not null)/nullif(sum(faced) filter(where conceded is not null),0)
                            -6*sum(conceded)/nullif(sum(bowled),0),3),0) nrr
                    from sides group by team,name
                )
                select *, 2*won+tied+abandoned points from totals
                order by points desc, nrr desc, won desc, "teamId"
                """, id);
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
