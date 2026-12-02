package com.todaymeokkit.repository;

import com.todaymeokkit.domain.GamePlayer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GamePlayerRepository extends JpaRepository<GamePlayer, GamePlayer.Key> {
    List<GamePlayer> findByRoomIdOrderBySelectedAtAscParticipantIdAsc(Long roomId);
}
