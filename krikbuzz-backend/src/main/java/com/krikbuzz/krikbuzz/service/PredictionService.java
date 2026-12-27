package com.krikbuzz.krikbuzz.service;

import jakarta.validation.constraints.*;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
public class PredictionService {
    private final JdbcTemplate db;

    public record Pick(@NotNull @Min(1) @Max(2) Integer innings, @NotNull @Positive Integer over,
                       @NotNull @Pattern(regexp = "0-5|6-10|11[+]") String bucket, @Positive Long runId) {}
    public record Receipt(long id, long runId, int innings, int over, String bucket) {}
    public record Target(int innings, int over) {}
    public record Standing(int rank, long userId, String name, int points, int totalPredictions,
                           int correctPredictions) {}
    public record Board(String type, long runId, long lastSeq, Target next, List<Standing> leaderboard) {}
    private record State(long runId, long seq, long inningsId, Target next) {}

    private State state(String matchId) {
        return db.query("""
                select r.id, m.last_seq, i.id, i.innings_number,
                       1 + coalesce((select max(o.over_number) from overs o
                                     where o.innings_id=i.id and o.status <> 'UPCOMING'), 0) as next_over,
                       coalesce((i.ball_limit + 5) / 6, m.overs_per_innings) as max_over
                from matches m join match_runs r on r.match_id=m.id
                left join innings i on i.match_run_id=r.id and i.status='live'
                    and r.status='live' and m.status='live'
                where m.public_id=? order by r.run_number desc, i.innings_number desc limit 1
                """, (rs, n) -> {
            int over = rs.getInt("next_over");
            Target next = rs.getLong(3) != 0 && over <= rs.getInt("max_over")
                    ? new Target(rs.getInt("innings_number"), over) : null;
            return new State(rs.getLong(1), rs.getLong(2), rs.getLong(3), next);
        }, matchId).stream().findFirst().orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Match not found"));
    }

    public java.util.Optional<Receipt> findPick(String matchId, long userId, long runId, int innings, int over) {
        return db.query("""
                select p.id, p.bucket from predictions p
                join overs o on o.id=p.over_id
                join innings i on i.id=o.innings_id
                join match_runs r on r.id=i.match_run_id
                join matches m on m.id=r.match_id
                where m.public_id=? and p.user_id=? and r.id=? and i.innings_number=? and o.over_number=?
                """, (rs, n) -> new Receipt(rs.getLong(1), runId, innings, over, rs.getString(2)),
                matchId, userId, runId, innings, over).stream().findFirst();
    }

    @Transactional
    public Receipt submit(String matchId, long userId, Pick pick) {
        // Fans may submit concurrently. Scoring holds FOR UPDATE on this row, so
        // the window cannot change between checking it and inserting the pick.
        db.queryForList("select id from matches where public_id=? for share", Long.class, matchId);
        State state = state(matchId);
        if ((pick.runId() != null && pick.runId() != state.runId())
                || !new Target(pick.innings(), pick.over()).equals(state.next())) {
            throw new ResponseStatusException(CONFLICT, "Predict the next unstarted over only");
        }
        // Manual matches create overs lazily. The demo pre-creates them.
        db.update("""
                insert into overs(innings_id, over_number) values (?, ?)
                on conflict (innings_id, over_number) do nothing
                """, state.inningsId(), pick.over());
        var ids = db.queryForList("""
                insert into predictions(user_id, over_id, bucket)
                select ?, o.id, ? from overs o where o.innings_id=? and o.over_number=?
                on conflict (user_id, over_id) do nothing returning id
                """, Long.class, userId, pick.bucket(), state.inningsId(), pick.over());
        if (ids.isEmpty()) throw new ResponseStatusException(CONFLICT, "Already predicted this over");
        return new Receipt(ids.getFirst(), state.runId(), pick.innings(), pick.over(), pick.bucket());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void settle(long overId) {
        // Only newly settled picks feed the totals, including zero-point misses.
        db.update("""
                with scored as (
                    update predictions p set scored_at=now(), points=case
                        when p.bucket=o.result_bucket then 10
                        when p.bucket='6-10' or o.result_bucket='6-10' then 3
                        else 0 end
                    from overs o join innings i on i.id=o.innings_id
                    where p.over_id=o.id and o.id=? and o.status='COMPLETED'
                      and o.result_bucket is not null and p.points is null
                    returning i.match_run_id, p.user_id, p.points
                )
                insert into match_leaderboard as board
                    (match_run_id,user_id,total_points,total_predictions,correct_predictions)
                select match_run_id,user_id,points,1,(points=10)::int from scored
                on conflict (match_run_id,user_id) do update set
                    total_points=board.total_points+excluded.total_points,
                    total_predictions=board.total_predictions+1,
                    correct_predictions=board.correct_predictions+excluded.correct_predictions,
                    updated_at=now()
                """, overId);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Board board(String matchId) {
        var state = state(matchId);
        return new Board("leaderboard", state.runId(), state.seq(), state.next(), standings(state.runId()));
    }

    public List<Standing> history(String matchId, long runId) {
        if (!Boolean.TRUE.equals(db.queryForObject("""
                select exists(select from match_runs r join matches m on m.id=r.match_id
                              where m.public_id=? and r.id=?)
                """, Boolean.class, matchId, runId))) {
            throw new ResponseStatusException(NOT_FOUND, "Match run not found");
        }
        return standings(runId);
    }

    private List<Standing> standings(long runId) {
        return db.query("""
                select b.user_id,u.display_name,b.total_points,b.total_predictions,b.correct_predictions
                from match_leaderboard b join users u on u.id=b.user_id
                where b.match_run_id=?
                order by b.total_points desc,b.correct_predictions desc,b.user_id
                """, (rs, n) -> new Standing(n + 1, rs.getLong(1), rs.getString(2), rs.getInt(3),
                        rs.getInt(4), rs.getInt(5)), runId);
    }
}
