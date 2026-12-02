package com.todaymeokkit.repository;

import com.todaymeokkit.domain.BattleRoom;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BattleRoomRepository extends JpaRepository<BattleRoom, Long> {
    Optional<BattleRoom> findByCode(String code);

    /** 방·참여·제출·결과 변경 전에 방 행을 잠근다 (SELECT ... FOR UPDATE, 명세 §7). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from BattleRoom r where r.code = :code")
    Optional<BattleRoom> findByCodeForUpdate(@Param("code") String code);
}
