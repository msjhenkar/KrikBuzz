package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Prediction;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {
    boolean existsByUserIdAndOverId(Long userId, Long overId);

    Optional<Prediction> findByUserIdAndOverId(Long userId, Long overId);

    List<Prediction> findByOverIdAndPointsIsNull(Long overId, Limit limit);
}
