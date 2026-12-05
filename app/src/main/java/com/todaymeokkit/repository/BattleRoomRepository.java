package com.todaymeokkit.repository;

import com.todaymeokkit.domain.BattleRoom;
import com.todaymeokkit.domain.RoomState;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from BattleRoom r where r.id = :id")
    Optional<BattleRoom> findByIdForUpdate(@Param("id") Long id);

    /** 모임 공동 기록: 이 목록으로 진행해 끝난 방 (index group_history(group_id, closed_at)). */
    @Query("select r from BattleRoom r where r.groupId = :groupId and r.state = :closed order by r.closedAt desc, r.id desc")
    List<BattleRoom> findClosedByGroup(@Param("groupId") Long groupId, @Param("closed") RoomState closed);

    /** 기한이 된 타이머 (index room_timer(phase_due_at)). */
    @Query("select r.code from BattleRoom r where r.state <> :closed and r.phaseDueAt is not null and r.phaseDueAt <= :now")
    List<String> findDueCodes(@Param("closed") RoomState closed, @Param("now") Instant now);

    /** 유휴 만료 대상 (index room_expiry(state, last_activity_at)). */
    @Query("select r.code from BattleRoom r where r.state <> :closed and r.lastActivityAt <= :cutoff")
    List<String> findIdleCodes(@Param("closed") RoomState closed, @Param("cutoff") Instant cutoff);
}
