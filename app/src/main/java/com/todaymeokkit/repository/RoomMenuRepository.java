package com.todaymeokkit.repository;

import com.todaymeokkit.domain.RoomMenu;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomMenuRepository extends JpaRepository<RoomMenu, Long> {
    List<RoomMenu> findByRoomIdOrderByPosition(Long roomId);
}
