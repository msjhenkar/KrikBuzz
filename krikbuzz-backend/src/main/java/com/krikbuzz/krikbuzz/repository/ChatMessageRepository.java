package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.ChatMessage;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    @EntityGraph(attributePaths = "user")
    List<ChatMessage> findByMatchIdAndModerationStatusOrderByCreatedAtDescIdDesc(
            Long matchId, String moderationStatus, Limit limit);
}
