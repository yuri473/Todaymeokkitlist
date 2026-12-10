package com.todaymeokkit.repository;

import com.todaymeokkit.domain.Participant;
import com.todaymeokkit.domain.RoomState;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ParticipantRepository extends JpaRepository<Participant, Long> {
    Optional<Participant> findByRoomIdAndGuestId(Long roomId, Long guestId);

    Optional<Participant> findByRoomIdAndUserId(Long roomId, Long userId);

    /** 이 게스트 토큰의 모든 자리, 방 ID 오름차순 (가져오기 잠금 순서). */
    List<Participant> findByGuestIdOrderByRoomIdAsc(Long guestId);

    /** 계정의 활성 자리 전체 (내 기록). */
    @Query("select p from Participant p where p.userId = :userId and p.mergedInto is null")
    List<Participant> findActiveByUserId(@Param("userId") Long userId);

    @Query("""
            select p from Participant p, BattleRoom r
            where p.roomId = r.id and p.userId = :userId and p.mergedInto is null
              and r.state = :closed and r.id <> :currentRoom
            order by r.closedAt desc, r.id desc
            """)
    List<Participant> findPreviousClosedSeats(@Param("userId") Long userId,
            @Param("currentRoom") Long currentRoom, @Param("closed") RoomState closed,
            org.springframework.data.domain.Pageable page);

    /** 합쳐진(비활성) 자리까지 포함한 전체 자리. 집계 대표 자리 계산용. */
    List<Participant> findByRoomIdOrderById(Long roomId);

    /** 활성 자리(merged_into IS NULL)를 입장 순서대로. */
    @Query("select p from Participant p where p.roomId = :roomId and p.mergedInto is null order by p.joinedAt, p.id")
    List<Participant> findActiveByRoomId(@Param("roomId") Long roomId);

    @Query("""
            select p from Participant p, BattleRoom r
            where r.id = p.roomId and p.mergedInto is null and r.state <> :closed
              and ((:userId is not null and p.userId = :userId) or (:userId is null and p.guestId = :guestId))
            order by r.lastActivityAt desc
            """)
    List<Participant> findOpenSeats(@Param("userId") Long userId, @Param("guestId") Long guestId,
                                    @Param("closed") RoomState closed);
}
