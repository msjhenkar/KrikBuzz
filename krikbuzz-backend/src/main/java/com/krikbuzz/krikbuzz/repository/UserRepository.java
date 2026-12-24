package com.krikbuzz.krikbuzz.repository;

import com.krikbuzz.krikbuzz.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;

public interface UserRepository extends JpaRepository<User, Long> {
    @NativeQuery("select * from users where lower(btrim(email)) = lower(btrim(?1))")
    Optional<User> findByEmailIgnoreCase(String email);

    @NativeQuery("select exists (select 1 from users where lower(btrim(email)) = lower(btrim(?1)))")
    boolean existsByEmailIgnoreCase(String email);
}
