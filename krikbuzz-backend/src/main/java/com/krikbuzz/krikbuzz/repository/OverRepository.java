package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Over;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface OverRepository extends JpaRepository<Over, Long> {
    Optional<Over> findByInningsIdAndOverNumber(Long inningsId, int overNumber);

    Optional<Over> findFirstByInningsIdAndStatusOrderByOverNumber(Long inningsId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Over o where o.id = ?1")
    Optional<Over> lockById(Long id);
}
