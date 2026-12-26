package com.krikbuzz.krikbuzz.service;

import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
public class ChatService {
    public record Message(String type, long id, String matchId, long userId, String name,
                          String text, Instant createdAt) {}
    public record ChatPublished(String matchId) {}

    private final JdbcTemplate db;
    private final ApplicationEventPublisher events;

    public long match(String publicId) {
        return db.queryForList("select id from matches where public_id=?", Long.class, publicId)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Match not found"));
    }

    @Transactional
    public Message save(long matchId, String publicId, long userId, String text) {
        // Serialize only the insert per match. A later ID must never commit before
        // an earlier one or a reconnecting reader could skip a message.
        db.queryForObject("select pg_advisory_xact_lock(?)", Object.class, matchId);
        var msg = db.query("""
                with sent as (
                    insert into chat_messages(match_id,user_id,message,moderation_status,created_at)
                    values (?, ?, ?, 'APPROVED',clock_timestamp())
                    returning id,user_id,message,created_at
                )
                select s.id,s.user_id,u.display_name,s.message,s.created_at
                from sent s join users u on u.id=s.user_id
                """, mapper(publicId), matchId, userId, text).getFirst();
        events.publishEvent(new ChatPublished(publicId));
        return msg;
    }

    public List<Message> history(String publicId, long since, int limit) {
        if (since < 0 || limit < 1 || limit > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid chat cursor or limit");
        }
        return db.query("""
                select c.id,c.user_id,u.display_name,c.message,c.created_at
                from chat_messages c join users u on u.id=c.user_id
                where c.match_id=? and c.moderation_status='APPROVED' and c.id>?
                order by c.id limit ?
                """, mapper(publicId), match(publicId), since, limit);
    }

    public long recentCursor(String publicId, int limit) {
        if (limit < 1 || limit > 100) throw new ResponseStatusException(BAD_REQUEST, "Invalid chat limit");
        return db.queryForObject("""
                select coalesce((select id from chat_messages where match_id=? and moderation_status='APPROVED'
                                  order by id desc offset ? limit 1),0)
                """, Long.class, match(publicId), limit);
    }

    private org.springframework.jdbc.core.RowMapper<Message> mapper(String publicId) {
        return (rs, n) -> new Message("chat", rs.getLong(1), publicId, rs.getLong(2), rs.getString(3),
                rs.getString(4), rs.getTimestamp(5).toInstant());
    }
}
