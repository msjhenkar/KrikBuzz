package com.krikbuzz.krikbuzz.service;

import com.krikbuzz.krikbuzz.realtime.BallSocket;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;
import static org.mockito.Mockito.*;

class CommentaryDemandTest {
    @Test
    void providerIsCalledOnlyWhileCommentaryIsRequested() {
        var db = mock(JdbcTemplate.class);
        var model = mock(ChatModerator.class);
        var audience = mock(BallSocket.class);
        var worker = new CommentaryWorker(db, model, new JsonMapper(), audience);
        when(db.queryForList(anyString())).thenAnswer(call -> {
            Map<String,Object> row = new HashMap<>();
            row.put("id", 1L);
            row.put("public_id", "demo");
            row.put("bowler", "A");
            row.put("striker", "B");
            for (var field : List.of("bat_runs","wides","no_balls","byes","leg_byes","penalty_runs"))
                row.put(field, 0);
            return List.of(row);
        });
        when(audience.wantsCommentary("demo")).thenReturn(false, true, false);
        when(model.complete(anyString(), anyString())).thenReturn("A to B, no run.");
        worker.comment();
        verifyNoInteractions(model);
        worker.comment();
        worker.comment();
        verify(model, times(1)).complete(anyString(), eq("A to B - dot ball."));
    }
}
