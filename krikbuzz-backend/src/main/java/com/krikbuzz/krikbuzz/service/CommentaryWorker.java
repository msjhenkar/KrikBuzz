package com.krikbuzz.krikbuzz.service;

import java.util.*;
import java.util.concurrent.Executors;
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
    private final com.krikbuzz.krikbuzz.realtime.BallSocket audience;

    // The database enqueues each delivery in the scoring transaction. No connection
    // or scoring lock is held while the model responds.
    @Scheduled(fixedDelay=400)
    public void comment() {
        var rows = db.queryForList("""
                select m.public_id, b.id, b.bat_runs, b.wides, b.no_balls, b.byes, b.leg_byes,
                       b.penalty_runs, b.wicket_type,
                       p.name as striker, q.name as bowler, d.name as dismissed
                from commentaries c join active_balls b on b.id=c.ball_id
                join matches m on m.id=b.match_id
                join players p on p.id=b.striker_id join players q on q.id=b.bowler_id
                left join players d on d.id=b.dismissed_player_id
                where c.status='PENDING' order by c.created_at desc limit 4
                """);
        if (rows.isEmpty()) return;
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            rows.forEach(row -> pool.execute(() -> {
                var id = row.remove("id");
                String facts = outcome(row);
                String line = audience.wantsCommentary((String) row.get("public_id")) ? model.complete("""
                        Rephrase this single cricket delivery in one short sentence.
                        No invented shots, field positions, speed, records or match context.
                        Keep player names and extras. A dot ball means no runs and no dismissal.
                        """, row.get("bowler") + " to " + row.get("striker") + " - " + facts) : "";
                boolean falseDismissal = row.get("dismissed") == null && line.toLowerCase(Locale.ROOT)
                        .matches("(?s).*\\b(out|wickets?|dismiss\\w*|caught|bowled|lbw|stumped)\\b.*");
                if (line.isBlank() || line.length()>240 || falseDismissal) {
                    line = row.get("bowler") + " to " + row.get("striker") + " - " + facts;
                }
                db.update("""
                        update commentaries set status='COMPLETED', commentary=?, updated_at=now()
                        where ball_id=? and status='PENDING'
                        """, line.replaceAll("\\s+", " "), id);
            }));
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
        String summary = model.complete("Summarize this completed cricket innings in one sentence using only these facts.",
                json.writeValueAsString(r));
        if (summary.isBlank()) summary = r.get("name")+" finished on "+r.get("runs")+"/"+r.get("wickets")
                +" from "+r.get("legal_balls")+" legal balls.";
        var highlights = List.of(r.get("fours") + ("1".equals(r.get("fours").toString()) ? " four" : " fours"),
                r.get("sixes") + ("1".equals(r.get("sixes").toString()) ? " six" : " sixes"),
                r.get("extras") + ("1".equals(r.get("extras").toString()) ? " extra" : " extras"));
        db.update("""
                insert into innings_summaries(innings_id,summary,highlights) values (?,?,?::jsonb)
                on conflict do nothing
                """, id, summary, json.writeValueAsString(highlights));
    }

    @GetMapping("/api/matches/{publicId}/commentary")
    public Map<String,Object> feed(@PathVariable String publicId, @RequestParam(defaultValue="0") long since) {
        var lines = db.queryForList("""
                select b.seq,c.commentary from active_balls b join matches m on m.id=b.match_id
                join commentaries c on c.ball_id=b.id where m.public_id=? and b.seq>?
                and c.status='COMPLETED' order by b.seq desc limit 500
                """, publicId, since);
        var recap = db.queryForList("""
                select r.summary, r.highlights::text as highlights from innings_summaries r
                join innings i on i.id=r.innings_id join matches m on m.id=i.match_id
                where m.public_id=? order by i.id desc limit 1
                """, publicId);
        recap.forEach(r -> r.put("highlights", json.readTree((String)r.get("highlights"))));
        return Map.of("lines", lines, "recaps", recap);
    }
}
