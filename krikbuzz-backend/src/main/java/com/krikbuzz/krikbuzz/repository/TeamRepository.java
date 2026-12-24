package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.Team;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamRepository extends JpaRepository<Team, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Team t where t.id in :ids order by t.id")
    List<Team> lockForScheduling(List<Long> ids);

    Optional<Team> findByShortNameIgnoreCase(String shortName);

    boolean existsByShortNameIgnoreCase(String shortName);

    boolean existsByShortNameIgnoreCaseAndIdNot(String shortName, Long id);

    Page<Team> findByNameContainingIgnoreCaseOrShortNameContainingIgnoreCase(
            String name, String shortName, Pageable pageable);

    boolean existsByIdAndPlayersIsNotEmpty(Long id);
}
