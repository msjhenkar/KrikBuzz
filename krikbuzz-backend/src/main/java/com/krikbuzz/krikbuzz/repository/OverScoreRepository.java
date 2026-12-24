package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.OverScore;
import java.util.Optional;
import org.springframework.data.repository.Repository;

public interface OverScoreRepository extends Repository<OverScore, Long> {
    Optional<OverScore> findById(Long overId);
}
