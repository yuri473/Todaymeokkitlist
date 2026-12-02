package com.todaymeokkit.repository;

import com.todaymeokkit.domain.GuestIdentity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GuestIdentityRepository extends JpaRepository<GuestIdentity, Long> {
    Optional<GuestIdentity> findByTokenHash(byte[] tokenHash);

    /** 가져오기는 게스트 토큰 행을 먼저 잠가 한 번만 적용한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from GuestIdentity g where g.id = :id")
    Optional<GuestIdentity> findByIdForUpdate(@Param("id") Long id);
}
