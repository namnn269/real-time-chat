package com.namnn.myrealtimechat.auth;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AuthSessionRepository extends JpaRepository<AuthSessionEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from AuthSessionEntity s where s.tokenHash = :tokenHash")
    Optional<AuthSessionEntity> lockByTokenHash(@Param("tokenHash") String tokenHash);

    List<AuthSessionEntity> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<AuthSessionEntity> findByIdAndUserId(Long id, Long userId);
}
