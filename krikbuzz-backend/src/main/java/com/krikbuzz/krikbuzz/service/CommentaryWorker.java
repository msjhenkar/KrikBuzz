package com.krikbuzz.krikbuzz.service;

import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.json.JsonMapper;

@RestController
@EnableScheduling
@RequiredArgsConstructor
public class CommentaryWorker {
    private final JdbcTemplate db;
    private final ChatModerator model;
    private final JsonMapper json;

    // Delivery commentary is always local. Only innings summaries use the provider.
    @Scheduled(fixedDelay=400)
    public void comment() {
        var rows = db.queryForList("""
                select b.id, b.bat_runs, b.wides, b.no_balls, b.byes, b.leg_byes,
                       b.penalty_runs, b.wicket_type,
                       p.name as striker, q.name as bowler, d.name as dismissed
                from commentaries c join active_balls b on b.id=c.ball_id
                join players p on p.id=b.striker_id join players q on q.id=b.bowler_id
                left join players d on d.id=b.dismissed_player_id
                where c.status='PENDING' order by c.created_at desc limit 4
                """);
        for (var row : rows) {
            String line = row.get("bowler") + " to " + row.get("striker") + " - " + outcome(row);
            db.update("""
                    update commentaries set status='COMPLETED', commentary=?, updated_at=now()
                    where ball_id=? and status='PENDING'
                    """, line.replaceAll("\\s+", " "), row.get("id"));
        }
    }

    static String outcome(Map<String,Object> row) {
        var parts = new ArrayList<String>();
        if (row.get("dismissed") != null) parts.add(row.get("dismissed") + " out (" + row.get("wicket_type") + ")");
        for (String key : List.of("bat_runs","wides","no_balls","byes","leg_byes","penalty_runs")) {
            int n = ((Number)row.get(key)).intValue();
            if (n>0) {
                String label = key.replace('_',' ');
                parts.add(n + " " + (n==1 ? label.substring(0,label.length()-1) : label));
            }
        }
        return parts.isEmpty() ? "dot ball." : String.join(", ", parts) + ".";
    }

    // Claim each milestone by delivery so a corrected ball can produce a fresh summary.
    @Scheduled(fixedDelay=2500)
    public void liveRecap() {
        var rows = db.queryForList("""
                select b.id, t.name, b.score_after as runs, b.wickets_after as wickets,
                       b.legal_balls_after / 6 as overs
                from innings i join scorecards s on s.innings_id=i.id
                join teams t on t.id=s.batting_team_id join overs o on o.innings_id=i.id
                join active_balls b on b.over_id=o.id
                where i.status='live' and b.is_legal and b.legal_balls_after % 30 = 0
                  and not exists (select 1 from live_innings_summaries r where r.ball_id=b.id)
                order by b.id limit 1
                """);
        if (rows.isEmpty()) return;
        var facts = rows.getFirst();
        var id = facts.remove("id");
        String fallback = "%s are %s/%s after %s overs.".formatted(
                facts.get("name"), facts.get("runs"), facts.get("wickets"), facts.get("overs"));
        if (db.update("""
                insert into live_innings_summaries(ball_id, summary, source) values (?, ?, 'LOCAL')
                on conflict do nothing
                """, id, fallback) == 0) return;
        var reply = model.complete("""
                Write one short sentence about this ongoing cricket innings. Include the team,
                runs, wickets lost and overs. Use only the supplied facts. Do not infer a result.
                """, json.writeValueAsString(facts));
        boolean valid = reply.text().length() <= 240;
        db.update("update live_innings_summaries set summary=?, source=? where ball_id=?",
                valid && !reply.text().isBlank() ? reply.text() : fallback,
                valid ? reply.source() : "LOCAL", id);
    }

    @Scheduled(fixedDelay=2500)
    public void recap() {
        var rows = db.queryForList("""
                select i.id, t.name, s.runs, s.wickets, s.legal_balls,
                       count(*) filter(where b.bat_runs=4) as fours,
                       count(*) filter(where b.bat_runs=6) as sixes, sum(b.extra_runs) as extras
                from innings i join scorecards s on s.innings_id=i.id
                join teams t on t.id=s.batting_team_id join overs o on o.innings_id=i.id
                join active_balls b on b.over_id=o.id
                where i.status='completed' and not exists
                (select 1 from innings_summaries r where r.innings_id=i.id)
                group by i.id,t.name,s.runs,s.wickets,s.legal_balls order by i.id desc limit 1
                """);
        if (rows.isEmpty()) return;
        var r = rows.getFirst();
        var id = r.remove("id");
        var reply = model.complete("Summarize this completed cricket innings in one sentence using only these facts.",
                json.writeValueAsString(r));
        String summary = reply.text();
        if (summary.isBlank()) summary = r.get("name")+" finished on "+r.get("runs")+"/"+r.get("wickets")
                +" from "+r.get("legal_balls")+" legal balls.";
        var highlights = List.of(r.get("fours") + ("1".equals(r.get("fours").toString()) ? " four" : " fours"),
                r.get("sixes") + ("1".equals(r.get("sixes").toString()) ? " six" : " sixes"),
                r.get("extras") + ("1".equals(r.get("extras").toString()) ? " extra" : " extras"));
        db.update("""
                insert into innings_summaries(innings_id,summary,highlights,source) values (?,?,?::jsonb,?)
                on conflict do nothing
                """, id, summary, json.writeValueAsString(highlights), reply.source());
    }

    @GetMapping("/api/matches/{publicId}/commentary")
    public Map<String,Object> feed(@PathVariable String publicId, @RequestParam(defaultValue="0") long since) {
        var lines = db.queryForList("""
                select b.seq,c.commentary from active_balls b join matches m on m.id=b.match_id
                join commentaries c on c.ball_id=b.id where m.public_id=? and b.seq>?
                and c.status='COMPLETED' order by b.seq desc limit 500
                """, publicId, since);
        var recap = db.queryForList("""
                select r.summary, r.source, r.highlights::text as highlights from innings_summaries r
                join innings i on i.id=r.innings_id join matches m on m.id=i.match_id
                where m.public_id=? and i.match_run_id=(select mr.id from match_runs mr where mr.match_id=m.id order by mr.run_number desc limit 1)
                order by i.id desc limit 1
                """, publicId);
        recap.forEach(r -> r.put("highlights", json.readTree((String)r.get("highlights"))));
        var live = db.queryForList("""
                select r.summary, r.source, b.legal_balls_after / 6 as overs
                from matches m join innings i on i.match_id=m.id
                join overs o on o.innings_id=i.id join active_balls b on b.over_id=o.id
                join live_innings_summaries r on r.ball_id=b.id
                where m.public_id=? and i.status='live'
                order by i.id desc, b.legal_balls_after desc limit 1
                """, publicId);
        return Map.of("lines", lines, "recaps", recap, "liveRecaps", live);
    }
}
