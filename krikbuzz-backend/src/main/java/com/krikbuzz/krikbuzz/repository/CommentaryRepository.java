package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Commentary;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentaryRepository extends JpaRepository<Commentary, Long> {
    Optional<Commentary> findByBallId(Long ballId);

    List<Commentary> findByStatusOrderByCreatedAtAscIdAsc(String status, Limit limit);
}
