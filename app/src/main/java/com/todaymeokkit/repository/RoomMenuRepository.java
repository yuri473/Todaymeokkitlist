package com.todaymeokkit.repository;

import com.todaymeokkit.domain.RoomMenu;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomMenuRepository extends JpaRepository<RoomMenu, Long> {
    List<RoomMenu> findByRoomIdOrderByPosition(Long roomId);

    Optional<RoomMenu> findByRoomIdAndNameKey(Long roomId, String nameKey);

    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true)
    @Query("delete from RoomMenu m where m.roomId = :roomId and m.origin in :origins")
    void deleteByRoomAndOrigins(@Param("roomId") Long roomId,
                                @Param("origins") java.util.Collection<com.todaymeokkit.domain.MenuOrigin> origins);

    @Query("select coalesce(max(m.position), 0) from RoomMenu m where m.roomId = :roomId")
    int maxPosition(@Param("roomId") Long roomId);
}
