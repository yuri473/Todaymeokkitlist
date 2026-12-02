package com.todaymeokkit.repository;

import com.todaymeokkit.domain.RoomPhase;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomPhaseRepository extends JpaRepository<RoomPhase, Long> {
    /** 현재 열려 있는(closed_at IS NULL) 가장 최근 단계. */
    Optional<RoomPhase> findFirstByRoomIdAndClosedAtIsNullOrderByIdDesc(Long roomId);
}
