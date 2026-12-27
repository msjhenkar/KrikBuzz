package com.krikbuzz.krikbuzz.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiQuota {
    enum Work { MODERATION, GENERATION, QUESTIONS }

    private final JdbcTemplate db;
    private final int global;

    public AiQuota(JdbcTemplate db, @Value("${krikbuzz.ai.global-per-day:0}") int global) {
        this.db = db;
        this.global = global;
    }

    public record Usage(int limit, int used, int remaining, int questions, int summaries, int moderation) {}

    public Usage today() {
        return db.queryForObject("""
                select coalesce(sum(questions),0), coalesce(sum(generation),0), coalesce(sum(moderation),0)
                from ai_daily_usage where usage_day=(statement_timestamp() at time zone 'UTC')::date
                """, (rs, row) -> {
            int questions = rs.getInt(1), summaries = rs.getInt(2), moderation = rs.getInt(3);
            int used = questions + summaries + moderation;
            return new Usage(global, used, Math.max(0, global - used), questions, summaries, moderation);
        });
    }

    // Commit before HTTP, even if the caller later rolls back. Only enum names enter SQL.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean reserve(Work work, int limit) {
        if (global <= 0 || limit <= 0) return false;
        return db.update("""
                insert into ai_daily_usage as u (usage_day, %1$s)
                values ((statement_timestamp() at time zone 'UTC')::date, 1)
                on conflict (usage_day) do update set %1$s = u.%1$s + 1
                where u.%1$s < ? and u.moderation + u.generation + u.questions < ?
                """.formatted(work.name()), limit, global) == 1;
    }
}
